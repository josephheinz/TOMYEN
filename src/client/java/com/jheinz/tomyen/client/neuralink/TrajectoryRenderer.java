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
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.arsenal.techa.AnchorCannonItem;
import com.jheinz.tomyen.arsenal.techa.CryoFoamCannonItem;
import com.jheinz.tomyen.arsenal.techb.PlatformFoamGunItem;
import com.jheinz.tomyen.banana.BananaPeelItem;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.launcher.RocketLauncherItem;
import com.jheinz.tomyen.napalm.NapalmGrenadeItem;
import com.jheinz.tomyen.neuralink.NeuralinkItem;
import com.jheinz.tomyen.neuralink.NeuralinkModule;
import com.jheinz.tomyen.survival.ThrowableItem;

/**
 * Ballistics Predictor ({@link NeuralinkModule#TRAJECTORY_HUD}):
 * simulates a lightweight 30-step parabolic arc for held bows, crossbows, throwables/grenades,
 * RPG-7, Anchor Cannon, Cryo-Foam Cannon, Platform Foam Gun, and Banana Peels, rendering crisp
 * dotted amber trajectory markers and a landing ring!
 */
public final class TrajectoryRenderer {
	private static final RenderPipeline LINES_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
			.withLocation(MyMod.id("pipeline/neural_trajectory_lines"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
			.build();
	private static final RenderType LINES = RenderType.create("tomyen_neural_trajectory_lines",
			RenderSetup.builder(LINES_PIPELINE).createRenderSetup());

	private static final int MAX_STEPS = 30;
	private static final int AMBER = NeuralinkModule.TRAJECTORY_HUD.color();
	private static final int HIT_ENTITY_COLOR = 0xFF3352;

	private record Ballistics(double speed, double gravity, double drag, double yBoost, double accel, double maxSpeed) {
	}

	private TrajectoryRenderer() {
	}

	public static void submit(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null || !NeuralinkItem.isActive(player, NeuralinkModule.TRAJECTORY_HUD)) {
			return;
		}

		Ballistics ballistics = profileFor(player, player.getMainHandItem());
		if (ballistics == null) {
			ballistics = profileFor(player, player.getOffhandItem());
		}
		if (ballistics == null) {
			return;
		}

		float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		Vec3 eye = player.getEyePosition(partialTick);
		Vec3 look = player.getViewVector(partialTick).normalize();
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();

		// Start slightly below and right of eye so the arc never blocks the center crosshair
		Vec3 pos = eye.add(look.scale(0.55)).add(right.scale(0.18)).add(0.0, -0.14, 0.0);
		Vec3 vel = look.scale(ballistics.speed()).add(0.0, ballistics.yBoost(), 0.0);

		List<Vec3> points = new ArrayList<>(MAX_STEPS + 1);
		points.add(pos);

		Vec3 landingPos = null;
		Direction landingFace = Direction.UP;
		boolean hitEntity = false;

		for (int step = 0; step < MAX_STEPS; step++) {
			if (ballistics.accel() > 0.0 && step >= 3) {
				double spd = vel.length();
				if (spd > 1.0e-4 && spd < ballistics.maxSpeed()) {
					vel = vel.scale(Math.min(ballistics.maxSpeed(), spd + ballistics.accel()) / spd);
				}
			}

			Vec3 next = pos.add(vel);
			BlockHitResult blockHit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			Vec3 segEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : next;

			AABB sweep = new AABB(pos, segEnd).inflate(0.35);
			EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, pos, segEnd, sweep,
					e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable() && e.isAlive(),
					pos.distanceToSqr(segEnd));

			if (entityHit != null) {
				points.add(entityHit.getLocation());
				landingPos = entityHit.getLocation();
				hitEntity = true;
				break;
			}
			if (blockHit.getType() != HitResult.Type.MISS) {
				points.add(segEnd);
				landingPos = segEnd;
				landingFace = blockHit.getDirection();
				break;
			}

			points.add(next);
			pos = next;
			vel = vel.scale(ballistics.drag()).subtract(0.0, ballistics.gravity(), 0.0);
		}

		if (points.size() < 2) {
			return;
		}

		final Vec3 finalLanding = landingPos;
		final Direction finalFace = landingFace;
		final boolean finalHitEntity = hitEntity;
		final int ringColor = finalHitEntity ? HIT_ENTITY_COLOR : AMBER;
		final float width = Math.max(1.5f, mc.getWindow().getAppropriateLineWidth() * 1.15f);

		PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, LINES, (pose, buffer) -> {
			// Crisp dotted amber markers along the parabolic arc
			int count = points.size() - 1;
			for (int i = 0; i < count; i++) {
				Vec3 a = points.get(i).subtract(camera);
				Vec3 b = points.get(i + 1).subtract(camera);
				// Draw dash covering 55% of each step for clean dotted-line look
				Vec3 dashEnd = a.lerp(b, 0.55);
				float fade = Mth.clamp(1.0f - (i / (float) (MAX_STEPS + 4)) * 0.55f, 0.35f, 0.95f);
				int col = argb(fade, finalHitEntity && i >= count - 3 ? HIT_ENTITY_COLOR : AMBER);
				line(pose, buffer, a.x, a.y, a.z, dashEnd.x, dashEnd.y, dashEnd.z, col, width);
			}

			// Bright landing ring + crosshair ticks at impact point
			if (finalLanding != null) {
				drawLandingRing(pose, buffer, finalLanding.subtract(camera), finalFace, ringColor, width * 1.25f);
			}
		});
	}

	private static Ballistics profileFor(LocalPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		Item item = stack.getItem();
		if (item instanceof BowItem || stack.is(DataCenters.SMART_HOMING_BOW)) {
			float power = 1.0f;
			if (player.isUsingItem() && player.getUseItem() == stack) {
				power = Math.max(0.25f, BowItem.getPowerForTime(player.getTicksUsingItem()));
			}
			return new Ballistics(power * 3.0, 0.05, 0.99, 0.0, 0.0, 0.0);
		}
		if (item instanceof CrossbowItem) {
			return new Ballistics(3.15, 0.05, 0.99, 0.0, 0.0, 0.0);
		}
		if (item instanceof RocketLauncherItem) {
			return new Ballistics(2.0, 0.01, 1.0, 0.0, 0.25, 4.5);
		}
		if (item instanceof AnchorCannonItem) {
			return new Ballistics(2.05, 0.045, 0.99, 0.08, 0.0, 0.0);
		}
		if (item instanceof CryoFoamCannonItem) {
			return new Ballistics(1.45, 0.025, 0.99, 0.04, 0.0, 0.0);
		}
		if (item instanceof PlatformFoamGunItem) {
			return new Ballistics(1.75, 0.03, 0.99, 0.0, 0.0, 0.0);
		}
		if (item instanceof NapalmGrenadeItem) {
			return new Ballistics(1.2, 0.03, 0.99, 0.0, 0.0, 0.0);
		}
		if (item instanceof ThrowableItem) {
			return new Ballistics(1.15, 0.03, 0.99, 0.0, 0.0, 0.0);
		}
		if (item instanceof BananaPeelItem) {
			return new Ballistics(1.0, 0.03, 0.99, 0.0, 0.0, 0.0);
		}
		if (stack.is(Items.SNOWBALL) || stack.is(Items.ENDER_PEARL) || stack.is(Items.EGG)) {
			return new Ballistics(1.5, 0.03, 0.99, 0.0, 0.0, 0.0);
		}
		if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
			return new Ballistics(0.5, 0.05, 0.99, 0.0, 0.0, 0.0);
		}
		if (stack.is(Items.EXPERIENCE_BOTTLE)) {
			return new Ballistics(0.7, 0.07, 0.99, 0.0, 0.0, 0.0);
		}
		if (stack.is(Items.WIND_CHARGE)) {
			return new Ballistics(1.5, 0.0, 1.0, 0.0, 0.0, 0.0);
		}
		return null;
	}

	private static void drawLandingRing(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Direction face, int rgb, float width) {
		Vec3 normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
		Vec3 lifted = center.add(normal.scale(0.03));
		Vec3 u;
		Vec3 v;
		if (face.getAxis() == Direction.Axis.Y) {
			u = new Vec3(1.0, 0.0, 0.0);
			v = new Vec3(0.0, 0.0, 1.0);
		} else if (face.getAxis() == Direction.Axis.X) {
			u = new Vec3(0.0, 1.0, 0.0);
			v = new Vec3(0.0, 0.0, 1.0);
		} else {
			u = new Vec3(1.0, 0.0, 0.0);
			v = new Vec3(0.0, 1.0, 0.0);
		}

		double r = 0.48;
		int segs = 16;
		int outerCol = argb(0.95f, rgb);
		int innerCol = argb(0.85f, 0xFFF2D6);
		for (int i = 0; i < segs; i++) {
			double a0 = (Math.PI * 2.0 * i) / segs;
			double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
			Vec3 p0 = lifted.add(u.scale(Math.cos(a0) * r)).add(v.scale(Math.sin(a0) * r));
			Vec3 p1 = lifted.add(u.scale(Math.cos(a1) * r)).add(v.scale(Math.sin(a1) * r));
			line(pose, buffer, p0.x, p0.y, p0.z, p1.x, p1.y, p1.z, outerCol, width);
		}
		// Inner cross ticks
		double inner = 0.18;
		Vec3 u0 = lifted.add(u.scale(-inner)), u1 = lifted.add(u.scale(inner));
		Vec3 v0 = lifted.add(v.scale(-inner)), v1 = lifted.add(v.scale(inner));
		line(pose, buffer, u0.x, u0.y, u0.z, u1.x, u1.y, u1.z, innerCol, width);
		line(pose, buffer, v0.x, v0.y, v0.z, v1.x, v1.y, v1.z, innerCol, width);
	}

	private static int argb(float alpha, int rgb) {
		return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0xFFFFFF);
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
}
