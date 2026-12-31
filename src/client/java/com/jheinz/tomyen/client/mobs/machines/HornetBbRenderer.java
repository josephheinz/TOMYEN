package com.jheinz.tomyen.client.mobs.machines;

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

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.HornetBbProjectile;

/**
 * Renders {@link HornetBbProjectile} as a gleaming camera-facing brass BB pellet with a warm amber tracer halo.
 */
public class HornetBbRenderer extends EntityRenderer<HornetBbProjectile, EntityRenderState> {
	private static final RenderType BB_TYPE = RenderTypes.entityCutout(MyMod.id("textures/entity/machines/hornet_bb.png"));
	private static final RenderType BB_GLOW = RenderTypes.eyes(MyMod.id("textures/entity/machines/hornet_bb.png"));

	public HornetBbRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(HornetBbProjectile bb, BlockPos pos) {
		return 12;
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.1f, 0.0f);
		poseStack.rotate(camera.orientation);
		poseStack.scale(0.28f, 0.28f, 0.28f);
		collector.submitCustomGeometry(poseStack, BB_TYPE, (pose, buffer) -> quad(pose, buffer, 0xFFFFFFFF));
		poseStack.scale(1.35f, 1.35f, 1.35f);
		collector.submitCustomGeometry(poseStack, BB_GLOW, (pose, buffer) -> quad(pose, buffer, 0x88FFCC44));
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
		buffer.addVertex(pose, x, y, 0.0f).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}
}
