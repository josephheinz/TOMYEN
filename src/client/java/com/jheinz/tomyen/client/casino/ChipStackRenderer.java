package com.jheinz.tomyen.client.casino;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.casino.ChipStackBlockEntity;

/**
 * 3D Renderer for sea-pickle-style placeable {@link ChipStackBlockEntity} stacks!
 * Renders 1 to 4 organic poker-chip barrels (up to 128 chips per block) with exact mixed-denomination layering,
 * contrasting edge spots, gold center medallions, and subtle hand-stacked horizontal jitter.
 */
public class ChipStackRenderer implements BlockEntityRenderer<ChipStackBlockEntity, ChipStackRenderer.State> {
	private static final float CHIP_R = 0.165f;
	private static final float CHIP_H = 0.030f;

	// Sea-pickle-style barrel centers (u, z) inside a 1x1 block for 1, 2, 3, or 4 barrels
	private static final float[][] CENTERS_1 = {{0.50f, 0.50f}};
	private static final float[][] CENTERS_2 = {{0.30f, 0.52f}, {0.70f, 0.48f}};
	private static final float[][] CENTERS_3 = {{0.30f, 0.32f}, {0.70f, 0.34f}, {0.50f, 0.70f}};
	private static final float[][] CENTERS_4 = {{0.29f, 0.29f}, {0.71f, 0.31f}, {0.31f, 0.71f}, {0.69f, 0.69f}};

	public static class State extends BlockEntityRenderState {
		int[] chips = new int[0];
		int worldLight = LightCoordsUtil.FULL_BRIGHT;
	}

	public ChipStackRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ChipStackBlockEntity be, State s, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, breakProgress);
		s.chips = be.chipsCopy();
		s.worldLight = be.getLevel() != null
				? LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos())
				: LightCoordsUtil.FULL_BRIGHT;
	}

	@Override
	public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (s.chips.length == 0) return;

		int n = s.chips.length;
		float[][] centers = n <= 16 ? CENTERS_1
				: n <= 32 ? CENTERS_2
				: n <= 48 ? CENTERS_3
				: CENTERS_4;
		int light = s.worldLight;

		// Note: CasinoRenderUtil.drawSingleChip uses table coords (x=u, z=-v), so pass v = -z to draw inside [0..1]x[0..1]!
		collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
			int[] heights = new int[centers.length];
			for (int i = 0; i < n; i++) {
				int barrelIdx = (i < 64) ? (i / 16) : (i % 4);
				if (barrelIdx >= centers.length) barrelIdx = centers.length - 1;
				int h = heights[barrelIdx]++;

				// Subtle deterministic hand-stacked offset so tall towers look physical
				int hash = (i * 73856093) ^ (barrelIdx * 19349663);
				float jx = (((hash & 7) - 3.5f) / 3.5f) * 0.005f;
				float jz = ((((hash >> 3) & 7) - 3.5f) / 3.5f) * 0.005f;

				float cx = centers[barrelIdx][0] + jx;
				float cz = -(centers[barrelIdx][1] + jz);
				float y = h * CHIP_H;
				CasinoRenderUtil.drawPlacedChip(pose, buf, cx, y, cz, CHIP_R, CHIP_H * 0.88f, s.chips[i], light);
			}
		});
	}
}
