package com.jheinz.tomyen.client.danceoff;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.danceoff.DanceOff;
import com.jheinz.tomyen.danceoff.DanceOffNetworking.EndPayload;

/**
 * Villager Dance-Off rhythm popup panel matching the TOMYEN {@code FishingHud} visual language:
 * sleek dark rounded frame below the crosshair, live score readout, 8-beat glowing rhythm track, and end verdict flash.
 */
final class DanceOffHud {
	private static final int WIDTH = 186;
	private static final int PANEL = 0xD20E151C;
	private static final int PANEL_EDGE = 0x5A9DB4C8;
	private static final int BADGE = 0xFF22313F;
	private static final int TEXT = 0xFFE9EFF5;
	private static final int TEXT_DIM = 0xFF8C9BAA;
	private static final ItemStack BADGE_ICON = new ItemStack(Items.JUKEBOX);

	private DanceOffHud() {
	}

	static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		DanceOffMinigame game = DanceOffClient.game;
		if (game == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		panel(graphics, minecraft.font, game, partial);
	}

	private static void panel(GuiGraphicsExtractor graphics, Font font, DanceOffMinigame game, float partial) {
		float appear = easeOutCubic(game.introProgress(partial));
		float alpha = appear;
		float sinceEnd = game.running() ? -1.0f : game.age - DanceOffClient.endAge + partial;
		if (sinceEnd > DanceOffClient.RESULT_TICKS - 12) {
			alpha *= Mth.clamp((DanceOffClient.RESULT_TICKS - sinceEnd) / 12.0f, 0.0f, 1.0f);
		}
		if (alpha <= 0.02f) {
			return;
		}

		int body = game.bodyHeight();
		int height = 22 + body + 15;
		int x0 = (graphics.guiWidth() - WIDTH) / 2;
		int y0 = graphics.guiHeight() / 2 + 18;

		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0f, (1.0f - appear) * 10.0f);
		roundedPanel(graphics, x0, y0, WIDTH, height, alpha);

		// Header: Jukebox badge + title + live score (X / 16, need 9+)
		badge(graphics, x0 + 6, y0 + 5, alpha);
		Component title = Component.translatable("hud.tomyen.dance_off.title");
		graphics.text(font, title, x0 + 23, y0 + 7, DanceOffMinigame.alpha(TEXT, alpha), false);

		int shownScore = DanceOffClient.verdict != null ? DanceOffClient.verdict.score() : game.score;
		boolean winning = shownScore >= game.winThreshold();
		Component scoreText = Component.translatable("hud.tomyen.dance_off.score", shownScore, DanceOff.MAX_SCORE);
		int scoreW = font.width(scoreText);
		graphics.text(font, scoreText, x0 + WIDTH - 7 - scoreW, y0 + 7,
				DanceOffMinigame.alpha(winning ? DanceOffMinigame.GOLD_LIGHT : DanceOffMinigame.EMERALD_LIGHT, alpha), false);

		// Rhythm Bar & 8-beat pips
		int bodyY = y0 + 22;
		game.extract(graphics, font, x0 + 8, bodyY, WIDTH - 16, partial, alpha);

		if (game.running()) {
			Component hint = Component.translatable("hud.tomyen.dance_off.hint");
			small(graphics, font, hint, x0 + WIDTH / 2, bodyY + body + 4, DanceOffMinigame.alpha(TEXT_DIM, alpha));
		} else {
			result(graphics, font, x0, y0, height, sinceEnd, alpha, game);
		}

