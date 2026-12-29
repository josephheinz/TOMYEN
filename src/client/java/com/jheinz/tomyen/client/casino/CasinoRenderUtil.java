package com.jheinz.tomyen.client.casino;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.casino.CasinoChipLayout;
import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;
import com.jheinz.tomyen.casino.TableCoords;

/**
 * Shared 3D geometry & typography renderer for diegetic 3x2 Casino Tables (16x16 textured mahogany cabinet,
 * emerald baize felt, brushed brass trim, exact-denomination 3D chip stacks, cards, dice, and billboard banners).
 */
public final class CasinoRenderUtil {
	private static final Identifier WHITE_TEX = MyMod.id("textures/entity/ufo/ufo.png");
	private static final Identifier MAHOGANY_TEX = MyMod.id("textures/block/casino_mahogany.png");
	private static final Identifier FELT_TEX = MyMod.id("textures/block/casino_felt.png");
	private static final Identifier BRASS_TEX = MyMod.id("textures/block/casino_brass.png");

	public static final RenderType MAHOGANY = RenderTypes.entityCutout(MAHOGANY_TEX);
	public static final RenderType FELT = RenderTypes.entityCutout(FELT_TEX);
	public static final RenderType BRASS_TYPE = RenderTypes.entityCutout(BRASS_TEX);
	public static final RenderType SOLID = RenderTypes.entityCutout(WHITE_TEX);
	public static final RenderType OVERLAY = RenderTypes.entityTranslucent(WHITE_TEX);

	public static final int WOOD_DARK = 0xFF3E1E12;
	public static final int WOOD_MID = 0xFF5A2C1A;
	public static final int WOOD_RAIL = 0xFF6B341E;
	public static final int BRASS = 0xFFD9AE48;
	public static final int FELT_GREEN = 0xFF13683B;
	public static final int FELT_DARK = 0xFF0C4F2B;
	public static final int FELT_RED = 0xFFB82424;
	public static final int FELT_BLACK = 0xFF1A1E24;
	public static final int GOLD_LINE = 0xFFE8C864;

	// $1 (White/Blue), $5 (Red/White), $25 (Green/White), $100 (Black/Gold), $500 (Purple/Gold), $1K (Gold/Black), $5K (Diamond-Cyan/Gold)
	private static final int[] CHIP_BODY = {0xFFF2F4F8, 0xFFDF3232, 0xFF1EB854, 0xFF222430, 0xFF8C38D8, 0xFFF0B828, 0xFF28D4E6};
	private static final int[] CHIP_RIM = {0xFF3A78E0, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFD24A, 0xFFFFD866, 0xFF1C1E26, 0xFFFFE078};
	private static final int[] CHIP_CENTER = {0xFFE6ECF8, 0xFFFAF6EE, 0xFFF2F4F2, 0xFF323442, 0xFFF2E8FF, 0xFF282A36, 0xFF142434};

	private CasinoRenderUtil() {
	}

	/** Samples world light right above the table surface so it never self-occludes to 0 inside the block. */
	public static int sampleTableLight(Level level, BlockPos masterPos) {
		if (level == null) {
			return LightCoordsUtil.FULL_BRIGHT;
		}
		return LightCoordsUtil.getLightCoords(level, masterPos.above());
	}

	public static float tableYaw(Direction facing) {
		return switch (facing) {
			case SOUTH -> 0.0f;
			case EAST -> 90.0f;
			case NORTH -> 180.0f;
			case WEST -> 270.0f;
			default -> 0.0f;
		};
	}

	/** Transforms PoseStack into table space where {@code (x = u, y = y, z = -v)} matches {@link TableCoords} exactly! */
	public static void applyTableTransform(PoseStack poseStack, Direction facing) {
		float ox;
		float oz;
		switch (facing) {
			case SOUTH -> { ox = 0.0f; oz = 1.0f; }
			case EAST -> { ox = 1.0f; oz = 1.0f; }
			case NORTH -> { ox = 1.0f; oz = 0.0f; }
			case WEST -> { ox = 0.0f; oz = 0.0f; }
			default -> { ox = 0.0f; oz = 1.0f; }
		}
		poseStack.translate(ox, 0.0f, oz);
		poseStack.rotate(Axis.YP.rotationDegrees(tableYaw(facing)));
	}

