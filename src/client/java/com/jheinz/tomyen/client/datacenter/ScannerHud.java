package com.jheinz.tomyen.client.datacenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.joml.Vector2f;
import org.joml.Vector3fc;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.client.neuralink.NeuralSenses;
import com.jheinz.tomyen.client.neuralink.NeuralStyle;
import com.jheinz.tomyen.datacenter.DataCenterNetworking;

import static com.jheinz.tomyen.client.neuralink.NeuralStyle.CYAN;
import static com.jheinz.tomyen.client.neuralink.NeuralStyle.DIM;
import static com.jheinz.tomyen.client.neuralink.NeuralStyle.TEXT;
import static com.jheinz.tomyen.client.neuralink.NeuralStyle.argb;

/**
 * Neuralink-styled HUD companion for the AI Orbital Scanner:
 * <ul>
 *   <li>Cyan glass status chip with sharp corner brackets ({@link NeuralStyle#panel}) & live pulse timer bar.</li>
 *   <li>World-projected 3D diamond waypoint markers over the top 6 distinct rare finds (with off-screen edge chevron for #1!).</li>
 *   <li>Subtle cyan sonar sweep line flash on scan trigger.</li>
 * </ul>
 */
public final class ScannerHud {
	public static final long DISPLAY_DURATION_MS = 20_000L;
	private static final long PULSE_FLASH_MS = 320L;
	private static final int EDGE_MARGIN = 18;

	private static String modeName = "";
	private static int scanRadius;
	private static int scanFlops;
	private static int totalLocked;
	private static List<DataCenterNetworking.ScanHit> waypoints = List.of();
	private static long startedAtMs;
	private static long expiresAtMs;

	private ScannerHud() {
	}

