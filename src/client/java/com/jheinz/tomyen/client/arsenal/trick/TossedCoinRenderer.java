package com.jheinz.tomyen.client.arsenal.trick;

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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.arsenal.trick.TossedCoinEntity;
import com.jheinz.tomyen.casino.Casinos;

/** Renders the spinning Casino Chip flipped mid-air by the Coin-Toss Marksman Pistol with a gleaming gold glint. */
public class TossedCoinRenderer extends EntityRenderer<TossedCoinEntity, TossedCoinRenderer.State> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/light_orb.png"));

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float spin;
		int glowColor;
	}

	private final ItemModelResolver itemModelResolver;

	public TossedCoinRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	protected int getBlockLightLevel(TossedCoinEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	private static Item chipItemFor(int value) {
		if (value >= 5000) return Casinos.CHIP_5000;
		if (value >= 1000) return Casinos.CHIP_1000;
		if (value >= 500) return Casinos.CHIP_500;
		if (value >= 100) return Casinos.CHIP_100;
		if (value >= 25) return Casinos.CHIP_25;
		if (value >= 5) return Casinos.CHIP_5;
		return Casinos.CHIP_1;
	}

	@Override
	public void extractRenderState(TossedCoinEntity entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		ItemStack stack = new ItemStack(chipItemFor(entity.chipValue()));
		state.item.clear();
		itemModelResolver.updateForNonLiving(state.item, stack, ItemDisplayContext.GROUND, entity);
		state.spin = (entity.tickCount + partialTicks) * 32.0f;
		state.glowColor = 0xAA000000 | (entity.colorRgb() & 0xFFFFFF);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.18f, 0.0f);

		// Soft gleaming golden target halo so players can easily spot & snipe mid-air coins!
		poseStack.pushPose();
		poseStack.rotate(camera.orientation);
		poseStack.scale(0.85f, 0.85f, 0.85f);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0x88FFE666));
		poseStack.popPose();

		// Tumbling spinning casino chip!
		poseStack.rotateDegrees(Axis.YP, state.spin * 0.7f);
		poseStack.rotateDegrees(Axis.XP, state.spin);
		poseStack.scale(1.25f, 1.25f, 1.25f);
		state.item.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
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
