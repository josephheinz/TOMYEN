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

import com.jheinz.tomyen.datacenter.TransmutationTableBlockEntity;

/**
 * Renders the active transmutation target floating, spinning, and bobbing as a full-bright holographic projection
 * above the inlaid cyan-and-gold transmutation circle between the 4 brass emitter pylons!
 */
public class TransmutationTableRenderer
		implements BlockEntityRenderer<TransmutationTableBlockEntity, TransmutationTableRenderer.State> {
	public static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean active;
		boolean working;
		float time;
	}

	private final ItemModelResolver itemModelResolver;

	public TransmutationTableRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TransmutationTableBlockEntity table, State state, float partialTicks,
			Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(table, state, partialTicks, cameraPosition, breakProgress);
		ItemStack target = table.hologramStack();
		state.active = !target.isEmpty();
		state.working = table.isWorkingVisual();
		state.item.clear();
		if (state.active && table.getLevel() != null) {
			itemModelResolver.updateForTopItem(state.item, target, ItemDisplayContext.FIXED, table.getLevel(), null,
					(int) table.getBlockPos().asLong());
			state.time = (table.getLevel().getGameTime() % 72000L) + partialTicks;
		} else {
			state.time = 0.0f;
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.active || state.item.isEmpty()) {
			return;
		}
		float bob = Mth.sin(state.time * (state.working ? 0.11f : 0.06f)) * 0.055f;
		float spin = (state.time * (state.working ? 4.8f : 1.8f)) % 360.0f;

		poseStack.pushPose();
		poseStack.translate(0.5f, 1.07f + bob, 0.5f);
		poseStack.rotate(Axis.YP.rotationDegrees(spin));
		poseStack.scale(0.46f, 0.46f, 0.46f);
		state.item.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}
}
