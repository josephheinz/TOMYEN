package com.jheinz.tomyen.client.datacenter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.datacenter.ReforgeAnvilBlockEntity;

/**
 * Renders the slotted weapon, gun, armor, drill, or accessory floating & spinning inside the Neural Reforge Anvil's
 * glowing cyan-gold holographic calibration halo!
 */
public class ReforgeAnvilRenderer
		implements BlockEntityRenderer<ReforgeAnvilBlockEntity, ReforgeAnvilRenderer.State> {
	public static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean hasItem;
		boolean active;
		float time;
	}

	private final ItemModelResolver itemModelResolver;

	public ReforgeAnvilRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ReforgeAnvilBlockEntity anvil, State state, float partialTicks,
			Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(anvil, state, partialTicks, cameraPosition, breakProgress);
		ItemStack gear = anvil.displayGear();
		state.hasItem = !gear.isEmpty();
		state.active = anvil.isActiveVisual();
		state.item.clear();
		if (state.hasItem && anvil.getLevel() != null) {
			itemModelResolver.updateForTopItem(state.item, gear, ItemDisplayContext.FIXED, anvil.getLevel(), null,
					(int) anvil.getBlockPos().asLong());
			state.time = (anvil.getLevel().getGameTime() % 72000L) + partialTicks;
		} else {
			state.time = 0.0f;
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.hasItem || state.item.isEmpty()) {
			return;
		}
		float bob = Mth.sin(state.time * (state.active ? 0.10f : 0.05f)) * 0.04f;
		float spin = (state.time * (state.active ? 4.2f : 1.5f)) % 360.0f;

		poseStack.pushPose();
		poseStack.translate(0.5f, 0.96f + bob, 0.54f);
		poseStack.rotate(Axis.YP.rotationDegrees(spin));
		poseStack.scale(0.45f, 0.45f, 0.45f);
		state.item.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}
}
