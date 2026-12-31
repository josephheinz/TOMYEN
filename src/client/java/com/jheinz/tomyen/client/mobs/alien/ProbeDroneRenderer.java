package com.jheinz.tomyen.client.mobs.alien;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.alien.ProbeDrone;

/**
 * Renders the Probe Drone with its glowing emerald-cyan lens eye ({@link EyesLayer}) AND a translucent downward
 * emerald-cyan scanning cone projected from its bottom emitter.
 */
public class ProbeDroneRenderer extends MobRenderer<ProbeDrone, ProbeDroneRenderState, ProbeDroneModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/alien/probe_drone.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/alien/probe_drone_glow.png"));
	private static final RenderType BEAM = RenderTypes.entityTranslucent(MyMod.id("textures/entity/alien/probe_beam.png"));
	private static final int CONE_SIDES = 8;

	public ProbeDroneRenderer(EntityRendererProvider.Context context) {
		super(context, new ProbeDroneModel(context.bakeLayer(ProbeDroneModel.LAYER)), 0.45f);
		addLayer(new ProbeDroneGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(ProbeDroneRenderState state) {
		return TEXTURE;
	}

	@Override
	public ProbeDroneRenderState createRenderState() {
		return new ProbeDroneRenderState();
	}

	@Override
	public void extractRenderState(ProbeDrone entity, ProbeDroneRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.scanning = entity.isScanning();
		state.scanFraction = entity.scanFraction();
	}

	@Override
	protected AABB getBoundingBoxForCulling(ProbeDrone entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).expandTowards(0.0, -4.5, 0.0).inflate(1.5, 0.5, 1.5);
	}

	@Override
	public void submit(ProbeDroneRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		// Render translucent downward emerald-cyan scanning beam cone below the emitter
		float pulse = 0.85f + 0.15f * Mth.sin(state.ageInTicks * (state.scanning ? 0.5f : 0.15f));
		float height = state.scanning ? 3.6f : 2.1f;
		float topRadius = 0.18f;
		float bottomRadius = state.scanning ? (1.15f + 0.3f * state.scanFraction) : 0.65f;
		float alpha = (state.scanning ? (0.48f + 0.32f * state.scanFraction) : 0.28f) * pulse;
		int topColor = ARGB.colorFromFloat(alpha, 0.55f, 1.0f, 0.88f);
		int botColor = ARGB.colorFromFloat(alpha * 0.25f, 0.16f, 0.92f, 0.72f);
		float spin = state.ageInTicks * (state.scanning ? 0.08f : 0.025f);
		float emitterY = 0.22f - Mth.sin(state.ageInTicks * 0.12f) * 0.07f;

		poseStack.pushPose();
		poseStack.translate(0.0f, emitterY, 0.0f);
		collector.order(2).submitCustomGeometry(poseStack, BEAM, (pose, buffer) -> {
			for (int i = 0; i < CONE_SIDES; i++) {
				float a0 = spin + Mth.TWO_PI * i / CONE_SIDES;
				float a1 = spin + Mth.TWO_PI * (i + 1) / CONE_SIDES;
				float tx0 = Mth.cos(a0) * topRadius;
				float tz0 = Mth.sin(a0) * topRadius;
				float tx1 = Mth.cos(a1) * topRadius;
				float tz1 = Mth.sin(a1) * topRadius;
				float bx0 = Mth.cos(a0) * bottomRadius;
				float bz0 = Mth.sin(a0) * bottomRadius;
				float bx1 = Mth.cos(a1) * bottomRadius;
				float bz1 = Mth.sin(a1) * bottomRadius;

				// Outer face
				quad(buffer, pose, tx0, 0.0f, tz0, tx1, 0.0f, tz1, bx1, -height, bz1, bx0, -height, bz0, topColor, botColor);
				// Inner face so cone is visible from every angle
				quad(buffer, pose, tx1, 0.0f, tz1, tx0, 0.0f, tz0, bx0, -height, bz0, bx1, -height, bz1, topColor, botColor);
			}
		});
		poseStack.popPose();
	}

	private static void quad(VertexConsumer buffer, PoseStack.Pose pose,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float x2, float y2, float z2, float x3, float y3, float z3,
			int topColor, int botColor) {
		buffer.addVertex(pose, x0, y0, z0).setColor(topColor).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0).setNormal(pose, 0.0f, 1.0f, 0.0f);
		buffer.addVertex(pose, x1, y1, z1).setColor(topColor).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0).setNormal(pose, 0.0f, 1.0f, 0.0f);
		buffer.addVertex(pose, x2, y2, z2).setColor(botColor).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0).setNormal(pose, 0.0f, 1.0f, 0.0f);
		buffer.addVertex(pose, x3, y3, z3).setColor(botColor).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0).setNormal(pose, 0.0f, 1.0f, 0.0f);
	}

	private static class ProbeDroneGlowLayer extends EyesLayer<ProbeDroneRenderState, ProbeDroneModel> {
		ProbeDroneGlowLayer(ProbeDroneRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
