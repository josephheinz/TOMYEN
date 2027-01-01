package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.ServerRackMenu;

/** Procedural dark-metal Server Rack GUI: 4 blade bays, 1 chip bay, 1 power fuel slot, live FLOPS & Heat readout. */
public class ServerRackScreen extends AbstractContainerScreen<ServerRackMenu> {
	public ServerRackScreen(ServerRackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 166);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;
		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF141B22);
		graphics.outline(x, y, imageWidth, imageHeight, 0xFF39C5E0);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 16, 0xFF1C2733);

		// Slot backgrounds
		for (int i = 0; i < 4; i++) {
			drawSlotBox(graphics, x + ServerRackMenu.BLADE_X + i * 20, y + ServerRackMenu.BLADE_Y, 0xFF28B8D5);
		}
		drawSlotBox(graphics, x + ServerRackMenu.CHIP_X, y + ServerRackMenu.CHIP_Y, 0xFF55FF99);
		drawSlotBox(graphics, x + ServerRackMenu.FUEL_X, y + ServerRackMenu.FUEL_Y, 0xFFFFAA33);

		// Player inventory frame
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlotBox(graphics, x + 8 + col * 18, y + 84 + row * 18, 0xFF364552);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlotBox(graphics, x + 8 + col * 18, y + 142, 0xFF364552);
		}

		// Labels
		graphics.text(font, title, x + 8, y + 5, 0xFF38E8FF, true);
		graphics.text(font, Component.literal("GPUs / CPUs"), x + 26, y + 46, 0xFF9CB4C4, false);
		graphics.text(font, Component.literal("RAM"), x + 114, y + 46, 0xFF55FF99, false);
		graphics.text(font, Component.literal("Fuel"), x + 141, y + 46, 0xFFFFAA33, false);

		// Fuel / Fiber Grid power bar & stats
		int barX = x + 26;
		int barY = y + 57;
		graphics.fill(barX, barY, barX + 128, barY + 10, 0xFF222E38);
		if (menu.isGridPowered()) {
			graphics.fill(barX, barY, barX + 128, barY + 10, 0xFF26C9AE);
			String gridTxt = "FIBER GRID (" + menu.gridWatts() + "W)";
			graphics.text(font, Component.literal(gridTxt), barX + (128 - font.width(gridTxt)) / 2, barY + 1, 0xFF0A171C, false);
		} else {
			int filled = (int) (menu.burnFraction() * 128.0f);
			graphics.fill(barX, barY, barX + filled, barY + 10, 0xFFFFAA33);
		}
		graphics.text(font, Component.literal("Rack: " + menu.flops() + " FLOPS   Temp: " + menu.heat() + "C"),
				x + 26, y + 70, 0xFFD8ECF5, false);
	}

	private static void drawSlotBox(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0C1116);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
