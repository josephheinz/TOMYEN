package com.jheinz.tomyen.client.wacky;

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
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.wacky.microwave.MicrowaveBlock;
import com.jheinz.tomyen.wacky.microwave.MicrowaveBlockEntity;

/**
 * Lightweight BER that spins the active microwaved item on top of the glowing turntable inside {@link MicrowaveBlock}!
 */
public class MicrowaveRenderer implements BlockEntityRenderer<MicrowaveBlockEntity, MicrowaveRenderer.State> {
	public static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean active;
		float time;
		Direction facing = Direction.NORTH;
	}

	private final ItemModelResolver itemModelResolver;

	public MicrowaveRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MicrowaveBlockEntity mw, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(mw, state, partialTicks, cameraPosition, breakProgress);
		ItemStack item = mw.cookingItem();
		state.active = !item.isEmpty();
		state.item.clear();
		BlockState bs = mw.getBlockState();
		state.facing = bs.hasProperty(MicrowaveBlock.FACING) ? bs.getValue(MicrowaveBlock.FACING) : Direction.NORTH;
		if (state.active && mw.getLevel() != null) {
			itemModelResolver.updateForTopItem(state.item, item, ItemDisplayContext.FIXED, mw.getLevel(), null,
					(int) mw.getBlockPos().asLong());
			state.time = (mw.getLevel().getGameTime() % 36000L) + partialTicks;
		} else {
			state.time = 0.0f;
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.active || state.item.isEmpty()) {
			return;
		}
		// Turntable sits slightly to the door side (+X in model space for NORTH facing -> x=9.75/16, z=7.5/16)
		float ox = 0.11f;
		float oz = -0.03f;
		float rx;
		float rz;
		switch (state.facing) {
			case SOUTH -> { rx = -ox; rz = -oz; }
			case EAST  -> { rx = -oz; rz =  ox; }
			case WEST  -> { rx =  oz; rz = -ox; }
			default    -> { rx =  ox; rz =  oz; }
		}

		float spin = (state.time * 9.0f) % 360.0f;
		poseStack.pushPose();
		poseStack.translate(0.5f + rx, 0.28f, 0.5f + rz);
		poseStack.rotate(Axis.YP.rotationDegrees(spin));
		poseStack.rotate(Axis.XP.rotationDegrees(72.0f));
		poseStack.scale(0.30f, 0.30f, 0.30f);
		state.item.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}
}
