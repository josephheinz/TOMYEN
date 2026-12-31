package com.jheinz.tomyen.client.boss.matriarch;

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
import com.jheinz.tomyen.boss.matriarch.AbyssalBrineProjectile;

/**
 * Billboarded glowing cyan-brine orb renderer for {@link AbyssalBrineProjectile}.
 */
public class AbyssalBrineRenderer extends EntityRenderer<AbyssalBrineProjectile, EntityRenderState> {
	private static final RenderType ORB =
			RenderTypes.entityTranslucent(MyMod.id("textures/entity/dread_catfish_matriarch/abyssal_brine.png"));
	private static final RenderType GLOW =
			RenderTypes.eyes(MyMod.id("textures/entity/dread_catfish_matriarch/abyssal_brine.png"));

	public AbyssalBrineRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(AbyssalBrineProjectile orb, BlockPos pos) {
		return 14;
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.25f, 0.0f);
		poseStack.rotate(camera.orientation);
		float pulse = 0.72f + 0.1f * Mth.sin(state.ageInTicks * 0.7f);
		poseStack.pushPose();
		poseStack.scale(pulse, pulse, pulse);
		collector.submitCustomGeometry(poseStack, ORB, (pose, buffer) -> quad(pose, buffer, 0xE0FFFFFF));
		poseStack.popPose();
		float core = pulse * 0.62f;
		poseStack.scale(core, core, core);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xCC7CF7FF));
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
