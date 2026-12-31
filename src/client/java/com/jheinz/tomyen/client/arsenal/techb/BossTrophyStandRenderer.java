package com.jheinz.tomyen.client.arsenal.techb;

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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.arsenal.techb.BossTrophyStandBlockEntity;

/** Lightweight BER that floats &amp; gently rotates any mounted boss drop / trophy above the Boss Trophy Stand! */
public class BossTrophyStandRenderer implements BlockEntityRenderer<BossTrophyStandBlockEntity, BossTrophyStandRenderer.State> {
	public static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean hasTrophy;
		float time;
	}

	private final ItemModelResolver itemModelResolver;

	public BossTrophyStandRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BossTrophyStandBlockEntity stand, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(stand, state, partialTicks, cameraPosition, breakProgress);
		ItemStack trophy = stand.trophy();
		state.hasTrophy = !trophy.isEmpty();
		state.item.clear();
		if (state.hasTrophy && stand.getLevel() != null) {
			itemModelResolver.updateForTopItem(state.item, trophy, ItemDisplayContext.FIXED, stand.getLevel(), null,
					(int) stand.getBlockPos().asLong());
			state.time = (stand.getLevel().getGameTime() % 36000L) + partialTicks;
		} else {
			state.time = 0.0f;
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.hasTrophy || state.item.isEmpty()) {
			return;
		}
		float bob = Mth.sin(state.time * 0.08f) * 0.055f;
		float spin = (state.time * 2.1f) % 360.0f;
		poseStack.pushPose();
		poseStack.translate(0.5f, 1.08f + bob, 0.5f);
		poseStack.rotate(Axis.YP.rotationDegrees(spin));
		poseStack.scale(0.68f, 0.68f, 0.68f);
		state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}
}
