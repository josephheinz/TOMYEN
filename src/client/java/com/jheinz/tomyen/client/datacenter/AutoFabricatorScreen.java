package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.AutoFabricatorMenu;
import com.jheinz.tomyen.datacenter.TransmutationCosts;

/** Dark-slate factory console for the AI Auto-Fabricator. */
public class AutoFabricatorScreen extends AbstractContainerScreen<AutoFabricatorMenu> {
	private Button stockBtn;
	private Button exportBtn;

	public AutoFabricatorScreen(AutoFabricatorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 178);
	}

	@Override
	protected void init() {
		super.init();
		stockBtn = addRenderableWidget(Button.builder(Component.literal("Stock: 64"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutoFabricatorMenu.BTN_CYCLE_STOCK))
				.bounds(leftPos + 124, topPos + 24, 46, 16).build());
		exportBtn = addRenderableWidget(Button.builder(Component.literal("Export"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutoFabricatorMenu.BTN_TOGGLE_EXPORT))
				.bounds(leftPos + 124, topPos + 44, 46, 16).build());
		updateButtonLabels();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateButtonLabels();
	}

	private void updateButtonLabels() {
		if (stockBtn != null) {
			int tgt = menu.targetStock();
			stockBtn.setMessage(Component.literal(tgt == 0 ? "Max: Inf" : "Max: " + tgt));
		}
		if (exportBtn != null) {
			exportBtn.setMessage(Component.literal(menu.isAutoExport() ? "Auto: ON" : "Auto: OFF"));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0E151B);
		graphics.outline(x, y, imageWidth, imageHeight, menu.status() == 4 ? 0xFF38E8FF : 0xFF288FA8);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 17, 0xFF15222C);

		// 3x3 pattern grid slots
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				drawSlot(graphics, x + AutoFabricatorMenu.GRID_X + col * 18, y + AutoFabricatorMenu.GRID_Y + row * 18, 0xFF2B6075);
			}
		}
		// Arrow
		graphics.text(font, Component.literal("->"), x + 82, y + 46, 0xFF38E8FF, false);
		// Output slot
		drawSlot(graphics, x + AutoFabricatorMenu.OUTPUT_X, y + AutoFabricatorMenu.OUTPUT_Y, 0xFF4CFF88);

		// Player inventory slots
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + 8 + col * 18, y + 96 + row * 18, 0xFF283A47);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + 8 + col * 18, y + 154, 0xFF283A47);
		}

		graphics.text(font, title, x + 8, y + 5, 0xFF38E8FF, true);
		String statusTxt = switch (menu.status()) {
			case 0 -> "OFFLINE (Need Cluster + T1)";
			case 1 -> "Put 3x3 Recipe in Grid";
			case 2 -> "STOCKED (" + menu.currentStock() + " stored)";
			case 3 -> "WAITING FOR MATS (" + menu.currentStock() + ")";
			case 4 -> "CRAFTING " + TransmutationCosts.formatFlops(menu.flops()) + " | " + menu.currentStock();
			case 5 -> "LOCKED IN TECH TREE";
			default -> "IDLE";
		};
		int statusCol = switch (menu.status()) {
			case 4 -> 0xFF4CFF88;
			case 2 -> 0xFF38E8FF;
			case 3 -> 0xFFFFB020;
			case 5, 0 -> 0xFFFF5555;
			default -> 0xFF8AA0AE;
		};
		graphics.text(font, Component.literal(font.plainSubstrByWidth(statusTxt, imageWidth - 16)), x + 8, y + 83, statusCol, false);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A1015);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
