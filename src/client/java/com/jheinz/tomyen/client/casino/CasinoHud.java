package com.jheinz.tomyen.client.casino;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.jheinz.tomyen.MyMod;

/**
 * Minimal diegetic look-at prompt beneath the crosshair when aiming at a chip stack, roulette number,
 * blackjack action plaque, or craps dice — zero GUI windows!
 */
public final class CasinoHud {
	private CasinoHud() {
	}

	public static void initialize() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, MyMod.id("casino_look_prompt"), CasinoHud::extract);
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		CasinoLookHelper.LookTarget target = CasinoLookHelper.currentLookTarget();
		if (target == null) return;

		Font font = mc.font;
		String title = target.zone().title();
		String hint = target.zone().hint();
		int accent = 0xFF000000 | (target.zone().accentRgb() & 0xFFFFFF);

		int w = Math.max(font.width(title), font.width(hint)) + 14;
		int h = 25;
		int cx = graphics.guiWidth() / 2;
		int cy = graphics.guiHeight() / 2 + 16;
		int x0 = cx - w / 2;
		int y0 = cy;

		graphics.fill(x0, y0, x0 + w, y0 + h, 0xCC0D1612);
		graphics.outline(x0, y0, w, h, accent);
		graphics.centeredText(font, title, cx, y0 + 3, accent);
		graphics.centeredText(font, hint, cx, y0 + 14, 0xFFE6EFEA);
	}
}
