package com.jheinz.tomyen.client.arsenal.trick;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.arsenal.trick.ThermalDiscEntity;
import com.jheinz.tomyen.arsenal.trick.TrickWeapons;

/** Renders the boomerang Thermal Saw-Disc spinning flat through the air using its 3D item model. */
public class ThermalDiscRenderer extends EntityRenderer<ThermalDiscEntity, ThermalDiscRenderer.State> {
	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float spin;
		int heat;
	}

	private final ItemModelResolver itemModelResolver;

	public ThermalDiscRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	protected int getBlockLightLevel(ThermalDiscEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThermalDiscEntity disc, State state, float partialTicks) {
		super.extractRenderState(disc, state, partialTicks);
		state.item.clear();
		itemModelResolver.updateForNonLiving(state.item, new ItemStack(TrickWeapons.THERMAL_SAW_DISC), ItemDisplayContext.FIXED, disc);
		state.heat = disc.heatTier();
		state.spin = (disc.tickCount + partialTicks) * (42.0f + state.heat * 14.0f);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.14f, 0.0f);
		// Lay the circular sawblade flat horizontally and spin rapidly around Y!
		poseStack.rotateDegrees(Axis.YP, state.spin);
		poseStack.rotateDegrees(Axis.XP, 90.0f);
		float s = 0.95f + state.heat * 0.08f;
		poseStack.scale(s, s, s);
		state.item.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
