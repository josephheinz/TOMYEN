package com.jheinz.tomyen.client.datacenter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.datacenter.DataCenterNetworking;

/**
 * Neuralink-style 3D through-wall X-Ray & ESP renderer for the AI Orbital Scanner:
 * <ul>
 *   <li>Expanding sonar sweep wave outward from the player when triggered.</li>
 *   <li>Translucent filled 3D block faces (culling shared interior vein faces) + glowing wireframe edges on all scanned ores, chests, and spawners.</li>
 *   <li>Pulsing bright 3D corner brackets on rare finds (Ancient Debris, Diamonds, Uranium, Tungsten, Spawners, Vaults) and live hostile ESP boxes!</li>
 * </ul>
 */
public final class ScannerVision {
	private static final RenderPipeline LINES_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
			.withLocation(MyMod.id("pipeline/ai_scanner_lines"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build();
	private static final RenderPipeline FILL_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
			.withLocation(MyMod.id("pipeline/ai_scanner_fill"))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build();
	private static final RenderType LINES = RenderType.create("tomyen_ai_scanner_lines",
			RenderSetup.builder(LINES_PIPELINE).createRenderSetup());
	private static final RenderType FILL = RenderType.create("tomyen_ai_scanner_fill",
			RenderSetup.builder(FILL_PIPELINE).createRenderSetup());

	private static final double BRACKET = 0.28;
	private static final double WAVE_BLOCKS_PER_SEC = 42.0;

	private record BlockHighlight(BlockPos pos, int color, int openFaces, boolean rare, double distFromOrigin) {
	}

	private record MobTarget(AABB box, int color) {
	}

	private static List<BlockHighlight> blocks = List.of();
	private static boolean hostileMode;
	private static int scanRadius;
	private static long startedAtMs;
	private static long expiresAtMs;

	private ScannerVision() {
	}

	public static void apply(DataCenterNetworking.ScannerResults results, Vec3 origin) {
		long now = Util.getMillis();
		startedAtMs = now;
		expiresAtMs = now + ScannerHud.DISPLAY_DURATION_MS;
		scanRadius = results.radius();
		hostileMode = "Hostiles & Bosses".equals(results.modeName());

		if (hostileMode) {
			blocks = List.of();
			return;
		}

		// Index positions by color so interior faces between touching vein blocks are culled cleanly (just like OreScanner!)
		Map<BlockPos, Integer> colorMap = new HashMap<>(results.hits().size() * 2);
		for (DataCenterNetworking.ScanHit hit : results.hits()) {
			colorMap.put(hit.pos(), hit.color() & 0xFFFFFF);
		}
		List<BlockHighlight> built = new ArrayList<>(results.hits().size());
		BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
		for (DataCenterNetworking.ScanHit hit : results.hits()) {
			BlockPos pos = hit.pos();
			int rgb = hit.color() & 0xFFFFFF;
			int open = 0;
			for (Direction dir : Direction.values()) {
				nb.setWithOffset(pos, dir);
				Integer other = colorMap.get(nb);
				if (other == null || other != rgb) {
					open |= 1 << dir.ordinal();
				}
			}
			boolean rare = isRareLabel(hit.label());
			double dist = Math.sqrt(pos.distToCenterSqr(origin));
			built.add(new BlockHighlight(pos, rgb, open, rare, dist));
		}
		blocks = built;
	}

	public static void clear() {
		blocks = List.of();
		expiresAtMs = 0L;
	}

	private static boolean isRareLabel(String label) {
		return label.equals("Ancient Debris") || label.equals("Diamond Ore") || label.equals("Emerald Ore")
				|| label.equals("Uranium Ore") || label.equals("Tungsten Ore") || label.equals("Meteoric Iron")
				|| label.equals("Spawner") || label.equals("Trial Vault") || label.equals("End Portal");
	}

	public static void submit(LevelRenderContext context) {
		long now = Util.getMillis();
		if (now > expiresAtMs) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null) {
			return;
		}

		float elapsedSec = (now - startedAtMs) / 1000.0f;
		double waveFront = elapsedSec * WAVE_BLOCKS_PER_SEC;
		float remainSec = (expiresAtMs - now) / 1000.0f;
		float fade = Mth.clamp(remainSec / 2.5f, 0.0f, 1.0f);
		float pulse = (0.72f + 0.28f * Mth.sin(now / 220.0f)) * fade;

		Vec3 camera = context.levelState().cameraRenderState.pos;
		float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float width = mc.getWindow().getAppropriateLineWidth();
		Vec3 eye = player.getEyePosition(partialTick);

		if (hostileMode) {
			double rangeSq = (double) scanRadius * scanRadius;
			List<MobTarget> mobs = new ArrayList<>();
			for (Entity e : level.entitiesForRendering()) {
				if (e == player || !e.isAlive() || !(e instanceof LivingEntity living) || !(e instanceof Enemy)) {
					continue;
				}
				Vec3 at = e.getPosition(partialTick);
				double dSq = at.distanceToSqr(eye);
				if (dSq > rangeSq || Math.sqrt(dSq) > waveFront) {
					continue;
				}
				int col = living.getMaxHealth() >= 80.0f ? 0xFF2A6D : 0xFF3B4F;
				AABB box = e.getBoundingBox().move(at.subtract(e.position())).inflate(0.06).move(camera.reverse());
				mobs.add(new MobTarget(box, col));
			}
			if (mobs.isEmpty()) return;
			PoseStack poseStack = context.poseStack();
			context.submitNodeCollector().submitCustomGeometry(poseStack, LINES, (pose, buffer) -> {
				for (MobTarget t : mobs) {
					edges(pose, buffer, t.box(), argb(0.32f * fade, t.color()), width);
					brackets(pose, buffer, t.box(), argb(pulse, t.color()), width * 1.7f);
				}
			});
			return;
		}

		if (blocks.isEmpty()) {
			return;
		}

		List<BlockHighlight> visible = new ArrayList<>(blocks.size());
		for (BlockHighlight h : blocks) {
			if (h.distFromOrigin() > waveFront) {
				continue;
			}
			// Hide immediately if player already mined the block!
			if (level.getBlockState(h.pos()).isAir()) {
				continue;
			}
			visible.add(h);
		}
		if (visible.isEmpty()) {
			return;
		}

		PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, FILL, (pose, buffer) -> {
			for (BlockHighlight h : visible) {
				AABB box = new AABB(h.pos()).move(camera.reverse());
				float alpha = (h.rare() ? 0.22f : 0.14f) * fade;
				faces(pose, buffer, box, h.openFaces(), argb(alpha, h.color()));
			}
		});
		context.submitNodeCollector().submitCustomGeometry(poseStack, LINES, (pose, buffer) -> {
			for (BlockHighlight h : visible) {
				AABB box = new AABB(h.pos()).deflate(0.002).move(camera.reverse());
				edges(pose, buffer, box, argb((h.rare() ? 0.72f : 0.55f) * fade, h.color()), width);
				if (h.rare()) {
					brackets(pose, buffer, new AABB(h.pos()).inflate(0.03).move(camera.reverse()),
							argb(pulse, h.color()), width * 1.6f);
				}
			}
		});
	}

