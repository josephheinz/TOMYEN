package com.jheinz.tomyen.client.boss.crimson;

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
import com.jheinz.tomyen.boss.crimson.BloodSigilProjectile;

/**
 * Renders {@link BloodSigilProjectile} as a glowing, rapidly rotating crimson vampire rune sigil
 * with a counter-spinning inner arcane core.
 */
public class BloodSigilRenderer extends EntityRenderer<BloodSigilProjectile, EntityRenderState> {
	private static final RenderType SIGIL_GLOW =
			RenderTypes.eyes(MyMod.id("textures/entity/crimson_sovereign/blood_sigil.png"));

	public BloodSigilRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected int getBlockLightLevel(BloodSigilProjectile entity, BlockPos pos) {
		return 15;
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState camera) {
		float age = state.ageInTicks;
		float pulse = 1.0f + 0.12f * Mth.sin(age * 0.55f);

		poseStack.pushPose();
		poseStack.translate(0.0f, 0.28f, 0.0f);
		poseStack.rotate(camera.orientation);

		// Outer spinning crimson rune ring
		poseStack.pushPose();
		poseStack.rotate(Axis.ZP.rotation(age * 0.28f));
		poseStack.scale(0.95f * pulse, 0.95f * pulse, 0.95f * pulse);
		collector.submitCustomGeometry(poseStack, SIGIL_GLOW, (pose, buffer) -> quad(pose, buffer, 0xFFFF384C));
		poseStack.popPose();

		// Counter-rotating blazing inner core
		poseStack.pushPose();
		poseStack.rotate(Axis.ZP.rotation(-age * 0.48f));
		poseStack.scale(0.52f, 0.52f, 0.52f);
		collector.submitCustomGeometry(poseStack, SIGIL_GLOW, (pose, buffer) -> quad(pose, buffer, 0xFFFFC0C8));
		poseStack.popPose();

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
		buffer.addVertex(pose, x, y, 0.0f).setColor(color).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}
}