	/** Draws a shaded, lit 3D box in table coordinates {@code [u0..u1] x [y0..y1] x [v0..v1]} using white texture. */
	public static void box(PoseStack.Pose pose, VertexConsumer buf, float u0, float y0, float v0,
			float u1, float y1, float v1, int argb, int light) {
		float z0 = -v1;
		float z1 = -v0;
		quad(pose, buf, argb, light, 0, 1, 0,
				u0, y1, z0, 0.5f, 0.5f, u0, y1, z1, 0.5f, 0.5f, u1, y1, z1, 0.5f, 0.5f, u1, y1, z0, 0.5f, 0.5f);
		quad(pose, buf, argb, light, 0, -1, 0,
				u0, y0, z1, 0.5f, 0.5f, u0, y0, z0, 0.5f, 0.5f, u1, y0, z0, 0.5f, 0.5f, u1, y0, z1, 0.5f, 0.5f);
		quad(pose, buf, argb, light, 0, 0, 1,
				u0, y0, z1, 0.5f, 0.5f, u1, y0, z1, 0.5f, 0.5f, u1, y1, z1, 0.5f, 0.5f, u0, y1, z1, 0.5f, 0.5f);
		quad(pose, buf, argb, light, 0, 0, -1,
				u1, y0, z0, 0.5f, 0.5f, u0, y0, z0, 0.5f, 0.5f, u0, y1, z0, 0.5f, 0.5f, u1, y1, z0, 0.5f, 0.5f);
		quad(pose, buf, argb, light, -1, 0, 0,
				u0, y0, z0, 0.5f, 0.5f, u0, y0, z1, 0.5f, 0.5f, u0, y1, z1, 0.5f, 0.5f, u0, y1, z0, 0.5f, 0.5f);
		quad(pose, buf, argb, light, 1, 0, 0,
				u1, y0, z1, 0.5f, 0.5f, u1, y0, z0, 0.5f, 0.5f, u1, y1, z0, 0.5f, 0.5f, u1, y1, z1, 0.5f, 0.5f);
	}

	/** Draws a textured 3D box whose face UVs stay cleanly in [0, 1] at native 16px/block scale (segment <= 1m). */
	public static void texBox(PoseStack.Pose pose, VertexConsumer buf, float u0, float y0, float v0,
			float u1, float y1, float v1, int tint, int light) {
		float z0 = -v1;
		float z1 = -v0;
		float du = Math.min(1.0f, Math.max(0.0625f, u1 - u0));
		float dy = Math.min(1.0f, Math.max(0.0625f, y1 - y0));
		float dv = Math.min(1.0f, Math.max(0.0625f, v1 - v0));
		quad(pose, buf, tint, light, 0, 1, 0,
				u0, y1, z0, 0, 0, u0, y1, z1, 0, dv, u1, y1, z1, du, dv, u1, y1, z0, du, 0);
		quad(pose, buf, tint, light, 0, -1, 0,
				u0, y0, z1, 0, 0, u0, y0, z0, 0, dv, u1, y0, z0, du, dv, u1, y0, z1, du, 0);
		quad(pose, buf, tint, light, 0, 0, 1,
				u0, y0, z1, 0, dy, u1, y0, z1, du, dy, u1, y1, z1, du, 0, u0, y1, z1, 0, 0);
		quad(pose, buf, tint, light, 0, 0, -1,
				u1, y0, z0, 0, dy, u0, y0, z0, du, dy, u0, y1, z0, du, 0, u1, y1, z0, 0, 0);
		quad(pose, buf, tint, light, -1, 0, 0,
				u0, y0, z0, 0, dy, u0, y0, z1, dv, dy, u0, y1, z1, dv, 0, u0, y1, z0, 0, 0);
		quad(pose, buf, tint, light, 1, 0, 0,
				u1, y0, z1, 0, dy, u1, y0, z0, dv, dy, u1, y1, z0, dv, 0, u1, y1, z1, 0, 0);
	}

