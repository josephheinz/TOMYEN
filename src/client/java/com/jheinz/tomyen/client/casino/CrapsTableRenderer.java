package com.jheinz.tomyen.client.casino;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Quaternionf;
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
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.casino.CrapsDicePhysics;
import com.jheinz.tomyen.casino.CrapsTableBlockEntity;
import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;
import com.jheinz.tomyen.casino.TableCoords;

/**
 * 3D Diegetic Renderer for the Full Vegas 3x2 Craps Tub:
 * 24 authentic bet zones (Pass, Don't Pass, Field, Buy/Place 4-10, Lay/Lose 4-10, Small/All/Tall with glowing hit dots,
 * Any 7, Hard 4/10/6/8, The Horn), moving ON/OFF Point Puck, exact-denomination rail chip stacks, billboard banners,
 * and real 3D rigid-body physics dice rolling & bouncing across the entire table!
 */
public class CrapsTableRenderer implements BlockEntityRenderer<CrapsTableBlockEntity, CrapsTableRenderer.State> {
	public static class State extends BlockEntityRenderState {
		BlockPos masterPos = BlockPos.ZERO;
		Direction facing = Direction.SOUTH;
		int tableLight = LightCoordsUtil.FULL_BRIGHT;
		int railChips;
		final int[] railCounts = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		final int[] bets = new int[CrapsTableBlockEntity.BET_COUNT];
		int point;
		int atsHitMask;
		boolean rolling;
		int rollTicks;
		float partialTick;
		long rollSeed;
		float rollStartU1, rollStartV1, rollStartU2, rollStartV2;
		float die1U, die1V, die2U, die2V;
		int die1 = 6;
		int die2 = 5;
		String banner = "";
		int bannerColor = 0xFFD84D;
		DiegeticTableBlockEntity.@Nullable HoverZone hover;
	}

	private final Font font;

