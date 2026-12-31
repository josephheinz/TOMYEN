package com.jheinz.tomyen.client.arsenal.techa;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.arsenal.techa.AnchorProjectileEntity;
import com.jheinz.tomyen.arsenal.techa.CryoFoamEntity;
import com.jheinz.tomyen.arsenal.techa.SwarmMissileEntity;

/**
 * Crisp lightweight 3D voxel projectile renderers for Weird Ranged & Tech Weapons (Part A):
 * <ul>
 * <li>{@link CryoFoamRenderer} — glowing icy-cyan pressurized cryo-foam glob</li>
 * <li>{@link AnchorRenderer} — heavy barbed iron &amp; bronze ship anchor oriented along flight path</li>
 * <li>{@link SwarmMissileRenderer} — sleek white/red homing micro-missile with glowing thruster plume</li>
 * </ul>
 */
public final class TechProjectileRenderers {
	private static final Identifier WHITE = MyMod.id("textures/entity/ufo/ufo.png");
	private static final RenderType SOLID = RenderTypes.entityCutout(WHITE);
	private static final RenderType GLASS = RenderTypes.entityTranslucent(WHITE);
	private static final RenderType GLOW = RenderTypes.eyes(WHITE);

	private TechProjectileRenderers() {
	}

	public static class OrientedState extends EntityRenderState {
		float yaw;
		float pitch;
	}

	private static void extractOrientation(Entity entity, OrientedState state, float partialTicks) {
		Vec3 vel = entity.getDeltaMovement();
		if (vel.lengthSqr() > 1.0e-6) {
			state.yaw = (float) Math.toDegrees(Mth.atan2(vel.x, vel.z));
			state.pitch = (float) Math.toDegrees(Mth.atan2(vel.y, vel.horizontalDistance()));
		} else {
			state.yaw = entity.getViewYRot(partialTicks);
			state.pitch = entity.getViewXRot(partialTicks);
		}
	}

	// ------------------------------------------------------------------------------------------------ Cryo-Foam Glob

	public static class CryoFoamRenderer extends EntityRenderer<CryoFoamEntity, EntityRenderState> {
		public CryoFoamRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public EntityRenderState createRenderState() {
			return new EntityRenderState();
		}

		@Override
		protected int getBlockLightLevel(CryoFoamEntity entity, BlockPos pos) {
			return 12;
		}

		@Override
		public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.16f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.ageInTicks * 18.0f);
			poseStack.rotateDegrees(Axis.XP, state.ageInTicks * 13.0f);
			float pulse = 1.0f + 0.12f * Mth.sin(state.ageInTicks * 0.7f);
			poseStack.scale(pulse, pulse, pulse);

			collector.submitCustomGeometry(poseStack, GLOW, (pose, buf) ->
					box(pose, buf, -0.09f, -0.09f, -0.09f, 0.09f, 0.09f, 0.09f, 0xFFE6FFFF, 0xF000F0));
			collector.submitCustomGeometry(poseStack, GLASS, (pose, buf) -> {
				box(pose, buf, -0.15f, -0.14f, -0.15f, 0.15f, 0.14f, 0.15f, 0xC86EEBFF, 0xF000F0);
				box(pose, buf, -0.19f, -0.08f, -0.08f, 0.19f, 0.08f, 0.08f, 0xB0A6F8FF, 0xF000F0);
			});

			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// -------------------------------------------------------------------------------------------- Ship Anchor Harpoon

	public static class AnchorRenderer extends EntityRenderer<AnchorProjectileEntity, OrientedState> {
		public AnchorRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public OrientedState createRenderState() {
			return new OrientedState();
		}

		@Override
		public void extractRenderState(AnchorProjectileEntity entity, OrientedState state, float partialTicks) {
			super.extractRenderState(entity, state, partialTicks);
			extractOrientation(entity, state, partialTicks);
		}

		@Override
		public void submit(OrientedState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.25f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.yaw);
			poseStack.rotateDegrees(Axis.XP, -state.pitch);