	public static void initialize() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, MyMod.id("ai_orbital_radar"), ScannerHud::extract);
	}

	public static void apply(DataCenterNetworking.ScannerResults results) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 origin = mc.player != null ? mc.player.getEyePosition() : Vec3.ZERO;
		ScannerVision.apply(results, origin);

		long now = Util.getMillis();
		startedAtMs = now;
		expiresAtMs = now + DISPLAY_DURATION_MS;
		modeName = results.modeName();
		scanRadius = results.radius();
		scanFlops = results.flops();
		totalLocked = results.hits().size();

		// Deduplicate down to the top 6 distinct veins / bosses for clean world-space diamond waypoints!
		List<DataCenterNetworking.ScanHit> dedup = new ArrayList<>();
		for (DataCenterNetworking.ScanHit hit : results.hits()) {
			if (dedup.size() >= 6) break;
			boolean nearSame = false;
			for (DataCenterNetworking.ScanHit prev : dedup) {
				if (prev.label().equals(hit.label()) && prev.pos().distSqr(hit.pos()) < 25.0) {
					nearSame = true;
					break;
				}
			}
			if (!nearSame) {
				dedup.add(hit);
			}
		}
		waypoints = dedup;
	}

	public static void clear() {
		waypoints = List.of();
		expiresAtMs = 0L;
		ScannerVision.clear();
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		long now = Util.getMillis();
		if (now > expiresAtMs) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			return;
		}

		Font font = mc.font;
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();

		// 1. Subtle Neuralink-style cyan sonar sweep line flash on trigger
		long age = now - startedAtMs;
		if (age < PULSE_FLASH_MS) {
			float t = age / (float) PULSE_FLASH_MS;
			int scanY = (int) (h * t);
			int a = (int) (140 * (1.0f - t));
			graphics.fill(0, Math.max(0, scanY - 2), w, Math.min(h, scanY + 2), argb(a, CYAN));
		}

		// 2. World-projected 3D diamond markers on top distinct targets (exact NeuralSenses look!)
		float remainFrac = Mth.clamp((expiresAtMs - now) / (float) DISPLAY_DURATION_MS, 0.0f, 1.0f);
		float fade = Mth.clamp((expiresAtMs - now) / 2500.0f, 0.0f, 1.0f);
		Vec3 camPos = mc.gameRenderer.mainCamera().position();

		for (int i = 0; i < waypoints.size(); i++) {
			DataCenterNetworking.ScanHit hit = waypoints.get(i);
			if (!"Hostiles & Bosses".equals(modeName) && mc.level.getBlockState(hit.pos()).isAir()) {
				continue;
			}
			Vec3 point = Vec3.atCenterOf(hit.pos());
			int dist = (int) Math.round(camPos.distanceTo(point));
			String label = hit.label() + " " + dist + "m";
			Vector2f at = NeuralSenses.project(graphics, point);
			int rgb = hit.color() & 0xFFFFFF;
			int alpha = (int) (255 * fade);

			if (at != null && at.x >= EDGE_MARGIN && at.x <= w - EDGE_MARGIN
					&& at.y >= EDGE_MARGIN && at.y <= h - EDGE_MARGIN) {
				diamond(graphics, at.x, at.y, 4, argb(alpha, rgb));
				diamond(graphics, at.x, at.y, 6, argb((int) (90 * fade), rgb));
				graphics.centeredText(font, label, Math.round(at.x), Math.round(at.y) - 16, argb(alpha, rgb));
			} else if (i == 0) {
				// Off-screen directional chevron for the #1 highest-priority target!
				float angle = screenAngle(point);
				float ex = w / 2.0f + Mth.sin(angle) * (w / 2.0f - EDGE_MARGIN);
				float ey = h / 2.0f - Mth.cos(angle) * (h / 2.0f - EDGE_MARGIN);
				chevron(graphics, ex, ey, angle, 6, argb(alpha, rgb));
				int tx = Mth.clamp(Math.round(ex - Mth.sin(angle) * 18), font.width(label) / 2 + 4, w - font.width(label) / 2 - 4);
				int ty = Mth.clamp(Math.round(ey + Mth.cos(angle) * 14) - 4, 4, h - 12);
				graphics.centeredText(font, label, tx, ty, argb((int) (220 * fade), rgb));
			}
		}

		// 3. Sleek NeuralStyle glass status chip in top-right corner
		int panelW = 148;
		int panelH = 38;
		int x0 = w - panelW - 8;
		int y0 = 8;
		NeuralStyle.panel(graphics, x0, y0, x0 + panelW, y0 + panelH, CYAN);

		String head = "▸ AI X-RAY: " + modeName.toUpperCase(Locale.ROOT);
		if (font.width(head) > panelW - 10) {
			head = head.substring(0, Math.min(head.length(), 20)) + "..";
		}
		graphics.text(font, head, x0 + 5, y0 + 5, argb(0xFF, CYAN), false);

		String stats = String.format(Locale.ROOT, "%d locked  |  %dm  |  %,dF", totalLocked, scanRadius, scanFlops);
		graphics.text(font, stats, x0 + 5, y0 + 16, DIM, false);

		// Timer bar along bottom of chip
		int bx0 = x0 + 5;
		int bx1 = x0 + panelW - 5;
		int by = y0 + 28;
		graphics.fill(bx0, by, bx1, by + 3, argb(0x35, CYAN));
		int filled = bx0 + Math.round((bx1 - bx0) * remainFrac);
		graphics.fill(bx0, by, filled, by + 3, argb(0xFF, remainFrac < 0.2f ? 0xFF5A1F : CYAN));
		String secs = Math.max(1, (expiresAtMs - now + 999) / 1000) + "s";
		graphics.text(font, secs, bx1 - font.width(secs), y0 + 16, TEXT, false);
	}

	private static float screenAngle(Vec3 point) {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		Vec3 offset = point.subtract(camera.position());
		Vector3fc left = camera.leftVector();
		Vector3fc up = camera.upVector();
		Vector3fc forward = camera.forwardVector();
		double x = -(offset.x * left.x() + offset.y * left.y() + offset.z * left.z());
		double y = offset.x * up.x() + offset.y * up.y() + offset.z * up.z();
		double depth = offset.x * forward.x() + offset.y * forward.y() + offset.z * forward.z();
		if (depth < 0.0) {
			y -= Math.abs(depth);
		}
		return (float) Math.atan2(x, y);
	}

	private static void diamond(GuiGraphicsExtractor graphics, float x, float y, float r, int color) {
		NeuralStyle.line(graphics, x, y - r, x + r, y, color);
		NeuralStyle.line(graphics, x + r, y, x, y + r, color);
		NeuralStyle.line(graphics, x, y + r, x - r, y, color);
		NeuralStyle.line(graphics, x - r, y, x, y - r, color);
	}

	private static void chevron(GuiGraphicsExtractor graphics, float x, float y, float angle, float size, int color) {
		for (float side : new float[] {-0.6f, 0.6f}) {
			float back = angle + Mth.PI + side;
			NeuralStyle.line(graphics, x, y, x + Mth.sin(back) * size, y - Mth.cos(back) * size, color);
		}
	}
}
