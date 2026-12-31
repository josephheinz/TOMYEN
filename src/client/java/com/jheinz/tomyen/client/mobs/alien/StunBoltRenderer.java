package com.jheinz.tomyen.client.mobs.alien;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.alien.StunBoltProjectile;

/** Renders {@link StunBoltProjectile} as a bright pulsing cyan energy orb facing the camera. */
public class StunBoltRenderer extends EntityRenderer<StunBoltProjectile, EntityRenderState> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/alien/stun_bolt.png"));

	public StunBoltRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(StunBoltProjectile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.18f, 0.0f);
		poseStack.rotate(camera.orientation);
		float pulse = 1.0f + 0.16f * Mth.sin(state.ageInTicks * 0.9f);
		poseStack.pushPose();
		poseStack.scale(0.65f * pulse, 0.65f * pulse, 0.65f * pulse);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xCC48F5FF));
		poseStack.popPose();
		poseStack.scale(0.35f, 0.35f, 0.35f);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xFFFFFFFF));
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color) {
		vertex(buffer, pose, -0.5f, -0.5f, 0, 1, color);
		vertex(buffer, pose, 0.5f, -0.5f, 1, 1, color);
		vertex(buffer, pose, 0.5f, 0.5f, 1, 0, color);
		vertex(buffer, pose, -0.5f, 0.5f, 0, 0, color);
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, int u, int v, int color) {
		buffer.addVertex(pose, x, y, 0.0f).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0).setNormal(pose, 0.0f, 1.0f, 0.0f);
	}
}
