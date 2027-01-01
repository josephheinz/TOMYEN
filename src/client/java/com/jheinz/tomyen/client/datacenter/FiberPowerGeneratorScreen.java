package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.FiberPowerGeneratorBlockEntity;
import com.jheinz.tomyen.datacenter.FiberPowerGeneratorMenu;
import com.jheinz.tomyen.datacenter.TransmutationCosts;

/**
 * Procedural dark-slate & mint-cyan console for the Data Center Fiber Power Generator:
 * displays live Watt draw, Watt-hour capacitor buffer, remaining runtime ETA, and Fuel / Empty / Core slots.
 */
public class FiberPowerGeneratorScreen extends AbstractContainerScreen<FiberPowerGeneratorMenu> {
	private static final int WIDTH = 176;
	private static final int HEIGHT = 196;

	private static final int BG = 0xFF10171E;
	private static final int PANEL = 0xFF16212B;
	private static final int MINT = 0xFF3CE6C8;
	private static final int COPPER = 0xFFD9895D;
	private static final int AMBER = 0xFFFFBA42;
	private static final int PURPLE = 0xFFC27BFF;
	private static final int RED = 0xFFFF5555;
	private static final int TEXT = 0xFFE6F4F7;
	private static final int DIM = 0xFF8AA2B0;

	public FiberPowerGeneratorScreen(FiberPowerGeneratorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, BG);
		graphics.outline(x, y, imageWidth, imageHeight, menu.isActive() ? MINT : 0xFF35505E);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 17, 0xFF1A2733);
		graphics.fill(x + 1, y + 16, x + imageWidth - 1, y + 17, COPPER);

		graphics.text(font, title, x + 7, y + 5, MINT, true);

		String status;
		int statusColor;
		if (menu.hasCore() && menu.drawWatts() <= menu.passiveCoreWatts()) {
			status = "CORE";
			statusColor = PURPLE;
		} else if (menu.isNoFuel()) {
			status = "EMPTY";
			statusColor = RED;
		} else if (menu.drawWatts() > 0) {
			status = "ONLINE";
			statusColor = MINT;
		} else if (menu.isClusterLinked()) {
			status = "IDLE";
			statusColor = AMBER;
		} else {
			status = "UNLINKED";
			statusColor = DIM;
		}
		graphics.text(font, Component.literal(status), x + imageWidth - font.width(status) - 7, y + 5, statusColor, true);

		// Top telemetry panel
		int px = x + 7;
		int py = y + 21;
		int pw = imageWidth - 14;
		graphics.fill(px, py, px + pw, py + 47, PANEL);
		graphics.outline(px, py, pw, 47, 0xFF284252);

		int drawW = menu.drawWatts();
		int capW = menu.capacityWatts();
		int passiveW = menu.passiveCoreWatts();
		int bufWh = menu.bufferWh();
		int totalWh = menu.totalWh();

		String loadStr = formatWatts(drawW) + " / " + formatWatts(capW);
		graphics.text(font, Component.literal(loadStr), px + 6, py + 5, drawW > 0 ? MINT : TEXT, false);

		String etaStr;
		int etaColor;
		int netFuelDraw = Math.max(0, drawW - passiveW);
		if (drawW > 0 && netFuelDraw == 0) {
			etaStr = "Unlimited";
			etaColor = PURPLE;
		} else if (netFuelDraw > 0 && totalWh > 0) {
			long secs = (totalWh * 3600L) / netFuelDraw;
			etaStr = "ETA " + TransmutationCosts.formatDuration(secs);
			etaColor = MINT;
		} else if (passiveW > 0) {
			etaStr = "+" + formatWatts(passiveW) + " Core";
			etaColor = PURPLE;
		} else {
			etaStr = formatWh(totalWh);
			etaColor = DIM;
		}
		graphics.text(font, Component.literal(etaStr), px + pw - font.width(etaStr) - 6, py + 5, etaColor, false);

		// Capacitor Wh bar
		int barX = px + 6;
		int barY = py + 17;
		int barW = pw - 12;
		graphics.fill(barX, barY, barX + barW, barY + 10, 0xFF0A1117);
		graphics.outline(barX, barY, barW, 10, 0xFF2A4A57);
		int fillW = (int) Math.min(barW - 2, ((long) (barW - 2) * bufWh) / FiberPowerGeneratorBlockEntity.MAX_BUFFER_WH);
		if (fillW > 0) {
			graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + 5, MINT);
			graphics.fill(barX + 1, barY + 5, barX + 1 + fillW, barY + 9, 0xFF1E9B87);
		}
		String bufTxt = String.format(Locale.ROOT, "%,d / %,d Wh", bufWh, FiberPowerGeneratorBlockEntity.MAX_BUFFER_WH);
		graphics.text(font, Component.literal(bufTxt), barX + (barW - font.width(bufTxt)) / 2, barY + 1, TEXT, true);

		// Sub-caption (kept cleanly inside 150px panel width)
		String hint = passiveW > 0
				? "Core: +" + formatWatts(passiveW) + " fuel-free"
				: "1 Rod = 1,000 Wh | Hopper";
		graphics.text(font, Component.literal(hint), px + 6, py + 33, passiveW > 0 ? PURPLE : DIM, false);

		// Machine Slots
		drawSlot(graphics, x + FiberPowerGeneratorMenu.FUEL_X, y + FiberPowerGeneratorMenu.SLOT_Y, AMBER);
		drawSlot(graphics, x + FiberPowerGeneratorMenu.EMPTY_X, y + FiberPowerGeneratorMenu.SLOT_Y, 0xFF496273);
		drawSlot(graphics, x + FiberPowerGeneratorMenu.CORE_X, y + FiberPowerGeneratorMenu.SLOT_Y, PURPLE);

		graphics.text(font, Component.literal("Fuel"), x + FiberPowerGeneratorMenu.FUEL_X - 1, y + 96, AMBER, false);
		graphics.text(font, Component.literal("Empty"), x + FiberPowerGeneratorMenu.EMPTY_X - 5, y + 96, DIM, false);
		graphics.text(font, Component.literal("Core"), x + FiberPowerGeneratorMenu.CORE_X - 2, y + 96, PURPLE, false);

		// Player inventory
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + FiberPowerGeneratorMenu.INV_X + col * 18,
						y + FiberPowerGeneratorMenu.INV_Y + row * 18, 0xFF2D404F);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + FiberPowerGeneratorMenu.INV_X + col * 18,
					y + FiberPowerGeneratorMenu.INV_Y + 58, 0xFF2D404F);
		}
	}

	private static String formatWatts(int watts) {
		if (watts >= 10_000) {
			return String.format(Locale.ROOT, "%.1fkW", watts / 1000.0);
		}
		return String.format(Locale.ROOT, "%,dW", watts);
	}

	private static String formatWh(int wh) {
		if (wh >= 10_000) {
			return String.format(Locale.ROOT, "%.1fkWh", wh / 1000.0);
		}
		return String.format(Locale.ROOT, "%,d Wh", wh);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A1117);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
