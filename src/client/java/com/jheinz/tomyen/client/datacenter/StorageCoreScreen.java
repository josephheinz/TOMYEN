package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.StorageCoreMenu;

/** Unified 27-slot Smart Storage Core UI with Prev/Next page buttons and one-click Auto-Sort Deposit. */
public class StorageCoreScreen extends AbstractContainerScreen<StorageCoreMenu> {
	public StorageCoreScreen(StorageCoreMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 176);
	}

	@Override
	protected void init() {
		super.init();
		int y = topPos + 75;
		addRenderableWidget(Button.builder(Component.literal("<"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, StorageCoreMenu.BTN_PREV))
				.bounds(leftPos + 8, y, 20, 16).build());
		addRenderableWidget(Button.builder(Component.literal(">"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, StorageCoreMenu.BTN_NEXT))
				.bounds(leftPos + 30, y, 20, 16).build());
		addRenderableWidget(Button.builder(Component.translatable("container.tomyen.storage_core.sort"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, StorageCoreMenu.BTN_SORT_IN))
				.bounds(leftPos + 96, y, 72, 16).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;
		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF101824);
		graphics.outline(x, y, imageWidth, imageHeight, 0xFF33AAFF);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 16, 0xFF172638);

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + 8 + col * 18, y + 20 + row * 18, 0xFF3399EE);
			}
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + 8 + col * 18, y + 94 + row * 18, 0xFF334458);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + 8 + col * 18, y + 152, 0xFF334458);
		}

		graphics.text(font, title, x + 8, y + 5, 0xFF66CCFF, true);
		String stacksTxt = menu.totalStacks() + " stacks";
		graphics.text(font, Component.literal(stacksTxt), x + imageWidth - font.width(stacksTxt) - 8, y + 5, 0xFF8FB8D8, false);
		String pageText = "P" + (menu.page() + 1) + "/" + menu.totalPages();
		int gapCenter = x + 50 + (96 - 50) / 2;
		graphics.text(font, Component.literal(pageText), gapCenter - font.width(pageText) / 2, y + 79, 0xFFB8D8F0, false);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A1018);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
