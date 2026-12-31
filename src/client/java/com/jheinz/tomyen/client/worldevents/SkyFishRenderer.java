package com.jheinz.tomyen.client.worldevents;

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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

import com.jheinz.tomyen.worldevents.fishrain.SkyFishEntity;

/**
 * Renders tumbling airborne fish during Raining Fish as spinning fish items (and flopping on the ground upon landing).
 */
public class SkyFishRenderer extends EntityRenderer<SkyFishEntity, SkyFishRenderer.State> {
	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float spin;
		float wobble;
		boolean landed;
	}

	private final ItemModelResolver itemModelResolver;

	public SkyFishRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SkyFishEntity fish, State state, float partialTicks) {
		super.extractRenderState(fish, state, partialTicks);
		state.item.clear();
		itemModelResolver.updateForNonLiving(state.item, fish.getFishItem(), ItemDisplayContext.GROUND, fish);
		float age = fish.tickCount + partialTicks;
		state.landed = fish.isLanded();
		state.spin = age * fish.getSpinSpeed();
		state.wobble = Mth.sin(age * 0.85f) * 35.0f;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.0f, 0.25f, 0.0f);
		if (state.landed) {
			poseStack.rotateDegrees(Axis.XP, 90.0f);
			poseStack.rotateDegrees(Axis.ZP, state.wobble);
		} else {
			poseStack.rotateDegrees(Axis.YP, state.spin);
			poseStack.rotateDegrees(Axis.ZP, state.spin * 0.85f);
			poseStack.rotateDegrees(Axis.XP, state.wobble);
		}
		poseStack.scale(1.45f, 1.45f, 1.45f);
		state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