	public CrapsTableRenderer(BlockEntityRendererProvider.Context context) {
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
	public void extractRenderState(CrapsTableBlockEntity be, State s, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, breakProgress);
		s.masterPos = be.getBlockPos();
		s.facing = be.facing();
		s.tableLight = CasinoRenderUtil.sampleTableLight(be.getLevel(), be.getBlockPos());
		s.railChips = be.railChips();
		System.arraycopy(be.railCountsCopy(), 0, s.railCounts, 0, DiegeticTableBlockEntity.DENOM_COUNT);
		for (int i = 0; i < CrapsTableBlockEntity.BET_COUNT; i++) {
			s.bets[i] = be.betAt(i);
		}
		s.point = be.point();
		s.atsHitMask = be.atsHitMask();
		s.rolling = be.isRolling();
		s.rollTicks = be.rollTicks();
		s.partialTick = partialTick;
		s.rollSeed = be.rollSeed();
		s.rollStartU1 = be.rollStartU1();
		s.rollStartV1 = be.rollStartV1();
		s.rollStartU2 = be.rollStartU2();
		s.rollStartV2 = be.rollStartV2();
		s.die1U = be.die1U();
		s.die1V = be.die1V();
		s.die2U = be.die2U();
		s.die2V = be.die2V();
		s.die1 = be.die1();
		s.die2 = be.die2();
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

		// 1. Textured 16x16 high-walled Craps mahogany tub (1.04m walls), brass trim, and emerald felt
		CasinoRenderUtil.drawTableCabinet(poseStack, collector, 1.04f, light);

		// Compute ON/OFF Point Puck position
		float puckU = 1.56f;
		float puckV = 0.21f;
		boolean isOn = s.point > 0;
		if (isOn) {
			int[] pts = CrapsTableBlockEntity.POINT_NUMS;
			for (int i = 0; i < pts.length; i++) {
				if (pts[i] == s.point) {
					float[] b = CrapsTableBlockEntity.betBounds(CrapsTableBlockEntity.BET_PLACE_4 + i);
					puckU = (b[0] + b[2]) * 0.5f;
					puckV = b[3] - 0.08f;
					break;
				}
			}
		}
		final float finalPuckU = puckU;
		final float finalPuckV = puckV;

		// 2. Solid 24 felt bet zones, ATS lammer dots, ON/OFF puck, and chip stacks
		collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
			// Player rail chip tray
			CasinoRenderUtil.feltRect(pose, buf, CrapsTableBlockEntity.RAIL_U0, CrapsTableBlockEntity.RAIL_V0,
					CrapsTableBlockEntity.RAIL_U1, CrapsTableBlockEntity.RAIL_V1, TableCoords.SURFACE_Y + 0.0045f,
					CasinoRenderUtil.FELT_DARK, light);
			CasinoRenderUtil.feltBorder(pose, buf, CrapsTableBlockEntity.RAIL_U0, CrapsTableBlockEntity.RAIL_V0,
					CrapsTableBlockEntity.RAIL_U1, CrapsTableBlockEntity.RAIL_V1, TableCoords.SURFACE_Y + 0.0065f,
					0.012f, CasinoRenderUtil.GOLD_LINE, light);

			// All 24 Craps betting zones + active chip stacks
			for (int i = 0; i < CrapsTableBlockEntity.BET_COUNT; i++) {
				float[] b = CrapsTableBlockEntity.betBounds(i);
				int fill;
				int border = CasinoRenderUtil.GOLD_LINE;
				if (i == CrapsTableBlockEntity.BET_PASS) {
					fill = 0xFF136038;
				} else if (i == CrapsTableBlockEntity.BET_FIELD) {
					fill = 0xFF1E5245;
				} else if (i >= CrapsTableBlockEntity.BET_LAY_4 && i <= CrapsTableBlockEntity.BET_LAY_10) {
					fill = 0xFF4A1D24; // Crimson-tinted Lay/Lose strip
					border = 0xFFE07878;
				} else if (i == CrapsTableBlockEntity.BET_SMALL || i == CrapsTableBlockEntity.BET_ALL || i == CrapsTableBlockEntity.BET_TALL) {
					fill = 0xFF1C3854; // Deep Vegas navy for Small/All/Tall bonus strip
					border = 0xFFFFD84D;
				} else if (i == CrapsTableBlockEntity.BET_ANY_7) {
					fill = 0xFF6B1E1E;
				} else if (i >= CrapsTableBlockEntity.BET_HARD_4 && i <= CrapsTableBlockEntity.BET_HARD_8) {
					fill = 0xFF422254;
				} else if (i == CrapsTableBlockEntity.BET_HORN) {
					fill = 0xFF5A3214; // Warm amber/bronze for The Horn
					border = 0xFFFFB84D;
				} else {
					fill = CasinoRenderUtil.FELT_DARK;
				}

				CasinoRenderUtil.feltRect(pose, buf, b[0], b[1], b[2], b[3], TableCoords.SURFACE_Y + 0.0045f, fill, light);
				CasinoRenderUtil.feltBorder(pose, buf, b[0], b[1], b[2], b[3], TableCoords.SURFACE_Y + 0.0065f,
						0.009f, border, light);

				if (s.bets[i] > 0) {
					float cx = (b[0] + b[2]) * 0.5f;
					float cz = (b[1] + b[3]) * 0.5f;
					CasinoRenderUtil.drawChipStack(pose, buf, cx, cz, s.bets[i], TableCoords.SURFACE_Y + 0.008f, false, light);
				}
			}

			// Glowing ATS progress pips along Small (2,3,4,5,6) and Tall (8,9,10,11,12)
			drawAtsPips(pose, buf, 0.16f, 0.99f, new int[] {2, 3, 4, 5, 6}, s.atsHitMask);
			drawAtsPips(pose, buf, 1.42f, 0.99f, new int[] {8, 9, 10, 11, 12}, s.atsHitMask);

			// 3D ON/OFF Point Puck!
			CasinoRenderUtil.box(pose, buf, finalPuckU - 0.065f, TableCoords.SURFACE_Y + 0.006f, finalPuckV - 0.065f,
					finalPuckU + 0.065f, TableCoords.SURFACE_Y + 0.038f, finalPuckV + 0.065f,
					isOn ? 0xFFF8F8F8 : 0xFF181A20, light);
			CasinoRenderUtil.feltBorder(pose, buf, finalPuckU - 0.056f, finalPuckV - 0.056f, finalPuckU + 0.056f, finalPuckV + 0.056f,
					TableCoords.SURFACE_Y + 0.040f, 0.011f, isOn ? 0xFF202020 : 0xFFE8C864, light);

			// Player's exact-denomination rail chip stacks!
			if (s.railChips > 0) {
				CasinoRenderUtil.drawRailChipStacks(pose, buf, s.railCounts,
						CrapsTableBlockEntity.RAIL_U0, CrapsTableBlockEntity.RAIL_V0,
						CrapsTableBlockEntity.RAIL_U1, CrapsTableBlockEntity.RAIL_V1, light);
			}
		});

		// 3. Real 3D rigid-body physics dice (smoothly tumbling & bouncing across the entire table!)
		renderPhysicsDice(poseStack, collector, s, light);

		// 4. Pulsing hover highlight (tracks directly over the physical dice or hovered bet box!)
		if (s.hover != null) {
			collector.submitCustomGeometry(poseStack, CasinoRenderUtil.OVERLAY,
					(pose, buf) -> CasinoRenderUtil.drawHoverHighlight(pose, buf, s.hover, now));
		}

		// 5. Crisp full-bright felt labels
		CasinoRenderUtil.drawFeltTextAtY(poseStack, collector, font, isOn ? "ON" : "OFF",
				finalPuckU, TableCoords.SURFACE_Y + 0.044f, finalPuckV, 0.0066f, isOn ? 0xFF141820 : 0xFFFFE066);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "PASS LINE", 1.03f, 0.50f, 0.0092f, 0xFFFFF4C0);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "DON'T PASS", 0.54f, 0.78f, 0.0072f, 0xFFE0E0E0);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "FIELD 2x(2,12)", 1.49f, 0.78f, 0.0068f, 0xFF88FFAA);

		// Small / All / Tall labels
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "SMALL 30:1", 0.40f, 1.09f, 0.0062f, 0xFFFFE888);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "ALL 150:1", 1.03f, 1.05f, 0.0066f, 0xFFFFD84D);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "TALL 30:1", 1.66f, 1.09f, 0.0062f, 0xFFFFE888);

		// Buy/Place 4..10 + Lay/Lose 4..10
		String[] buyLabels = {"BUY 4", "5", "6", "8", "9", "BUY 10"};
		String[] layLabels = {"LAY 4", "LAY 5", "LAY 6", "LAY 8", "LAY 9", "LAY 10"};
		for (int i = 0; i < buyLabels.length; i++) {
			float[] pb = CrapsTableBlockEntity.betBounds(CrapsTableBlockEntity.BET_PLACE_4 + i);
			float cx = (pb[0] + pb[2]) * 0.5f;
			float sc = (i == 0 || i == 5) ? 0.0068f : 0.0115f;
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, buyLabels[i], cx, pb[1] + 0.17f, sc, 0xFFFFE878);

			float[] lb = CrapsTableBlockEntity.betBounds(CrapsTableBlockEntity.BET_LAY_4 + i);
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, layLabels[i], cx, (lb[1] + lb[3]) * 0.5f, 0.0056f, 0xFFFFB8B8);
		}

		// Right Prop Center labels
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "ANY 7 (4:1)", 2.47f, 1.75f, 0.0072f, 0xFFFF9999);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HARD 4", 2.245f, 1.48f, 0.0062f, 0xFFE5AAFF);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "7:1", 2.245f, 1.39f, 0.0052f, 0xFFD0A0E8);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HARD 10", 2.695f, 1.48f, 0.0060f, 0xFFE5AAFF);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "7:1", 2.695f, 1.39f, 0.0052f, 0xFFD0A0E8);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HARD 6", 2.245f, 1.18f, 0.0062f, 0xFFE5AAFF);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "9:1", 2.245f, 1.09f, 0.0052f, 0xFFD0A0E8);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HARD 8", 2.695f, 1.18f, 0.0062f, 0xFFE5AAFF);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "9:1", 2.695f, 1.09f, 0.0052f, 0xFFD0A0E8);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HORN 2-3-11-12", 2.47f, 0.855f, 0.0062f, 0xFFFFD088);

		CasinoRenderUtil.drawFeltText(poseStack, collector, font, s.railChips > 0 ? "CHIPS: $" + s.railChips : "CHIP RAIL",
				0.61f, 0.13f, 0.0066f, 0xFFFFD84D);

		// Camera-facing billboard status / payout banner!
		if (!s.banner.isEmpty()) {
			CasinoRenderUtil.drawFloatingBanner(poseStack, collector, font, s.banner,
					1.5f, TableCoords.SURFACE_Y + 0.44f, 1.0f, 0.013f, 0xFF000000 | (s.bannerColor & 0xFFFFFF), s.facing, camera);
		}

		poseStack.popPose();
	}

	private static void drawAtsPips(PoseStack.Pose pose, VertexConsumer buf, float startU, float v, int[] nums, int mask) {
		float step = 0.118f;
		for (int i = 0; i < nums.length; i++) {
			boolean hit = (mask & (1 << nums[i])) != 0;
			float cx = startU + i * step;
			int col = hit ? 0xFF4CFF88 : 0xFF283C4E;
			CasinoRenderUtil.feltRect(pose, buf, cx - 0.025f, v - 0.020f, cx + 0.025f, v + 0.020f,
					TableCoords.SURFACE_Y + 0.008f, col, LightCoordsUtil.FULL_BRIGHT);
		}
	}

	private static void renderPhysicsDice(PoseStack poseStack, SubmitNodeCollector collector, State s, int light) {
		CrapsDicePhysics.DiePose p1;
		CrapsDicePhysics.DiePose p2;
		if (s.rollSeed != 0L) {
			float t = s.rolling ? (s.rollTicks + s.partialTick) : CrapsDicePhysics.SIM_TICKS;
			CrapsDicePhysics.Frame frame = CrapsDicePhysics.sampleAtTime(
					s.rollSeed, s.rollStartU1, s.rollStartV1, s.rollStartU2, s.rollStartV2, t);
			p1 = frame.d1();
			p2 = frame.d2();
		} else {
			p1 = new CrapsDicePhysics.DiePose(s.die1U, CrapsDicePhysics.FLOOR_Y, s.die1V,
					CrapsDicePhysics.flatOrientation(s.die1, 14.0f));
			p2 = new CrapsDicePhysics.DiePose(s.die2U, CrapsDicePhysics.FLOOR_Y, s.die2V,
					CrapsDicePhysics.flatOrientation(s.die2, -19.0f));
		}
		drawPhysicsDie(poseStack, collector, p1, light);
		drawPhysicsDie(poseStack, collector, p2, light);
	}

	private static void drawPhysicsDie(PoseStack poseStack, SubmitNodeCollector collector,
			CrapsDicePhysics.DiePose dp, int light) {
		poseStack.pushPose();
		poseStack.translate(dp.u(), dp.y(), -dp.v());
		poseStack.rotate(dp.rot());

		collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
			float r = CrapsDicePhysics.DIE_HALF;
			// Glossy crimson casino die cube centered at origin
			CasinoRenderUtil.box(pose, buf, -r, -r, -r, r, r, r, 0xFFD81E28, light);
			// All 6 canonical faces matching CrapsDicePhysics: +Y=1, -Y=6, +Z=2, -Z=5, +X=3, -X=4!
			drawFaceY(pose, buf, 1, r, true, light);
			drawFaceY(pose, buf, 6, r, false, light);
			drawFaceZ(pose, buf, 2, r, true, light);
			drawFaceZ(pose, buf, 5, r, false, light);
			drawFaceX(pose, buf, 3, r, true, light);
			drawFaceX(pose, buf, 4, r, false, light);
		});
		poseStack.popPose();
	}

	private static void drawFaceY(PoseStack.Pose pose, VertexConsumer buf, int value, float r, boolean top, int light) {
		float y = top ? (r + 0.002f) : -(r + 0.002f);
		float ny = top ? 1.0f : -1.0f;
		float p = r * 0.17f;
		float o = r * 0.52f;
		for (float[] pt : pipOffsets(value, o)) {
			if (top) {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, 0, ny, 0,
						pt[0] - p, y, pt[1] - p, 0.5f, 0.5f,
						pt[0] - p, y, pt[1] + p, 0.5f, 0.5f,
						pt[0] + p, y, pt[1] + p, 0.5f, 0.5f,
						pt[0] + p, y, pt[1] - p, 0.5f, 0.5f);
			} else {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, 0, ny, 0,
						pt[0] - p, y, pt[1] + p, 0.5f, 0.5f,
						pt[0] - p, y, pt[1] - p, 0.5f, 0.5f,
						pt[0] + p, y, pt[1] - p, 0.5f, 0.5f,
						pt[0] + p, y, pt[1] + p, 0.5f, 0.5f);
			}
		}
	}

	private static void drawFaceZ(PoseStack.Pose pose, VertexConsumer buf, int value, float r, boolean front, int light) {
		float z = front ? (r + 0.002f) : -(r + 0.002f);
		float nz = front ? 1.0f : -1.0f;
		float p = r * 0.17f;
		float o = r * 0.52f;
		for (float[] pt : pipOffsets(value, o)) {
			if (front) {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, 0, 0, nz,
						pt[0] - p, pt[1] - p, z, 0.5f, 0.5f,
						pt[0] + p, pt[1] - p, z, 0.5f, 0.5f,
						pt[0] + p, pt[1] + p, z, 0.5f, 0.5f,
						pt[0] - p, pt[1] + p, z, 0.5f, 0.5f);
			} else {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, 0, 0, nz,
						pt[0] + p, pt[1] - p, z, 0.5f, 0.5f,
						pt[0] - p, pt[1] - p, z, 0.5f, 0.5f,
						pt[0] - p, pt[1] + p, z, 0.5f, 0.5f,
						pt[0] + p, pt[1] + p, z, 0.5f, 0.5f);
			}
		}
	}

	private static void drawFaceX(PoseStack.Pose pose, VertexConsumer buf, int value, float r, boolean right, int light) {
		float x = right ? (r + 0.002f) : -(r + 0.002f);
		float nx = right ? 1.0f : -1.0f;
		float p = r * 0.17f;
		float o = r * 0.52f;
		for (float[] pt : pipOffsets(value, o)) {
			if (right) {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, nx, 0, 0,
						x, pt[1] - p, pt[0] + p, 0.5f, 0.5f,
						x, pt[1] - p, pt[0] - p, 0.5f, 0.5f,
						x, pt[1] + p, pt[0] - p, 0.5f, 0.5f,
						x, pt[1] + p, pt[0] + p, 0.5f, 0.5f);
			} else {
				CasinoRenderUtil.quad(pose, buf, 0xFFFFFFFF, light, nx, 0, 0,
						x, pt[1] - p, pt[0] - p, 0.5f, 0.5f,
						x, pt[1] - p, pt[0] + p, 0.5f, 0.5f,
						x, pt[1] + p, pt[0] + p, 0.5f, 0.5f,
						x, pt[1] + p, pt[0] - p, 0.5f, 0.5f);
			}
		}
	}

	private static float[][] pipOffsets(int value, float o) {
		return switch (value) {
			case 1 -> new float[][] {{0, 0}};
			case 2 -> new float[][] {{-o, -o}, {o, o}};
			case 3 -> new float[][] {{-o, -o}, {0, 0}, {o, o}};
			case 4 -> new float[][] {{-o, -o}, {o, -o}, {-o, o}, {o, o}};
			case 5 -> new float[][] {{-o, -o}, {o, -o}, {0, 0}, {-o, o}, {o, o}};
			default -> new float[][] {{-o, -o}, {o, -o}, {-o, 0}, {o, 0}, {-o, o}, {o, o}};
		};
	}
}