	private static int argb(float alpha, int rgb) {
		return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0xFFFFFF);
	}

	private static void edges(PoseStack.Pose pose, VertexConsumer buffer, AABB b, int color, float width) {
		double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
		for (double y : ys) {
			for (double z : zs) {
				line(pose, buffer, b.minX, y, z, b.maxX, y, z, color, width);
			}
			for (double x : xs) {
				line(pose, buffer, x, y, b.minZ, x, y, b.maxZ, color, width);
			}
		}
		for (double x : xs) {
			for (double z : zs) {
				line(pose, buffer, x, b.minY, z, x, b.maxY, z, color, width);
			}
		}
	}

	private static void brackets(PoseStack.Pose pose, VertexConsumer buffer, AABB b, int color, float width) {
		double lx = b.getXsize() * BRACKET, ly = b.getYsize() * BRACKET, lz = b.getZsize() * BRACKET;
		for (int corner = 0; corner < 8; corner++) {
			boolean east = (corner & 1) != 0, top = (corner & 2) != 0, south = (corner & 4) != 0;
			double x = east ? b.maxX : b.minX, y = top ? b.maxY : b.minY, z = south ? b.maxZ : b.minZ;
			line(pose, buffer, x, y, z, x + (east ? -lx : lx), y, z, color, width);
			line(pose, buffer, x, y, z, x, y + (top ? -ly : ly), z, color, width);
			line(pose, buffer, x, y, z, x, y, z + (south ? -lz : lz), color, width);
		}
	}

	private static void line(PoseStack.Pose pose, VertexConsumer buffer, double x1, double y1, double z1,
			double x2, double y2, double z2, int color, float width) {
		float nx = (float) (x2 - x1), ny = (float) (y2 - y1), nz = (float) (z2 - z1);
		float length = Mth.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0e-4f) return;
		nx /= length;
		ny /= length;
		nz /= length;
		buffer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width);
		buffer.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width);
	}

	private static void faces(PoseStack.Pose pose, VertexConsumer buffer, AABB b, int faces, int color) {
		float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
		float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
		for (Direction direction : Direction.values()) {
			if ((faces & (1 << direction.ordinal())) == 0) continue;
			switch (direction) {
				case DOWN -> quad(pose, buffer, color, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
				case UP -> quad(pose, buffer, color, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
				case NORTH -> quad(pose, buffer, color, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
				case SOUTH -> quad(pose, buffer, color, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
				case WEST -> quad(pose, buffer, color, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
				case EAST -> quad(pose, buffer, color, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
			}
		}
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		buffer.addVertex(pose, ax, ay, az).setColor(color);
		buffer.addVertex(pose, bx, by, bz).setColor(color);
		buffer.addVertex(pose, cx, cy, cz).setColor(color);
		buffer.addVertex(pose, dx, dy, dz).setColor(color);
	}
}
