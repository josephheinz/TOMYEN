package com.jheinz.tomyen.client.boss.starbound;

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
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.starbound.StarShardProjectile;

/** Renders {@link StarShardProjectile} as a spinning blazing white-violet starlight crystal flare. */
public class StarShardRenderer extends EntityRenderer<StarShardProjectile, EntityRenderState> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/starbound_core/star_shard.png"));

	public StarShardRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(StarShardProjectile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.25f, 0.0f);
		poseStack.rotate(camera.orientation);
		poseStack.rotate(Axis.ZP.rotation(state.ageInTicks * 0.35f));

		float pulse = 1.0f + 0.14f * Mth.sin(state.ageInTicks * 0.9f);
		drawLayer(poseStack, collector, 1.15f * pulse, 0xD8C678FF);
		drawLayer(poseStack, collector, 0.62f, 0xFFFFFFFF);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	private static void drawLayer(PoseStack poseStack, SubmitNodeCollector collector, float size, int color) {
		poseStack.pushPose();
		poseStack.scale(size, size, size);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> {
			vertex(buffer, pose, -0.5f, -0.5f, 0, 1, color);
			vertex(buffer, pose,  0.5f, -0.5f, 1, 1, color);
			vertex(buffer, pose,  0.5f,  0.5f, 1, 0, color);
			vertex(buffer, pose, -0.5f,  0.5f, 0, 0, color);
		});
		poseStack.popPose();
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, int u, int v, int color) {
		buffer.addVertex(pose, x, y, 0.0f)
				.setColor(color)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(0xF000F0)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}
}