			int light = state.lightCoords;
			// Local +Z is forward tip of the anchor
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				// Central forged iron shank & spear tip
				box(pose, buf, -0.07f, -0.07f, -0.45f, 0.07f, 0.07f, 0.45f, 0xFF464F5E, light);
				box(pose, buf, -0.10f, -0.10f, 0.35f, 0.10f, 0.10f, 0.58f, 0xFFA4B3C4, light);
				// Nautical bronze crossbar stock near rear
				box(pose, buf, -0.26f, -0.06f, -0.28f, 0.26f, 0.06f, -0.16f, 0xFF9C764D, light);
				// Rear iron chain shackle loop
				box(pose, buf, -0.10f, -0.10f, -0.58f, 0.10f, 0.10f, -0.44f, 0xFF313742, light);
			});

			// Swept-back barbed left & right steel anchor flukes
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.0f, 0.36f);
			poseStack.rotateDegrees(Axis.YP, 45.0f);
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				box(pose, buf, -0.44f, -0.06f, -0.08f, 0.02f, 0.06f, 0.06f, 0xFF8392A6, light);
				box(pose, buf, -0.48f, -0.09f, -0.20f, -0.34f, 0.09f, 0.04f, 0xFFB8C7D9, light);
			});
			poseStack.popPose();

			poseStack.pushPose();
			poseStack.translate(0.0f, 0.0f, 0.36f);
			poseStack.rotateDegrees(Axis.YP, -45.0f);
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				box(pose, buf, -0.02f, -0.06f, -0.08f, 0.44f, 0.06f, 0.06f, 0xFF8392A6, light);
				box(pose, buf, 0.34f, -0.09f, -0.20f, 0.48f, 0.09f, 0.04f, 0xFFB8C7D9, light);
			});
			poseStack.popPose();

			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// ----------------------------------------------------------------------------------------------- Swarm Micro-Missile

	public static class SwarmMissileRenderer extends EntityRenderer<SwarmMissileEntity, OrientedState> {
		public SwarmMissileRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public OrientedState createRenderState() {
			return new OrientedState();
		}

		@Override
		public void extractRenderState(SwarmMissileEntity entity, OrientedState state, float partialTicks) {
			super.extractRenderState(entity, state, partialTicks);
			extractOrientation(entity, state, partialTicks);
		}

		@Override
		protected int getBlockLightLevel(SwarmMissileEntity entity, BlockPos pos) {
			return 12;
		}

		@Override
		public void submit(OrientedState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.16f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.yaw);
			poseStack.rotateDegrees(Axis.XP, -state.pitch);
			poseStack.rotateDegrees(Axis.ZP, state.ageInTicks * 22.0f);

			int light = state.lightCoords;
			// Local +Z is nosecone forward
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				// Crisp white missile body
				box(pose, buf, -0.06f, -0.06f, -0.22f, 0.06f, 0.06f, 0.16f, 0xFFE8EEF7, light);
				// Bright crimson red warhead nosecone
				box(pose, buf, -0.055f, -0.055f, 0.16f, 0.055f, 0.055f, 0.30f, 0xFFE0342E, light);
				// Dark tactical stabilizer fins at rear
				box(pose, buf, -0.14f, -0.015f, -0.26f, 0.14f, 0.015f, -0.12f, 0xFF2B3240, light);
				box(pose, buf, -0.015f, -0.14f, -0.26f, 0.015f, 0.14f, -0.12f, 0xFF2B3240, light);
			});
			// Glowing orange-gold thruster plume
			collector.submitCustomGeometry(poseStack, GLOW, (pose, buf) ->
					box(pose, buf, -0.05f, -0.05f, -0.34f, 0.05f, 0.05f, -0.22f, 0xFFFFB038, 0xF000F0));

			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// ----------------------------------------------------------------------------------------------- Box Mesh Utility

	private static void box(PoseStack.Pose pose, VertexConsumer buf,
			float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
		int top = shade(argb, 1.0f);
		int sideX = shade(argb, 0.82f);
		int sideZ = shade(argb, 0.90f);
		int bot = shade(argb, 0.68f);

		// +Y (up)
		quad(pose, buf, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, top, light);
		// -Y (down)
		quad(pose, buf, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, bot, light);
		// +Z (south / forward)
		quad(pose, buf, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, sideZ, light);
		// -Z (north / back)
		quad(pose, buf, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, sideZ, light);
		// +X (east)
		quad(pose, buf, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, sideX, light);
		// -X (west)
		quad(pose, buf, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, sideX, light);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buf,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float x2, float y2, float z2, float x3, float y3, float z3,
			float nx, float ny, float nz, int argb, int light) {
		buf.addVertex(pose, x0, y0, z0).setColor(argb).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x1, y1, z1).setColor(argb).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x2, y2, z2).setColor(argb).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x3, y3, z3).setColor(argb).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}

	private static int shade(int argb, float f) {
		int a = (argb >>> 24) & 0xFF;
		int r = Math.min(255, Math.round(((argb >>> 16) & 0xFF) * f));
		int g = Math.min(255, Math.round(((argb >>> 8) & 0xFF) * f));
		int b = Math.min(255, Math.round((argb & 0xFF) * f));
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
