package com.jheinz.tomyen.client.fusion.ranged;

import java.util.ArrayList;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fusion.ranged.ChumPelletProjectile;
import com.jheinz.tomyen.fusion.ranged.FeatherDartProjectile;
import com.jheinz.tomyen.fusion.ranged.HarpoonHookshotEntity;
import com.jheinz.tomyen.fusion.ranged.SoulVortexEntity;

/**
 * Crisp 3D voxel projectile renderers for the Ranged Item Fusions:
 * <ul>
 * <li>{@link ChumPelletRenderer} — tumbling scaly blue-green chum-fish chunk</li>
 * <li>{@link HarpoonHookshotRenderer} — barbed iron harpoon spearhead with 3 yellow-steel claw prongs &amp; taut cable</li>
 * <li>{@link FeatherDartRenderer} — sleek coral-and-steel cavitation dart fletched with midnight-black crow feathers</li>
 * <li>{@link SoulVortexRenderer} — howling counter-rotating cyan spectral cyclone</li>
 * </ul>
 */
public final class RangedFusionRenderers {
	private static final Identifier WHITE = MyMod.id("textures/entity/ufo/ufo.png");
	private static final RenderType SOLID = RenderTypes.entityCutout(WHITE);
	private static final RenderType GLASS = RenderTypes.entityTranslucent(WHITE);
	private static final RenderType GLOW = RenderTypes.eyes(WHITE);

