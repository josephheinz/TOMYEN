package com.jheinz.tomyen.client.neuralink;

import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.neuralink.NeuralNetworking;
import com.jheinz.tomyen.neuralink.NeuralinkModule;
import com.jheinz.tomyen.neuralink.SonarPulse;

/**
 * 3D through-wall wireframe renderer for {@link NeuralinkModule#SONAR_PULSE}:
 * renders translucent teal outlines &amp; corner brackets on loot containers, spawners, trial vaults,
 * and nearby hostile boss/elite mobs for 6 seconds with an expanding spherical wavefront.
 */
public final class SonarVision {
	private static final RenderPipeline LINES_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
			.withLocation(MyMod.id("pipeline/neural_sonar_lines"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build();
	private static final RenderPipeline FILL_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
			.withLocation(MyMod.id("pipeline/neural_sonar_fill"))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build();
	private static final RenderType LINES = RenderType.create("tomyen_neural_sonar_lines",
			RenderSetup.builder(LINES_PIPELINE).createRenderSetup());
	private static final RenderType FILL = RenderType.create("tomyen_neural_sonar_fill",
			RenderSetup.builder(FILL_PIPELINE).createRenderSetup());

	private static final int TEAL = NeuralinkModule.SONAR_PULSE.color();
	private static final int SPAWNER_COLOR = 0xFF7B3B;
	private static final int VAULT_COLOR = 0xFFD84A;
	private static final int ELITE_COLOR = 0x2CE6B8;
	private static final double WAVE_SPEED = 42.0;
	private static final double BRACKET = 0.28;

	private record PingBlock(BlockPos pos, int color, boolean priority, double dist) {
	}

	private static List<PingBlock> blocks = List.of();
	private static List<Integer> entityIds = List.of();
	private static Vec3 pingOrigin = Vec3.ZERO;
	private static long startedAtMs;
	private static long expiresAtMs;

	private SonarVision() {
	}

	public static void apply(NeuralNetworking.SonarPing ping) {
		long now = Util.getMillis();
		startedAtMs = now;
		expiresAtMs = now + SonarPulse.DURATION_MS;
		pingOrigin = ping.origin();
		entityIds = ping.entityIds();

		List<PingBlock> built = new ArrayList<>(ping.blocks().size());
		for (NeuralNetworking.SonarBlock b : ping.blocks()) {
			int color = switch (b.kind()) {
				case NeuralNetworking.SonarBlock.VAULT -> VAULT_COLOR;
				case NeuralNetworking.SonarBlock.SPAWNER -> SPAWNER_COLOR;
				default -> TEAL;
			};
			boolean priority = b.kind() != NeuralNetworking.SonarBlock.CONTAINER;
			double dist = Math.sqrt(b.pos().distToCenterSqr(pingOrigin));
			built.add(new PingBlock(b.pos(), color, priority, dist));
		}
		blocks = built;
	}

	public static void clear() {
		blocks = List.of();
		entityIds = List.of();
		expiresAtMs = 0L;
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
		double waveFront = elapsedSec * WAVE_SPEED;
		float remainSec = (expiresAtMs - now) / 1000.0f;
		float fade = Mth.clamp(remainSec / 1.6f, 0.0f, 1.0f);
		float pulse = (0.72f + 0.28f * Mth.sin(now / 210.0f)) * fade;

		Vec3 camera = context.levelState().cameraRenderState.pos;
		float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float width = mc.getWindow().getAppropriateLineWidth();

		List<PingBlock> visibleBlocks = new ArrayList<>(blocks.size());
		for (PingBlock b : blocks) {
			if (b.dist() <= waveFront && !level.getBlockState(b.pos()).isAir()) {
				visibleBlocks.add(b);
			}
		}

		List<AABB> visibleEntities = new ArrayList<>(entityIds.size());
		for (int id : entityIds) {
			Entity e = level.getEntity(id);
			if (e != null && e.isAlive()) {
				Vec3 at = e.getPosition(partialTick);
				if (at.distanceTo(pingOrigin) <= waveFront) {
					visibleEntities.add(e.getBoundingBox().move(at.subtract(e.position())).inflate(0.08).move(camera.reverse()));
				}
			}
		}

		if (visibleBlocks.isEmpty() && visibleEntities.isEmpty()) {
			return;
		}

		PoseStack poseStack = context.poseStack();
		if (!visibleBlocks.isEmpty()) {
			context.submitNodeCollector().submitCustomGeometry(poseStack, FILL, (pose, buffer) -> {
				for (PingBlock b : visibleBlocks) {
					AABB box = new AABB(b.pos()).move(camera.reverse());
					faces(pose, buffer, box, argb((b.priority() ? 0.20f : 0.12f) * fade, b.color()));
				}
			});
		}

		context.submitNodeCollector().submitCustomGeometry(poseStack, LINES, (pose, buffer) -> {
			for (PingBlock b : visibleBlocks) {
				AABB box = new AABB(b.pos()).deflate(0.002).move(camera.reverse());
				edges(pose, buffer, box, argb(0.75f * fade, b.color()), width);
				if (b.priority()) {
					brackets(pose, buffer, new AABB(b.pos()).inflate(0.04).move(camera.reverse()),
							argb(pulse, b.color()), width * 1.6f);
				}
			}
			for (AABB box : visibleEntities) {
				edges(pose, buffer, box, argb(0.45f * fade, ELITE_COLOR), width);
				brackets(pose, buffer, box, argb(pulse, ELITE_COLOR), width * 1.7f);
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
		if (length < 1.0e-4f) {
			return;
		}
		nx /= length;
		ny /= length;
		nz /= length;
		buffer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width);
		buffer.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width);
	}

	private static void faces(PoseStack.Pose pose, VertexConsumer buffer, AABB b, int color) {
		float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
		float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
		for (Direction direction : Direction.values()) {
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