		graphics.pose().popMatrix();
	}

	private static void result(GuiGraphicsExtractor graphics, Font font, int x0, int y0, int height,
			float sinceEnd, float alpha, DanceOffMinigame game) {
		EndPayload verdict = DanceOffClient.verdict;
		boolean won = verdict != null ? verdict.won() : game.score >= game.winThreshold();
		int score = verdict != null ? verdict.score() : game.score;
		int color = won ? 0xFF5BD46A : 0xFFE8C547;

		float flash = 1.0f - Mth.clamp(sinceEnd / 16.0f, 0.0f, 1.0f);
		graphics.fill(x0 + 1, y0 + 1, x0 + WIDTH - 1, y0 + height - 1, DanceOffMinigame.alpha(color, 0.45f * flash * alpha));
		graphics.fill(x0 + 1, y0 + 19, x0 + WIDTH - 1, y0 + height - 1, DanceOffMinigame.alpha(0xFF0E151C, 0.84f * alpha));

		Component outcomeTitle = Component.translatable(won ? "hud.tomyen.dance_off.win" : "hud.tomyen.dance_off.loss");
		float pop = 1.0f + 0.22f * (1.0f - easeOutCubic(Mth.clamp(sinceEnd / 6.0f, 0.0f, 1.0f)));
		int cx = x0 + WIDTH / 2;
		int cy = y0 + 22 + (height - 22) / 2 - 7;
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, cy);
		graphics.pose().scale(1.2f * pop, 1.2f * pop);
		graphics.centeredText(font, outcomeTitle, 0, -4, DanceOffMinigame.alpha(color, alpha));
		graphics.pose().popMatrix();

		Component detail;
		if (won && verdict != null) {
			detail = verdict.droppedDisc()
					? Component.translatable("hud.tomyen.dance_off.win_detail_disc", score, DanceOff.MAX_SCORE, verdict.emeralds())
					: Component.translatable("hud.tomyen.dance_off.win_detail", score, DanceOff.MAX_SCORE, verdict.emeralds());
		} else {
			detail = Component.translatable("hud.tomyen.dance_off.loss_detail", score, DanceOff.MAX_SCORE, DanceOff.WIN_THRESHOLD);
		}
		small(graphics, font, detail, cx, cy + 9, DanceOffMinigame.alpha(won ? DanceOffMinigame.GOLD_LIGHT : TEXT_DIM, alpha));
	}

	private static void badge(GuiGraphicsExtractor graphics, int x, int y, float alpha) {
		graphics.fill(x + 1, y, x + 13, y + 14, DanceOffMinigame.alpha(BADGE, alpha));
		graphics.fill(x, y + 1, x + 14, y + 13, DanceOffMinigame.alpha(BADGE, alpha));
		if (alpha > 0.85f) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 1, y + 1);
			graphics.pose().scale(0.75f, 0.75f);
			graphics.item(BADGE_ICON, 0, 0);
			graphics.pose().popMatrix();
		}
	}

	private static void roundedPanel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, float alpha) {
		int edge = DanceOffMinigame.alpha(PANEL_EDGE, alpha);
		int fill = DanceOffMinigame.alpha(PANEL, alpha);
		graphics.fill(x + 2, y, x + width - 2, y + 1, edge);
		graphics.fill(x + 2, y + height - 1, x + width - 2, y + height, edge);
		graphics.fill(x, y + 2, x + 1, y + height - 2, edge);
		graphics.fill(x + width - 1, y + 2, x + width, y + height - 2, edge);
		graphics.fill(x + 1, y + 1, x + 2, y + 2, edge);
		graphics.fill(x + width - 2, y + 1, x + width - 1, y + 2, edge);
		graphics.fill(x + 1, y + height - 2, x + 2, y + height - 1, edge);
		graphics.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, edge);
		graphics.fill(x + 2, y + 1, x + width - 2, y + height - 1, fill);
		graphics.fill(x + 1, y + 2, x + 2, y + height - 2, fill);
		graphics.fill(x + width - 2, y + 2, x + width - 1, y + height - 2, fill);
		graphics.fill(x + 2, y + 1, x + width - 2, y + 2, DanceOffMinigame.alpha(0x22FFFFFF, alpha));
	}

	private static void small(GuiGraphicsExtractor graphics, Font font, Component text, int cx, int y, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, y);
		graphics.pose().scale(0.75f, 0.75f);
		graphics.centeredText(font, text, 0, 0, color);
		graphics.pose().popMatrix();
	}

	private static float easeOutCubic(float t) {
		float u = 1.0f - t;
		return 1.0f - u * u * u;
	}
}