	private RangedFusionRenderers() {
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

	// ----------------------------------------------------------------------------------------------- Chum Pellet

	public static class ChumPelletRenderer extends EntityRenderer<ChumPelletProjectile, EntityRenderState> {
		public ChumPelletRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public EntityRenderState createRenderState() {
			return new EntityRenderState();
		}

		@Override
		public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.14f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.ageInTicks * 24.0f);
			poseStack.rotateDegrees(Axis.XP, state.ageInTicks * 17.0f);
			int light = state.lightCoords;
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				// Scaly blue-green fish chunk body
				box(pose, buf, -0.09f, -0.07f, -0.14f, 0.09f, 0.08f, 0.12f, 0xFF4990A3, light);
				// Pale seafoam belly strip
				box(pose, buf, -0.07f, -0.10f, -0.11f, 0.07f, -0.06f, 0.10f, 0xFFAAD6CF, light);
				// Little fish tail fin at back
				box(pose, buf, -0.03f, -0.09f, -0.22f, 0.03f, 0.09f, -0.13f, 0xFF6DB4C2, light);
			});
			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// ------------------------------------------------------------------------------------------- Harpoon Hookshot

	public static class HarpoonHookshotRenderer extends EntityRenderer<HarpoonHookshotEntity, OrientedState> {
		public HarpoonHookshotRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected boolean affectedByCulling(HarpoonHookshotEntity entity) {
			// Keep rendering even when the spearhead is off-screen so the taut winch cable stays visible
			return false;
		}

		@Override
		public OrientedState createRenderState() {
			return new OrientedState();
		}

		@Override
		public void extractRenderState(HarpoonHookshotEntity hook, OrientedState state, float partialTicks) {
			super.extractRenderState(hook, state, partialTicks);
			extractOrientation(hook, state, partialTicks);
			Player player = hook.player();
			if (player == null) {
				state.leashStates = null;
				return;
			}
			if (state.leashStates == null || state.leashStates.size() != 1) {
				state.leashStates = new ArrayList<>(1);
				state.leashStates.add(new EntityRenderState.LeashState());
			}
			EntityRenderState.LeashState cable = state.leashStates.getFirst();
			Vec3 tip = hook.getPosition(partialTicks);
			BlockPos tipPos = BlockPos.containing(tip);
			BlockPos handPos = BlockPos.containing(player.getEyePosition(partialTicks));
			cable.offset = Vec3.ZERO;
			cable.start = tip;
			cable.end = player.getRopeHoldPosition(partialTicks);
			cable.startBlockLight = hook.level().getBrightness(LightLayer.BLOCK, tipPos);
			cable.endBlockLight = hook.level().getBrightness(LightLayer.BLOCK, handPos);
			cable.startSkyLight = hook.level().getBrightness(LightLayer.SKY, tipPos);
			cable.endSkyLight = hook.level().getBrightness(LightLayer.SKY, handPos);
			cable.slack = false;
		}

		@Override
		public void submit(OrientedState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.16f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.yaw);
			poseStack.rotateDegrees(Axis.XP, -state.pitch);
			int light = state.lightCoords;

			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				// Iron harpoon shaft & gleaming spear point (+Z forward)
				box(pose, buf, -0.04f, -0.04f, -0.35f, 0.04f, 0.04f, 0.30f, 0xFF4B5563, light);
				box(pose, buf, -0.06f, -0.06f, 0.25f, 0.06f, 0.06f, 0.48f, 0xFFBCCBE0, light);
				// Patina & brass collar behind claw prongs
				box(pose, buf, -0.10f, -0.10f, -0.22f, 0.10f, 0.10f, -0.08f, 0xFF4F8A73, light);
				box(pose, buf, -0.08f, -0.08f, -0.08f, 0.08f, 0.08f, 0.02f, 0xFFB58B36, light);
				// 3 yellow-and-steel mechanical grapple claw prongs around the shaft
				box(pose, buf, -0.035f, 0.08f, -0.08f, 0.035f, 0.18f, 0.12f, 0xFFE0A928, light);
				box(pose, buf, -0.18f, -0.14f, -0.08f, -0.07f, -0.05f, 0.12f, 0xFFE0A928, light);
				box(pose, buf, 0.07f, -0.14f, -0.08f, 0.18f, -0.05f, 0.12f, 0xFFE0A928, light);
			});

			// Swept-back steel harpoon barbs
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.0f, 0.28f);
			poseStack.rotateDegrees(Axis.YP, 45.0f);
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) ->
					box(pose, buf, -0.22f, -0.04f, -0.04f, 0.04f, 0.04f, 0.04f, 0xFFD6E4F5, light));
			poseStack.popPose();

			poseStack.pushPose();
			poseStack.translate(0.0f, 0.0f, 0.28f);
			poseStack.rotateDegrees(Axis.YP, -45.0f);
			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) ->
					box(pose, buf, -0.04f, -0.04f, -0.04f, 0.22f, 0.04f, 0.04f, 0xFFD6E4F5, light));
			poseStack.popPose();

			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// ----------------------------------------------------------------------------------------------- Feather Dart

	public static class FeatherDartRenderer extends EntityRenderer<FeatherDartProjectile, OrientedState> {
		public FeatherDartRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public OrientedState createRenderState() {
			return new OrientedState();
		}

		@Override
		public void extractRenderState(FeatherDartProjectile entity, OrientedState state, float partialTicks) {
			super.extractRenderState(entity, state, partialTicks);
			extractOrientation(entity, state, partialTicks);
		}

		@Override
		public void submit(OrientedState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			poseStack.pushPose();
			poseStack.translate(0.0f, 0.12f, 0.0f);
			poseStack.rotateDegrees(Axis.YP, state.yaw);
			poseStack.rotateDegrees(Axis.XP, -state.pitch);
			poseStack.rotateDegrees(Axis.ZP, state.ageInTicks * 28.0f);
			int light = state.lightCoords;

			collector.submitCustomGeometry(poseStack, SOLID, (pose, buf) -> {
				// Sleek coral-peach dart shaft
				box(pose, buf, -0.025f, -0.025f, -0.22f, 0.025f, 0.025f, 0.16f, 0xFFE6734E, light);
				// Gleaming steel needle tip
				box(pose, buf, -0.03f, -0.03f, 0.16f, 0.03f, 0.03f, 0.30f, 0xFFDCE6F5, light);
				// Glossy midnight-black crow-feather fletching vanes
				box(pose, buf, -0.11f, -0.012f, -0.26f, 0.11f, 0.012f, -0.08f, 0xFF1D2336, light);
				box(pose, buf, -0.012f, -0.11f, -0.26f, 0.012f, 0.11f, -0.08f, 0xFF283047, light);
			});

			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	// ------------------------------------------------------------------------------------------------ Soul Vortex

	public static class VortexState extends EntityRenderState {
		boolean empowered;
	}

	public static class SoulVortexRenderer extends EntityRenderer<SoulVortexEntity, VortexState> {
		public SoulVortexRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public VortexState createRenderState() {
			return new VortexState();
		}

		@Override
		public void extractRenderState(SoulVortexEntity entity, VortexState state, float partialTicks) {
			super.extractRenderState(entity, state, partialTicks);
			state.empowered = entity.isEmpowered();
		}

		@Override
		protected int getBlockLightLevel(SoulVortexEntity entity, BlockPos pos) {
			return 15;
		}

		@Override
		public void submit(VortexState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
			float scale = state.empowered ? 1.35f : 1.0f;
			float pulse = scale * (1.0f + 0.12f * Mth.sin(state.ageInTicks * 0.55f));

			poseStack.pushPose();
			poseStack.translate(0.0f, 0.55f, 0.0f);

			// Blazing spectral soul core
			poseStack.pushPose();
			poseStack.scale(pulse, pulse, pulse);
			poseStack.rotateDegrees(Axis.YP, state.ageInTicks * 22.0f);
			poseStack.rotateDegrees(Axis.XP, state.ageInTicks * 14.0f);
			collector.submitCustomGeometry(poseStack, GLOW, (pose, buf) ->
					box(pose, buf, -0.22f, -0.22f, -0.22f, 0.22f, 0.22f, 0.22f, 0xFFE3FFFF, 0xF000F0));
			poseStack.popPose();

			// Counter-rotating spectral cyan whirlwind rings
			poseStack.pushPose();
			poseStack.scale(scale, scale, scale);
			poseStack.rotateDegrees(Axis.YP, -state.ageInTicks * 28.0f);
			poseStack.rotateDegrees(Axis.ZP, 20.0f);
			collector.submitCustomGeometry(poseStack, GLASS, (pose, buf) -> {
				box(pose, buf, -0.68f, -0.10f, -0.14f, 0.68f, 0.10f, 0.14f, 0xB83CC9CF, 0xF000F0);
				box(pose, buf, -0.14f, -0.10f, -0.68f, 0.14f, 0.10f, 0.68f, 0xB83CC9CF, 0xF000F0);
			});
			poseStack.popPose();

			poseStack.pushPose();
			poseStack.scale(scale, scale, scale);
			poseStack.rotateDegrees(Axis.YP, state.ageInTicks * 19.0f);
			poseStack.rotateDegrees(Axis.XP, -25.0f);
			collector.submitCustomGeometry(poseStack, GLASS, (pose, buf) ->
					box(pose, buf, -0.48f, -0.36f, -0.48f, 0.48f, 0.36f, 0.48f, 0x7026A6B0, 0xF000F0));
			poseStack.popPose();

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

		quad(pose, buf, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, top, light);
		quad(pose, buf, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, bot, light);
		quad(pose, buf, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, sideZ, light);
		quad(pose, buf, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, sideZ, light);
		quad(pose, buf, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, sideX, light);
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