	/** Subdivides any long box into <= 1.0m segments along U and V so 16x16 pixel-art textures never stretch! */
	public static void tiledBox(PoseStack.Pose pose, VertexConsumer buf, float u0, float y0, float v0,
			float u1, float y1, float v1, int tint, int light) {
		float cu = u0;
		while (cu < u1 - 1e-4f) {
			float nu = Math.min(u1, (float) Math.floor(cu + 1.0f + 1e-4f));
			if (nu <= cu + 1e-4f) nu = Math.min(u1, cu + 1.0f);
			float cv = v0;
			while (cv < v1 - 1e-4f) {
				float nv = Math.min(v1, (float) Math.floor(cv + 1.0f + 1e-4f));
				if (nv <= cv + 1e-4f) nv = Math.min(v1, cv + 1.0f);
				texBox(pose, buf, cu, y0, cv, nu, y1, nv, tint, light);
				cv = nv;
			}
			cu = nu;
		}
	}

	/** Flat colored quad lying on the felt at height {@code y}. */
	public static void feltRect(PoseStack.Pose pose, VertexConsumer buf, float u0, float v0, float u1, float v1,
			float y, int argb, int light) {
		quad(pose, buf, argb, light, 0, 1, 0,
				u0, y, -v1, 0.5f, 0.5f, u0, y, -v0, 0.5f, 0.5f, u1, y, -v0, 0.5f, 0.5f, u1, y, -v1, 0.5f, 0.5f);
	}

	/** Crisp thin border rectangle on the felt at height {@code y}. */
	public static void feltBorder(PoseStack.Pose pose, VertexConsumer buf, float u0, float v0, float u1, float v1,
			float y, float thick, int argb, int light) {
		feltRect(pose, buf, u0, v0, u1, v0 + thick, y, argb, light);
		feltRect(pose, buf, u0, v1 - thick, u1, v1, y, argb, light);
		feltRect(pose, buf, u0, v0, u0 + thick, v1, y, argb, light);
		feltRect(pose, buf, u1 - thick, v0, u1, v1, y, argb, light);
	}

