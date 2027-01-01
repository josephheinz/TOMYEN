package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.EnchantSynthesizerBlockEntity;
import com.jheinz.tomyen.datacenter.EnchantSynthesizerMenu;
import com.jheinz.tomyen.datacenter.TransmutationCosts;

/** Arcane-AI purple/gold UI for deterministic max-level enchanting, cap-free fusion, and curse purging. */
public class EnchantSynthesizerScreen extends AbstractContainerScreen<EnchantSynthesizerMenu> {
	public EnchantSynthesizerScreen(EnchantSynthesizerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 204, 184);
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.literal("<"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnchantSynthesizerMenu.BTN_PREV))
				.bounds(leftPos + 82, topPos + 24, 18, 16).build());
		addRenderableWidget(Button.builder(Component.literal(">"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnchantSynthesizerMenu.BTN_NEXT))
				.bounds(leftPos + 178, topPos + 24, 18, 16).build());

		addRenderableWidget(Button.builder(Component.literal("Imprint"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnchantSynthesizerMenu.BTN_IMPRINT))
				.bounds(leftPos + 82, topPos + 46, 56, 16).build());
		addRenderableWidget(Button.builder(Component.literal("Fuse 1+2"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnchantSynthesizerMenu.BTN_FUSE))
				.bounds(leftPos + 141, topPos + 46, 55, 16).build());
		addRenderableWidget(Button.builder(Component.literal("Purge Curses"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnchantSynthesizerMenu.BTN_PURGE))
				.bounds(leftPos + 82, topPos + 65, 114, 15).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF151020);
		graphics.outline(x, y, imageWidth, imageHeight, 0xFFBA68FF);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 17, 0xFF221735);

		// Target & Donor slots
		drawSlot(graphics, x + EnchantSynthesizerMenu.SLOT_TARGET_X, y + EnchantSynthesizerMenu.SLOT_Y, 0xFF45E8FF);
		drawSlot(graphics, x + EnchantSynthesizerMenu.SLOT_DONOR_X, y + EnchantSynthesizerMenu.SLOT_Y, 0xFFFFB84D);
		graphics.text(font, Component.literal("Target"), x + 16, y + 51, 0xFF88D8FF, false);
		graphics.text(font, Component.literal("Donor"), x + 52, y + 51, 0xFFFFCC77, false);

		// Player inventory
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + 22 + col * 18, y + 102 + row * 18, 0xFF3E3054);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + 22 + col * 18, y + 160, 0xFF3E3054);
		}

		graphics.text(font, title, x + 8, y + 5, 0xFFE0B8FF, true);

		EnchantSynthesizerBlockEntity.EnchantOption opt = EnchantSynthesizerBlockEntity.OPTIONS.get(menu.selectedIndex());
		int xpCost = EnchantSynthesizerBlockEntity.discountedXpCost(opt.baseXp(), menu.flops(), menu.aiTier());
		boolean canImprint = menu.aiTier() >= opt.minTier() && menu.flops() >= opt.minFlops();

		// Selected enchantment box
		graphics.fill(x + 102, y + 24, x + 176, y + 40, 0xFF241B36);
		graphics.outline(x + 102, y + 24, 74, 16, canImprint ? 0xFF4CFF88 : 0xFFFF5555);
		String shortLabel = opt.label().length() > 13 ? opt.label().substring(0, 12) + "." : opt.label();
		graphics.text(font, Component.literal(shortLabel), x + 105, y + 28, canImprint ? 0xFFE8FFEA : 0xFFFFAAAA, false);

		String info = String.format(Locale.ROOT, "T%d | %s | %d LVL (Req T%d)",
				menu.aiTier(), TransmutationCosts.formatFlops(menu.flops()), xpCost, opt.minTier());
		graphics.text(font, Component.literal(font.plainSubstrByWidth(info, imageWidth - 16)), x + 8, y + 86,
				canImprint ? 0xFF66EEFF : 0xFFFFB020, false);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0C0814);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
