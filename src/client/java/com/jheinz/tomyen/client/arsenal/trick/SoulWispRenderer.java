package com.jheinz.tomyen.client.arsenal.trick;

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
import com.jheinz.tomyen.arsenal.trick.SoulWispProjectileEntity;

/** Renders the homing cyan spectral soul wisps unleashed by the Grave-Harvester Scythe. */
public class SoulWispRenderer extends EntityRenderer<SoulWispProjectileEntity, EntityRenderState> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/light_orb.png"));

	public SoulWispRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(SoulWispProjectileEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.16f, 0.0f);
		poseStack.rotate(camera.orientation);
		float pulse = 1.0f + 0.18f * Mth.sin(state.ageInTicks * 0.7f);
		poseStack.pushPose();
		poseStack.scale(1.05f * pulse, 1.05f * pulse, 1.05f * pulse);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xB836D8EA));
		poseStack.popPose();
		poseStack.scale(0.46f * pulse, 0.46f * pulse, 0.46f * pulse);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xFFE8FFFF));
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color) {
		v(buffer, pose, -0.5f, -0.5f, 0, 1, color);
		v(buffer, pose, 0.5f, -0.5f, 1, 1, color);
		v(buffer, pose, 0.5f, 0.5f, 1, 0, color);
		v(buffer, pose, -0.5f, 0.5f, 0, 0, color);
	}

	private static void v(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, int u, int v, int color) {
		buffer.addVertex(pose, x, y, 0.0f).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}
}