	public static void quad(PoseStack.Pose pose, VertexConsumer buf, int argb, int light,
			float nx, float ny, float nz,
			float x0, float y0, float z0, float tu0, float tv0,
			float x1, float y1, float z1, float tu1, float tv1,
			float x2, float y2, float z2, float tu2, float tv2,
			float x3, float y3, float z3, float tu3, float tv3) {
		buf.addVertex(pose, x0, y0, z0).setColor(argb).setUv(tu0, tv0).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x1, y1, z1).setColor(argb).setUv(tu1, tv1).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x2, y2, z2).setColor(argb).setUv(tu2, tv2).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
		buf.addVertex(pose, x3, y3, z3).setColor(argb).setUv(tu3, tv3).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
	}

	/** Draws the shared 3x2 Vegas casino table cabinet using native 16x16 mahogany, brass, and felt textures. */
	public static void drawTableCabinet(PoseStack poseStack, SubmitNodeCollector collector, float railTopY, int light) {
		collector.submitCustomGeometry(poseStack, MAHOGANY, (pose, buf) -> {
			texBox(pose, buf, 0.14f, 0.06f, 0.14f, 0.34f, 0.68f, 0.34f, 0xFFE8D8D0, light);
			texBox(pose, buf, 2.66f, 0.06f, 0.14f, 2.86f, 0.68f, 0.34f, 0xFFE8D8D0, light);
			texBox(pose, buf, 0.14f, 0.06f, 1.66f, 0.34f, 0.68f, 1.86f, 0xFFE8D8D0, light);
			texBox(pose, buf, 2.66f, 0.06f, 1.66f, 2.86f, 0.68f, 1.86f, 0xFFE8D8D0, light);
			tiledBox(pose, buf, 0.34f, 0.18f, 0.94f, 2.66f, 0.28f, 1.06f, 0xFFD8C8C0, light);
			tiledBox(pose, buf, 0.20f, 0.18f, 0.34f, 0.28f, 0.26f, 1.66f, 0xFFD8C8C0, light);
			tiledBox(pose, buf, 2.72f, 0.18f, 0.34f, 2.80f, 0.26f, 1.66f, 0xFFD8C8C0, light);

			tiledBox(pose, buf, 0.02f, 0.66f, 0.02f, 2.98f, TableCoords.SURFACE_Y, 1.98f, 0xFFFFFFFF, light);

			tiledBox(pose, buf, 0.00f, TableCoords.SURFACE_Y - 0.02f, 0.00f, 3.00f, railTopY, 0.08f, 0xFFFFFFFF, light);
			tiledBox(pose, buf, 0.00f, TableCoords.SURFACE_Y - 0.02f, 1.92f, 3.00f, railTopY, 2.00f, 0xFFFFFFFF, light);
			tiledBox(pose, buf, 0.00f, TableCoords.SURFACE_Y - 0.02f, 0.08f, 0.08f, railTopY, 1.92f, 0xFFFFFFFF, light);
			tiledBox(pose, buf, 2.92f, TableCoords.SURFACE_Y - 0.02f, 0.08f, 3.00f, railTopY, 1.92f, 0xFFFFFFFF, light);
		});

		collector.submitCustomGeometry(poseStack, BRASS_TYPE, (pose, buf) -> {
			texBox(pose, buf, 0.13f, 0.00f, 0.13f, 0.35f, 0.07f, 0.35f, 0xFFFFFFFF, light);
			texBox(pose, buf, 2.65f, 0.00f, 0.13f, 2.87f, 0.07f, 0.35f, 0xFFFFFFFF, light);
			texBox(pose, buf, 0.13f, 0.00f, 1.65f, 0.35f, 0.07f, 1.87f, 0xFFFFFFFF, light);
			texBox(pose, buf, 2.65f, 0.00f, 1.65f, 2.87f, 0.07f, 1.87f, 0xFFFFFFFF, light);

			tiledBox(pose, buf, 0.01f, 0.68f, 0.01f, 2.99f, 0.72f, 1.99f, 0xFFFFFFFF, light);

			float capY0 = railTopY - 0.025f;
			float capY1 = railTopY + 0.004f;
			texBox(pose, buf, -0.005f, capY0, -0.005f, 0.11f, capY1, 0.11f, 0xFFFFFFFF, light);
			texBox(pose, buf, 2.89f, capY0, -0.005f, 3.005f, capY1, 0.11f, 0xFFFFFFFF, light);
			texBox(pose, buf, -0.005f, capY0, 1.89f, 0.11f, capY1, 2.005f, 0xFFFFFFFF, light);
			texBox(pose, buf, 2.89f, capY0, 1.89f, 3.005f, capY1, 2.005f, 0xFFFFFFFF, light);
		});

		collector.submitCustomGeometry(poseStack, FELT, (pose, buf) -> {
			float y = TableCoords.SURFACE_Y + 0.002f;
			float[] us = {0.08f, 1.0f, 2.0f, 2.92f};
			float[] vs = {0.08f, 1.0f, 1.92f};
			for (int iu = 0; iu < us.length - 1; iu++) {
				for (int iv = 0; iv < vs.length - 1; iv++) {
					float u0 = us[iu], u1 = us[iu + 1];
					float v0 = vs[iv], v1 = vs[iv + 1];
					float du = u1 - u0;
					float dv = v1 - v0;
					quad(pose, buf, 0xFFFFFFFF, light, 0, 1, 0,
							u0, y, -v1, 0, 0, u0, y, -v0, 0, dv, u1, y, -v0, du, dv, u1, y, -v1, du, 0);
				}
			}
		});
	}

	/**
	 * Renders the player's exact stored rail chip stacks ({@code railCounts[0..3] = $1, $5, $25, $100})
	 * using {@link CasinoChipLayout} across up to 4 barrels per denomination (up to 256 physical chips per kind —
	 * NEVER truncated at 28/30, and 100% aligned with physical 3D chip stack clicking!).
	 */
	public static void drawRailChipStacks(PoseStack.Pose pose, VertexConsumer buf, int[] railCounts,
			float railU0, float railV0, float railU1, float railV1, int light) {
		for (CasinoChipLayout.Barrel b : CasinoChipLayout.computeRailBarrels(railCounts, railU0, railV0, railU1, railV1)) {
			int d = b.denomIdx();
			for (int i = 0; i < b.count(); i++) {
				drawSingleChip(pose, buf, b.u(), b.baseY() + i * CasinoChipLayout.CHIP_H, b.v(),
						CasinoChipLayout.CHIP_R, CasinoChipLayout.CHIP_H * 0.88f,
						CHIP_BODY[d], CHIP_RIM[d], CHIP_CENTER[d], light);
			}
		}
	}

	/** Draws a compact 3D chip stack representing a dollar bet amount on a betting spot (or decorative house rack). */
	public static void drawChipStack(PoseStack.Pose pose, VertexConsumer buf, float cx, float cz,
			int value, float baseY, boolean multiColumn, int light) {
		if (value <= 0) return;
		int[] denoms = {5000, 1000, 500, 100, 25, 5, 1};
		int[] idxMap = {6, 5, 4, 3, 2, 1, 0};
		int rem = value;
		float chipR = 0.040f;
		float chipH = 0.013f;

		if (multiColumn) {
			int[] counts = new int[DiegeticTableBlockEntity.DENOM_COUNT];
			for (int i = 0; i < denoms.length; i++) {
				counts[idxMap[i]] = rem / denoms[i];
				rem %= denoms[i];
			}
			drawRailChipStacks(pose, buf, counts, cx - 0.24f, cz - 0.12f, cx + 0.24f, cz + 0.12f, light);
		} else {
			int hIdx = 0;
			for (int i = 0; i < denoms.length && hIdx < 16; i++) {
				int cnt = rem / denoms[i];
				rem %= denoms[i];
				int d = idxMap[i];
				int drawCnt = Math.min(16 - hIdx, cnt);
				for (int j = 0; j < drawCnt; j++) {
					drawSingleChip(pose, buf, cx, baseY + hIdx * chipH, cz, chipR * 0.86f, chipH * 0.88f,
							CHIP_BODY[d], CHIP_RIM[d], CHIP_CENTER[d], light);
					hIdx++;
				}
			}
		}
	}

	/** Public helper used by {@link ChipStackRenderer} to render sea-pickle-style placed 3D casino chips! */
	public static void drawPlacedChip(PoseStack.Pose pose, VertexConsumer buf, float cx, float y, float cz,
			float r, float h, int denomIdx, int light) {
		int d = Mth.clamp(denomIdx, 0, CHIP_BODY.length - 1);
		drawSingleChip(pose, buf, cx, y, cz, r, h, CHIP_BODY[d], CHIP_RIM[d], CHIP_CENTER[d], light);
	}

	private static void drawSingleChip(PoseStack.Pose pose, VertexConsumer buf, float cx, float y, float cz,
			float r, float h, int body, int rim, int center, int light) {
		box(pose, buf, cx - r * 0.82f, y, cz - r, cx + r * 0.82f, y + h, cz + r, body, light);
		box(pose, buf, cx - r, y, cz - r * 0.82f, cx + r, y + h, cz + r * 0.82f, body, light);
		float s = r * 0.26f;
		box(pose, buf, cx - s, y + h * 0.08f, cz - r - 0.001f, cx + s, y + h * 0.92f, cz + r + 0.001f, rim, light);
		box(pose, buf, cx - r - 0.001f, y + h * 0.08f, cz - s, cx + r + 0.001f, y + h * 0.92f, cz + s, rim, light);
		feltRect(pose, buf, cx - r * 0.50f, cz - r * 0.50f, cx + r * 0.50f, cz + r * 0.50f,
				y + h + 0.001f, center, light);
		feltBorder(pose, buf, cx - r * 0.56f, cz - r * 0.56f, cx + r * 0.56f, cz + r * 0.56f,
				y + h + 0.0015f, r * 0.11f, BRASS, light);
	}

	/** Draws a crisp pulsing golden hover highlight over the felt zone OR wrapping the 3D physical chip stack! */
	public static void drawHoverHighlight(PoseStack.Pose pose, VertexConsumer buf,
			DiegeticTableBlockEntity.HoverZone zone, long timeMs) {
		float pulse = 0.65f + 0.35f * Mth.sin(timeMs / 160.0f);
		int fillA = (int) (65 * pulse);
		int edgeA = (int) (240 * pulse);
		int rgb = zone.accentRgb() & 0xFFFFFF;
		if (zone.chipBox() != null) {
			CasinoChipLayout.StackBounds sb = zone.chipBox();
			box(pose, buf, sb.u0(), sb.y0(), sb.v0(), sb.u1(), sb.y1(), sb.v1(),
					(fillA << 24) | rgb, LightCoordsUtil.FULL_BRIGHT);
			feltBorder(pose, buf, sb.u0(), sb.v0(), sb.u1(), sb.v1(), sb.y1() + 0.002f, 0.012f,
					(edgeA << 24) | rgb, LightCoordsUtil.FULL_BRIGHT);
			feltBorder(pose, buf, sb.u0(), sb.v0(), sb.u1(), sb.v1(), sb.y0() + 0.011f, 0.012f,
					(edgeA << 24) | rgb, LightCoordsUtil.FULL_BRIGHT);
			return;
		}
		float y = TableCoords.SURFACE_Y + 0.011f;
		feltRect(pose, buf, zone.u0(), zone.v0(), zone.u1(), zone.v1(), y, (fillA << 24) | rgb, LightCoordsUtil.FULL_BRIGHT);
		feltBorder(pose, buf, zone.u0(), zone.v0(), zone.u1(), zone.v1(), y + 0.002f, 0.016f, (edgeA << 24) | rgb, LightCoordsUtil.FULL_BRIGHT);
	}

	/** Prints crisp full-bright text lying flat on the felt surface facing the player standing at the front rail. */
	public static void drawFeltText(PoseStack poseStack, SubmitNodeCollector collector, Font font,
			String text, float u, float v, float scale, int argb) {
		drawFeltTextAtY(poseStack, collector, font, text, u, TableCoords.SURFACE_Y + 0.014f, v, scale, argb);
	}

	/** Prints crisp full-bright horizontal text at an arbitrary height {@code y} above the felt (e.g. cards or puck). */
	public static void drawFeltTextAtY(PoseStack poseStack, SubmitNodeCollector collector, Font font,
			String text, float u, float y, float v, float scale, int argb) {
		poseStack.pushPose();
		poseStack.translate(u, y, -v);
		poseStack.rotate(Axis.XP.rotationDegrees(-90.0f));
		poseStack.scale(scale, -scale, scale);
		float halfW = font.width(text) * 0.5f;
		collector.submitText(poseStack, -halfW, -4.0f, Component.literal(text).getVisualOrderText(),
				false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, argb, 0, 0);
		poseStack.popPose();
	}

	/** Prints crisp camera-facing 3D billboard banner text floating cleanly above the table from ANY viewing angle! */
	public static void drawFloatingBanner(PoseStack poseStack, SubmitNodeCollector collector, Font font,
			String text, float u, float y, float v, float scale, int argb, Direction facing, CameraRenderState camera) {
		if (text == null || text.isEmpty()) return;
		poseStack.pushPose();
		poseStack.translate(u, y, -v);
		poseStack.rotate(Axis.YP.rotationDegrees(180.0f - camera.yRot - tableYaw(facing)));
		poseStack.rotate(Axis.XP.rotationDegrees(-camera.xRot));
		poseStack.scale(scale, -scale, scale);
		float halfW = font.width(text) * 0.5f;
		collector.submitText(poseStack, -halfW, -4.0f, Component.literal(text).getVisualOrderText(),
				true, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, argb, 0xC808100C, 0);
		poseStack.popPose();
	}
}
