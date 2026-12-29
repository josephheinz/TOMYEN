package com.jheinz.tomyen.client.casino;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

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
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.casino.BlackjackTableBlockEntity;
import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;
import com.jheinz.tomyen.casino.TableCoords;

/**
 * 3D Diegetic Renderer for the 3x2 Blackjack Table with animated 3D playing cards sliding smoothly
 * out of the dealer shoe, animated 3D hole-card flip, exact-denomination rail chip stacks, and billboard banners!
 */
public class BlackjackTableRenderer implements BlockEntityRenderer<BlackjackTableBlockEntity, BlackjackTableRenderer.State> {
	private static final float SHOE_U = 2.58f;
	private static final float SHOE_V = 1.48f;
	private static final float SHOE_Y = TableCoords.SURFACE_Y + 0.08f;
	private static final float DEAL_MS = 320.0f;
	private static final float FLIP_MS = 300.0f;

	private static final class CardAnim {
		int lastHandSeq = -1;
		final List<Long> playerStartMs = new ArrayList<>();
		final List<Long> dealerStartMs = new ArrayList<>();
		boolean prevHoleHidden;
		long holeFlipStartMs = -10000L;
	}

	private static final Map<BlockPos, CardAnim> ANIMS = new HashMap<>();

	public static class State extends BlockEntityRenderState {
		BlockPos masterPos = BlockPos.ZERO;
		Direction facing = Direction.SOUTH;
		int tableLight = LightCoordsUtil.FULL_BRIGHT;
		int railChips;
		final int[] railCounts = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		int phase;
		int activeBet;
		int handSeq;
		boolean holeHidden;
		final List<Integer> playerHand = new ArrayList<>();
		final List<Integer> dealerHand = new ArrayList<>();
		String banner = "";
		int bannerColor = 0xFFD84D;
		DiegeticTableBlockEntity.@Nullable HoverZone hover;
	}

	private final Font font;

	public BlackjackTableRenderer(BlockEntityRendererProvider.Context context) {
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
	public void extractRenderState(BlackjackTableBlockEntity be, State s, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, breakProgress);
		s.masterPos = be.getBlockPos();
		s.facing = be.facing();
		s.tableLight = CasinoRenderUtil.sampleTableLight(be.getLevel(), be.getBlockPos());
		s.railChips = be.railChips();
		System.arraycopy(be.railCountsCopy(), 0, s.railCounts, 0, DiegeticTableBlockEntity.DENOM_COUNT);
		s.phase = be.phase();
		s.activeBet = be.activeBet();
		s.handSeq = be.handSeq();
		s.holeHidden = be.isHoleCardHidden();
		s.playerHand.clear();
		s.playerHand.addAll(be.playerHand());
		s.dealerHand.clear();
		s.dealerHand.addAll(be.dealerHand());
		s.banner = be.lastBanner();
		s.bannerColor = be.lastBannerColor();

		CasinoLookHelper.LookTarget look = CasinoLookHelper.currentLookTarget();
		s.hover = (look != null && look.masterPos().equals(s.masterPos)) ? look.zone() : null;
	}

	private static CardAnim updateAnim(State s, long now) {
		CardAnim a = ANIMS.computeIfAbsent(s.masterPos.immutable(), k -> new CardAnim());
		if (s.playerHand.isEmpty() && s.dealerHand.isEmpty()) {
			a.playerStartMs.clear();
			a.dealerStartMs.clear();
			a.prevHoleHidden = false;
			a.lastHandSeq = s.handSeq;
			return a;
		}
		if (s.handSeq != a.lastHandSeq) {
			// Fresh deal: stagger real casino deal order P0 -> D0 -> P1 -> D1!
			a.lastHandSeq = s.handSeq;
			a.playerStartMs.clear();
			a.dealerStartMs.clear();
			for (int i = 0; i < s.playerHand.size(); i++) {
				a.playerStartMs.add(now + i * 240L);
			}
			for (int i = 0; i < s.dealerHand.size(); i++) {
				a.dealerStartMs.add(now + 120L + i * 240L);
			}
			a.prevHoleHidden = s.holeHidden;
			a.holeFlipStartMs = -10000L;
			return a;
		}
		while (a.playerStartMs.size() < s.playerHand.size()) {
			a.playerStartMs.add(now);
		}
		while (a.playerStartMs.size() > s.playerHand.size()) {
			a.playerStartMs.removeLast();
		}
		while (a.dealerStartMs.size() < s.dealerHand.size()) {
			a.dealerStartMs.add(now);
		}
		while (a.dealerStartMs.size() > s.dealerHand.size()) {
			a.dealerStartMs.removeLast();
		}
		if (a.prevHoleHidden && !s.holeHidden && s.dealerHand.size() >= 2) {
			a.holeFlipStartMs = now;
		}
		a.prevHoleHidden = s.holeHidden;
		return a;
	}

