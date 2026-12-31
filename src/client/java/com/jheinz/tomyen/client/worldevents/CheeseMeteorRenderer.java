package com.jheinz.tomyen.client.worldevents;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.worldevents.cheese.CheeseMeteorEntity;
import com.jheinz.tomyen.worldevents.cheese.MoonCheese;

/**
 * Renders a falling Moon Cheese Meteorite: a bright golden-cheese fireball glow surrounding a spinning chunk of
 * Crusted Moon Cheese.
 */
public class CheeseMeteorRenderer extends EntityRenderer<CheeseMeteorEntity, CheeseMeteorRenderer.State> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/meteor.png"));

	public static class State extends EntityRenderState {
		final ItemStackRenderState core = new ItemStackRenderState();
		float spin;
	}

	private final ItemModelResolver itemModelResolver;

	public CheeseMeteorRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	protected int getBlockLightLevel(CheeseMeteorEntity meteor, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CheeseMeteorEntity meteor, State state, float partialTicks) {
		super.extractRenderState(meteor, state, partialTicks);
		state.core.clear();
		itemModelResolver.updateForNonLiving(state.core, new ItemStack(MoonCheese.CRUSTED_MOON_CHEESE), ItemDisplayContext.FIXED, meteor);
		state.spin = (meteor.tickCount + partialTicks) * 16.0f;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		// Tumbling crusted moon cheese core
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.5f, 0.0f);
		poseStack.rotateDegrees(Axis.YP, state.spin);
		poseStack.rotateDegrees(Axis.XP, state.spin * 0.7f);
		poseStack.scale(1.45f, 1.45f, 1.45f);
		state.core.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();

		// Warm golden-butter fireball halo facing the camera
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.5f, 0.0f);
		poseStack.rotate(camera.orientation);
		float flicker = 1.0f + 0.09f * Mth.sin(state.ageInTicks * 1.9f);
		layer(poseStack, collector, 3.4f * flicker, 0xC0FFD140);
		layer(poseStack, collector, 1.55f, 0xFFFFF6CC);
		poseStack.popPose();

		super.submit(state, poseStack, collector, camera);
	}

	private static void layer(PoseStack poseStack, SubmitNodeCollector collector, float size, int color) {
		poseStack.pushPose();
		poseStack.scale(size, size, size);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, color));
		poseStack.popPose();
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
}
