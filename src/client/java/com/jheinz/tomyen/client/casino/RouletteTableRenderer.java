package com.jheinz.tomyen.client.casino;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;
import com.jheinz.tomyen.casino.RouletteTableBlockEntity;
import com.jheinz.tomyen.casino.TableCoords;

/** 3D Diegetic Renderer for the 3x2 European Roulette Table (spinning 37-pocket wheel, ball, felt grid & 3D chip stacks). */
public class RouletteTableRenderer implements BlockEntityRenderer<RouletteTableBlockEntity, RouletteTableRenderer.State> {
	public static class State extends BlockEntityRenderState {
		BlockPos masterPos = BlockPos.ZERO;
		Direction facing = Direction.SOUTH;
		int tableLight = LightCoordsUtil.FULL_BRIGHT;
		int railChips;
		final int[] railCounts = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		final int[] bets = new int[RouletteTableBlockEntity.SPOT_COUNT];
		boolean spinning;
		int spinTicks;
		int targetNumber = -1;
		int lastNumber = -1;
		boolean highlightWinner;
		String banner = "";
		int bannerColor = 0xFFD84D;
		DiegeticTableBlockEntity.@Nullable HoverZone hover;
	}

	private final Font font;

	public RouletteTableRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.font();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RouletteTableBlockEntity be, State s, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, breakProgress);
		s.masterPos = be.getBlockPos();
		s.facing = be.facing();
		s.tableLight = CasinoRenderUtil.sampleTableLight(be.getLevel(), be.getBlockPos());
		s.railChips = be.railChips();
		System.arraycopy(be.railCountsCopy(), 0, s.railCounts, 0, DiegeticTableBlockEntity.DENOM_COUNT);
		for (int i = 0; i < RouletteTableBlockEntity.SPOT_COUNT; i++) {
			s.bets[i] = be.betAt(i);
		}
		s.spinning = be.isSpinning();
		s.spinTicks = be.spinTicks();
		s.targetNumber = be.targetNumber();
		s.lastNumber = be.lastNumber();
		s.highlightWinner = be.highlightWinner();
		s.banner = be.lastBanner();
		s.bannerColor = be.lastBannerColor();

		CasinoLookHelper.LookTarget look = CasinoLookHelper.currentLookTarget();
		s.hover = (look != null && look.masterPos().equals(s.masterPos)) ? look.zone() : null;
	}

	@Override
	public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		long now = Util.getMillis();
		int light = s.tableLight;
		poseStack.pushPose();
		CasinoRenderUtil.applyTableTransform(poseStack, s.facing);

		// 1. Textured 16x16 mahogany cabinet, brass trim, and tiled emerald baize felt
		CasinoRenderUtil.drawTableCabinet(poseStack, collector, 0.94f, light);

		// 2. Solid 3D roulette wheel, felt bet cells, and 3D multi-denomination chip stacks
		collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
			// Player rail tray recess
			CasinoRenderUtil.feltRect(pose, buf, RouletteTableBlockEntity.RAIL_U0, RouletteTableBlockEntity.RAIL_V0,
					RouletteTableBlockEntity.RAIL_U1, RouletteTableBlockEntity.RAIL_V1, TableCoords.SURFACE_Y + 0.004f,
					CasinoRenderUtil.FELT_DARK, light);
			CasinoRenderUtil.feltBorder(pose, buf, RouletteTableBlockEntity.RAIL_U0, RouletteTableBlockEntity.RAIL_V0,
					RouletteTableBlockEntity.RAIL_U1, RouletteTableBlockEntity.RAIL_V1, TableCoords.SURFACE_Y + 0.006f,
					0.012f, CasinoRenderUtil.GOLD_LINE, light);

			// 3D sculpted 37-pocket European Roulette Wheel
			drawWheel(pose, buf, s, now, light);

			// Draw all 46 Roulette bet cells
			for (int spot = 0; spot < RouletteTableBlockEntity.SPOT_COUNT; spot++) {
				float[] b = RouletteTableBlockEntity.spotBounds(spot);
				int fill;
				if (spot == 0) {
					fill = 0xFF158A3E;
				} else if (spot <= 36) {
					fill = RouletteTableBlockEntity.isRed(spot) ? CasinoRenderUtil.FELT_RED : CasinoRenderUtil.FELT_BLACK;
				} else if (spot == RouletteTableBlockEntity.SPOT_RED) {
					fill = CasinoRenderUtil.FELT_RED;
				} else if (spot == RouletteTableBlockEntity.SPOT_BLACK) {
					fill = CasinoRenderUtil.FELT_BLACK;
				} else {
					fill = CasinoRenderUtil.FELT_DARK;
				}
				if (s.highlightWinner && spot == s.lastNumber && (now / 180) % 2 == 0) {
					fill = 0xFFE8B830;
				}
				CasinoRenderUtil.feltRect(pose, buf, b[0] + 0.006f, b[1] + 0.006f, b[2] - 0.006f, b[3] - 0.006f,
						TableCoords.SURFACE_Y + 0.0045f, fill, light);
				CasinoRenderUtil.feltBorder(pose, buf, b[0], b[1], b[2], b[3],
						TableCoords.SURFACE_Y + 0.0065f, 0.008f, CasinoRenderUtil.GOLD_LINE, light);

				// 3D chips stacked right on each active bet spot!
				if (s.bets[spot] > 0) {
					float cx = (b[0] + b[2]) * 0.5f;
					float cz = (b[1] + b[3]) * 0.5f;
					CasinoRenderUtil.drawChipStack(pose, buf, cx, cz, s.bets[spot], TableCoords.SURFACE_Y + 0.008f, false, light);
				}
			}

			// Player's physical rail chip stacks (exact stored denominations!)
			if (s.railChips > 0) {
				CasinoRenderUtil.drawRailChipStacks(pose, buf, s.railCounts,
						RouletteTableBlockEntity.RAIL_U0, RouletteTableBlockEntity.RAIL_V0,
						RouletteTableBlockEntity.RAIL_U1, RouletteTableBlockEntity.RAIL_V1, light);
			}
		});

		// 3. Translucent pulsing hover highlight right under player's crosshair!
		if (s.hover != null) {
			collector.submitCustomGeometry(poseStack, CasinoRenderUtil.OVERLAY,
					(pose, buf) -> CasinoRenderUtil.drawHoverHighlight(pose, buf, s.hover, now));
		}

		// 4. Crisp full-bright felt labels & numbers
		for (int spot = 0; spot <= 36; spot++) {
			float[] b = RouletteTableBlockEntity.spotBounds(spot);
			String txt = Integer.toString(spot);
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, txt,
					(b[0] + b[2]) * 0.5f, (b[1] + b[3]) * 0.5f, 0.0072f, 0xFFFFFFFF);
		}
		String[] outside = {"1st 12", "2nd 12", "3rd 12", "1-18", "EVEN", "RED", "BLK", "ODD", "19-36"};
		for (int i = 0; i < outside.length; i++) {
			float[] b = RouletteTableBlockEntity.spotBounds(RouletteTableBlockEntity.SPOT_DOZEN_1 + i);
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, outside[i],
					(b[0] + b[2]) * 0.5f, (b[1] + b[3]) * 0.5f, 0.0078f, 0xFFFFF0C0);
		}
		CasinoRenderUtil.drawFeltText(poseStack, collector, font,
				s.railChips > 0 ? "CHIPS: $" + s.railChips : "CHIP TRAY",
				0.54f, 0.14f, 0.0068f, 0xFFFFD84D);

		if (!s.banner.isEmpty()) {
			CasinoRenderUtil.drawFloatingBanner(poseStack, collector, font, s.banner,
					1.5f, TableCoords.SURFACE_Y + 0.42f, 1.0f, 0.013f, 0xFF000000 | (s.bannerColor & 0xFFFFFF), s.facing, camera);
		}

		poseStack.popPose();
	}

	private static void drawWheel(PoseStack.Pose pose, VertexConsumer buf, State s, long now, int light) {
		float cx = RouletteTableBlockEntity.WHEEL_CX;
		float cz = RouletteTableBlockEntity.WHEEL_CZ;
		float rOuter = RouletteTableBlockEntity.WHEEL_R;
		float baseY = TableCoords.SURFACE_Y;

		int segs = 37;
		float wheelAngle;
		float ballAngle;
		float ballRadius;
		float ballY;

		if (s.spinning) {
			float t = Mth.clamp(s.spinTicks / (float) RouletteTableBlockEntity.SPIN_DURATION, 0.0f, 1.0f);
			float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
			int winIdx = RouletteTableBlockEntity.wheelIndexOf(Math.max(0, s.targetNumber));
			float pocketAngle = (winIdx / 37.0f) * Mth.TWO_PI;
			wheelAngle = ease * Mth.TWO_PI * 3.0f;
			float finalBallAngle = wheelAngle + pocketAngle;
			ballAngle = finalBallAngle - (1.0f - ease) * Mth.TWO_PI * 6.0f;
			float dropT = Mth.clamp((t - 0.65f) / 0.35f, 0.0f, 1.0f);
			ballRadius = Mth.lerp(dropT, rOuter * 0.86f, rOuter * 0.60f);
			ballY = baseY + 0.056f + (dropT > 0.0f && dropT < 1.0f ? Math.abs(Mth.sin(dropT * Mth.PI * 3.0f)) * 0.025f : 0.0f);
		} else {
			wheelAngle = (now % 24000L) / 24000.0f * Mth.TWO_PI * 0.25f;
			int settledIdx = RouletteTableBlockEntity.wheelIndexOf(Math.max(0, s.lastNumber));
			ballAngle = wheelAngle + (settledIdx / 37.0f) * Mth.TWO_PI;
			ballRadius = rOuter * 0.60f;
			ballY = baseY + 0.052f;
		}

		// 3D cylindrical mahogany bowl exterior wall + top lip + sloped inner rim + brass trim ring
		for (int i = 0; i < 24; i++) {
			float a0 = (i / 24.0f) * Mth.TWO_PI;
			float a1 = ((i + 1) / 24.0f) * Mth.TWO_PI;
			// Outer vertical mahogany cylinder wall
			ringWall(pose, buf, cx, cz, rOuter, baseY, baseY + 0.088f, a0, a1, CasinoRenderUtil.WOOD_MID, true, light);
			// Top flat mahogany bowl lip
			ringSeg(pose, buf, cx, cz, rOuter * 0.84f, rOuter, baseY + 0.088f, a0, a1, CasinoRenderUtil.WOOD_RAIL, light);
			// Inner bowl step down to brass ring
			ringWall(pose, buf, cx, cz, rOuter * 0.84f, baseY + 0.064f, baseY + 0.088f, a0, a1, CasinoRenderUtil.WOOD_DARK, false, light);
			// Brushed brass ball-track ring
			ringSeg(pose, buf, cx, cz, rOuter * 0.78f, rOuter * 0.84f, baseY + 0.064f, a0, a1, CasinoRenderUtil.BRASS, light);
			ringWall(pose, buf, cx, cz, rOuter * 0.78f, baseY + 0.045f, baseY + 0.064f, a0, a1, CasinoRenderUtil.BRASS, false, light);
		}

		// 37 rotating European red/black/green pockets!
		for (int i = 0; i < segs; i++) {
			int num = RouletteTableBlockEntity.WHEEL_ORDER[i];
			int col = num == 0 ? 0xFF15A045 : RouletteTableBlockEntity.isRed(num) ? 0xFFC82424 : 0xFF171A20;
			float a0 = wheelAngle + (i / 37.0f) * Mth.TWO_PI;
			float a1 = wheelAngle + ((i + 1) / 37.0f) * Mth.TWO_PI;
			ringSeg(pose, buf, cx, cz, rOuter * 0.42f, rOuter * 0.78f, baseY + 0.045f, a0, a1, col, light);
		}

		// Inner mahogany center cone + spinning 4-spoke brass turret spindle!
		for (int i = 0; i < 16; i++) {
			float a0 = (i / 16.0f) * Mth.TWO_PI;
			float a1 = ((i + 1) / 16.0f) * Mth.TWO_PI;
			ringWall(pose, buf, cx, cz, rOuter * 0.42f, baseY + 0.045f, baseY + 0.062f, a0, a1, CasinoRenderUtil.WOOD_DARK, true, light);
			ringSeg(pose, buf, cx, cz, 0.0f, rOuter * 0.42f, baseY + 0.062f, a0, a1, CasinoRenderUtil.WOOD_MID, light);
		}
		CasinoRenderUtil.box(pose, buf, cx - 0.045f, baseY + 0.055f, cz - 0.045f,
				cx + 0.045f, baseY + 0.145f, cz + 0.045f, CasinoRenderUtil.BRASS, light);
		CasinoRenderUtil.box(pose, buf, cx - 0.028f, baseY + 0.145f, cz - 0.028f,
				cx + 0.028f, baseY + 0.175f, cz + 0.028f, 0xFFFFE078, light);
		// 4 rotating brass turret cross-arms with rounded knobs
		for (int k = 0; k < 4; k++) {
			float a = wheelAngle + k * Mth.HALF_PI;
			float hx = Mth.cos(a) * 0.11f;
			float hz = Mth.sin(a) * 0.11f;
			CasinoRenderUtil.box(pose, buf, cx + hx * 0.45f - 0.012f, baseY + 0.115f, cz + hz * 0.45f - 0.012f,
					cx + hx * 0.45f + 0.012f, baseY + 0.132f, cz + hz * 0.45f + 0.012f, CasinoRenderUtil.BRASS, light);
			CasinoRenderUtil.box(pose, buf, cx + hx - 0.018f, baseY + 0.110f, cz + hz - 0.018f,
					cx + hx + 0.018f, baseY + 0.138f, cz + hz + 0.018f, 0xFFFFE078, light);
		}

		// Ivory roulette ball!
		float bx = cx + Mth.cos(ballAngle) * ballRadius;
		float bz = cz + Mth.sin(ballAngle) * ballRadius;
		float br = 0.022f;
		CasinoRenderUtil.box(pose, buf, bx - br, ballY, bz - br, bx + br, ballY + br * 2.0f, bz + br, 0xFFFFFDF0, light);
	}

	private static void ringSeg(PoseStack.Pose pose, VertexConsumer buf, float cx, float cz,
			float r0, float r1, float y, float a0, float a1, int argb, int light) {
		float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
		float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
		CasinoRenderUtil.quad(pose, buf, argb, light, 0, 1, 0,
				cx + c0 * r0, y, -(cz + s0 * r0), 0.5f, 0.5f,
				cx + c0 * r1, y, -(cz + s0 * r1), 0.5f, 0.5f,
				cx + c1 * r1, y, -(cz + s1 * r1), 0.5f, 0.5f,
				cx + c1 * r0, y, -(cz + s1 * r0), 0.5f, 0.5f);
	}

	private static void ringWall(PoseStack.Pose pose, VertexConsumer buf, float cx, float cz,
			float r, float y0, float y1, float a0, float a1, int argb, boolean outward, int light) {
		float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
		float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
		float am = (a0 + a1) * 0.5f;
		float nx = Mth.cos(am) * (outward ? 1.0f : -1.0f);
		float nz = -Mth.sin(am) * (outward ? 1.0f : -1.0f);
		float x0 = cx + c0 * r, z0 = -(cz + s0 * r);
		float x1 = cx + c1 * r, z1 = -(cz + s1 * r);
		if (outward) {
			CasinoRenderUtil.quad(pose, buf, argb, light, nx, 0, nz,
					x0, y0, z0, 0.5f, 0.5f,
					x1, y0, z1, 0.5f, 0.5f,
					x1, y1, z1, 0.5f, 0.5f,
					x0, y1, z0, 0.5f, 0.5f);
		} else {
			CasinoRenderUtil.quad(pose, buf, argb, light, nx, 0, nz,
					x1, y0, z1, 0.5f, 0.5f,
					x0, y0, z0, 0.5f, 0.5f,
					x0, y1, z0, 0.5f, 0.5f,
					x1, y1, z1, 0.5f, 0.5f);
		}
	}
}