	@Override
	public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		long now = Util.getMillis();
		int light = s.tableLight;
		CardAnim anim = updateAnim(s, now);

		poseStack.pushPose();
		CasinoRenderUtil.applyTableTransform(poseStack, s.facing);

		// 1. Textured 16x16 mahogany cabinet, brass trim, and tiled emerald baize felt
		CasinoRenderUtil.drawTableCabinet(poseStack, collector, 0.94f, light);

		// 2. Solid card shoe, felt zones, and exact-denomination rail chip stacks
		collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
			// Dealer card shoe (back-right) & decorative house chip rack (back-left)
			CasinoRenderUtil.box(pose, buf, 2.40f, TableCoords.SURFACE_Y, 1.38f,
					2.82f, TableCoords.SURFACE_Y + 0.14f, 1.82f, 0xFF1F1D24, light);
			CasinoRenderUtil.box(pose, buf, 2.44f, TableCoords.SURFACE_Y + 0.02f, 1.35f,
					2.78f, TableCoords.SURFACE_Y + 0.11f, 1.40f, 0xFFBB2626, light);
			CasinoRenderUtil.box(pose, buf, 0.14f, TableCoords.SURFACE_Y, 1.44f,
					0.62f, TableCoords.SURFACE_Y + 0.06f, 1.84f, CasinoRenderUtil.WOOD_DARK, light);
			CasinoRenderUtil.drawChipStack(pose, buf, 0.38f, 1.64f, 525, TableCoords.SURFACE_Y + 0.04f, true, light);

			drawPlaque(pose, buf, BlackjackTableBlockEntity.RAIL_U0, BlackjackTableBlockEntity.RAIL_V0,
					BlackjackTableBlockEntity.RAIL_U1, BlackjackTableBlockEntity.RAIL_V1,
					CasinoRenderUtil.FELT_DARK, CasinoRenderUtil.GOLD_LINE, light);
			drawPlaque(pose, buf, BlackjackTableBlockEntity.BET_U0, BlackjackTableBlockEntity.BET_V0,
					BlackjackTableBlockEntity.BET_U1, BlackjackTableBlockEntity.BET_V1,
					0xFF0E5A32, 0xFFFFD84D, light);

			if (s.phase == BlackjackTableBlockEntity.PHASE_BETTING || s.phase == BlackjackTableBlockEntity.PHASE_SETTLED) {
				drawPlaque(pose, buf, BlackjackTableBlockEntity.DEAL_U0, BlackjackTableBlockEntity.DEAL_V0,
						BlackjackTableBlockEntity.DEAL_U1, BlackjackTableBlockEntity.DEAL_V1,
						0xFF165B7A, 0xFF45E8FF, light);
			} else if (s.phase == BlackjackTableBlockEntity.PHASE_PLAYER) {
				drawPlaque(pose, buf, BlackjackTableBlockEntity.HIT_U0, BlackjackTableBlockEntity.HIT_V0,
						BlackjackTableBlockEntity.HIT_U1, BlackjackTableBlockEntity.HIT_V1,
						0xFF196E3C, 0xFF4CFF88, light);
				drawPlaque(pose, buf, BlackjackTableBlockEntity.STAND_U0, BlackjackTableBlockEntity.STAND_V0,
						BlackjackTableBlockEntity.STAND_U1, BlackjackTableBlockEntity.STAND_V1,
						0xFF7D2222, 0xFFFF6666, light);
				if (s.playerHand.size() == 2) {
					drawPlaque(pose, buf, BlackjackTableBlockEntity.DOUBLE_U0, BlackjackTableBlockEntity.DOUBLE_V0,
							BlackjackTableBlockEntity.DOUBLE_U1, BlackjackTableBlockEntity.DOUBLE_V1,
							0xFF7A5B14, 0xFFFFD84D, light);
				}
			}

			if (s.activeBet > 0) {
				CasinoRenderUtil.drawChipStack(pose, buf, 1.28f, 0.34f, s.activeBet, TableCoords.SURFACE_Y + 0.008f, false, light);
			}
			if (s.railChips > 0) {
				CasinoRenderUtil.drawRailChipStacks(pose, buf, s.railCounts,
						BlackjackTableBlockEntity.RAIL_U0, BlackjackTableBlockEntity.RAIL_V0,
						BlackjackTableBlockEntity.RAIL_U1, BlackjackTableBlockEntity.RAIL_V1, light);
			}
		});

		// 3. Animated 3D playing cards (sliding out of the shoe + 3D flip!)
		renderAnimatedHand(poseStack, collector, s.dealerHand, anim.dealerStartMs, 1.54f, s.holeHidden, anim.holeFlipStartMs, now, light);
		renderAnimatedHand(poseStack, collector, s.playerHand, anim.playerStartMs, 0.96f, false, -10000L, now, light);

		// 4. Pulsing hover highlight under crosshair
		if (s.hover != null) {
			collector.submitCustomGeometry(poseStack, CasinoRenderUtil.OVERLAY,
					(pose, buf) -> CasinoRenderUtil.drawHoverHighlight(pose, buf, s.hover, now));
		}

		// 5. Crisp full-bright felt labels
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, "BLACKJACK PAYS 3 TO 2", 1.50f, 1.26f, 0.0082f, 0xFFE8C864);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, s.activeBet > 0 ? "BET: $" + s.activeBet : "BET HERE",
				1.28f, 0.19f, 0.0072f, 0xFFFFEE99);
		CasinoRenderUtil.drawFeltText(poseStack, collector, font, s.railChips > 0 ? "CHIPS: $" + s.railChips : "CHIP TRAY",
				0.49f, 0.14f, 0.0070f, 0xFFFFD84D);

		if (s.phase == BlackjackTableBlockEntity.PHASE_BETTING || s.phase == BlackjackTableBlockEntity.PHASE_SETTLED) {
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, "DEAL", 2.04f, 0.30f, 0.0115f, 0xFFFFFFFF);
		} else if (s.phase == BlackjackTableBlockEntity.PHASE_PLAYER) {
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, "HIT", 1.84f, 0.30f, 0.0105f, 0xFFFFFFFF);
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, "STAND", 2.28f, 0.30f, 0.0092f, 0xFFFFFFFF);
			if (s.playerHand.size() == 2) {
				CasinoRenderUtil.drawFeltText(poseStack, collector, font, "2X", 2.71f, 0.30f, 0.0105f, 0xFFFFF0AA);
			}
		}

		if (!s.dealerHand.isEmpty()) {
			String dScore = s.holeHidden
					? "DEALER: " + BlackjackTableBlockEntity.cardPoints(s.dealerHand.getFirst()) + " + ?"
					: "DEALER: " + BlackjackTableBlockEntity.handValue(s.dealerHand);
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, dScore, 1.50f, 1.82f, 0.0085f, 0xFFFFD8D8);
		}
		if (!s.playerHand.isEmpty()) {
			int pVal = BlackjackTableBlockEntity.handValue(s.playerHand);
			int col = pVal > 21 ? 0xFFFF5555 : pVal == 21 ? 0xFF4CFF88 : 0xFFE8FFFF;
			CasinoRenderUtil.drawFeltText(poseStack, collector, font, "YOU: " + pVal, 1.50f, 0.72f, 0.0095f, col);
		}

		if (!s.banner.isEmpty()) {
			CasinoRenderUtil.drawFloatingBanner(poseStack, collector, font, s.banner,
					1.5f, TableCoords.SURFACE_Y + 0.42f, 1.0f, 0.013f, 0xFF000000 | (s.bannerColor & 0xFFFFFF), s.facing, camera);
		}

		poseStack.popPose();
	}

	private void renderAnimatedHand(PoseStack poseStack, SubmitNodeCollector collector, List<Integer> hand,
			List<Long> startMsList, float rowV, boolean hideSecond, long holeFlipStartMs, long now, int light) {
		if (hand.isEmpty()) return;
		float step = 0.22f;
		float startU = 1.50f - ((hand.size() - 1) * step) * 0.5f;

		for (int i = 0; i < hand.size(); i++) {
			long startMs = i < startMsList.size() ? startMsList.get(i) : now - 1000L;
			long elapsed = now - startMs;
			if (elapsed < 0L) {
				continue; // Staggered card still waiting inside the dealer shoe!
			}
			float rawT = Mth.clamp(elapsed / DEAL_MS, 0.0f, 1.0f);
			float ease = 1.0f - (1.0f - rawT) * (1.0f - rawT) * (1.0f - rawT);

			float targetU = startU + i * step;
			float targetY = TableCoords.SURFACE_Y + 0.010f + i * 0.0025f;
			float u = Mth.lerp(ease, SHOE_U, targetU);
			float v = Mth.lerp(ease, SHOE_V, rowV);
			float arcY = Mth.sin(rawT * Mth.PI) * 0.11f;
			float y = Mth.lerp(ease, SHOE_Y, targetY) + arcY;
			float dealYaw = (1.0f - ease) * 32.0f;

			// Card flip angle (0 = face-up, 180 = face-down)
			float flipDeg;
			boolean isHole = (i == 1 && holeFlipStartMs > 0L);
			if (hideSecond && i == 1) {
				flipDeg = 180.0f;
			} else if (isHole && now - holeFlipStartMs < FLIP_MS) {
				float ft = Mth.clamp((now - holeFlipStartMs) / FLIP_MS, 0.0f, 1.0f);
				float fEase = ft * ft * (3.0f - 2.0f * ft);
				flipDeg = (1.0f - fEase) * 180.0f;
				y += Mth.sin(ft * Mth.PI) * 0.13f;
			} else {
				// Face-up cards smoothly flip right-side-up during their slide out of the shoe!
				float flipT = Mth.clamp((rawT - 0.15f) / 0.65f, 0.0f, 1.0f);
				flipDeg = (1.0f - flipT) * 180.0f;
			}

			int card = hand.get(i);
			boolean showFace = flipDeg < 90.0f;
			float tiltVisual = showFace ? flipDeg : (180.0f - flipDeg);

			poseStack.pushPose();
			poseStack.translate(u, y, -v);
			poseStack.rotate(Axis.YP.rotationDegrees(dealYaw));
			poseStack.rotate(Axis.ZP.rotationDegrees(showFace ? tiltVisual : -tiltVisual));

			final boolean faceUp = showFace;
			collector.submitCustomGeometry(poseStack, CasinoRenderUtil.SOLID, (pose, buf) -> {
				float hw = 0.09f;
				float hh = 0.0045f;
				float hd = 0.13f;
				CasinoRenderUtil.box(pose, buf, -hw, -hh, -hd, hw, hh, hd, faceUp ? 0xFFFAF7EE : 0xFF9E1F28, light);
				if (faceUp) {
					CasinoRenderUtil.feltBorder(pose, buf, -hw + 0.004f, -hd + 0.004f, hw - 0.004f, hd - 0.004f,
							hh + 0.001f, 0.006f, 0xFFD0C8B8, light);
				} else {
					CasinoRenderUtil.feltBorder(pose, buf, -hw + 0.015f, -hd + 0.015f, hw - 0.015f, hd - 0.015f,
							hh + 0.001f, 0.012f, 0xFFFFD866, light);
				}
			});

			if (showFace) {
				String txt = BlackjackTableBlockEntity.cardRank(card) + BlackjackTableBlockEntity.cardSuit(card);
				int col = BlackjackTableBlockEntity.isRedCard(card) ? 0xFFD41E28 : 0xFF141820;
				poseStack.pushPose();
				poseStack.translate(0.0f, 0.008f, 0.0f);
				poseStack.rotate(Axis.XP.rotationDegrees(-90.0f));
				float sc = 0.011f;
				poseStack.scale(sc, -sc, sc);
				float halfW = font.width(txt) * 0.5f;
				collector.submitText(poseStack, -halfW, -4.0f, Component.literal(txt).getVisualOrderText(),
						false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, col, 0, 0);
				poseStack.popPose();
			}
			poseStack.popPose();
		}
	}

	private static void drawPlaque(PoseStack.Pose pose, VertexConsumer buf, float u0, float v0, float u1, float v1,
			int fill, int border, int light) {
		CasinoRenderUtil.feltRect(pose, buf, u0, v0, u1, v1, TableCoords.SURFACE_Y + 0.0045f, fill, light);
		CasinoRenderUtil.feltBorder(pose, buf, u0, v0, u1, v1, TableCoords.SURFACE_Y + 0.0065f, 0.012f, border, light);
	}
}
