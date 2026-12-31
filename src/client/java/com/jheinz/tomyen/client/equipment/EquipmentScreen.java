package com.jheinz.tomyen.client.equipment;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.equipment.ArmorSetBonuses;
import com.jheinz.tomyen.equipment.EquipmentMenu;
import com.jheinz.tomyen.equipment.EquipmentSlotType;
import com.jheinz.tomyen.equipment.EquipmentSlots;

/**
 * Skyblock-style 4-slot Equipment screen: gilded slate panel listing Necklace, Ring 1, Ring 2, and Belt / Cloak
 * with live equipped names, active full-set armor bonus indicator, and the player's inventory below.
 */
public class EquipmentScreen extends AbstractContainerScreen<EquipmentMenu> {
	private static final int PANEL_BG = 0xF2171B22;
	private static final int PANEL_BORDER = 0xFF5A6577;
	private static final int HEADER_LINE = 0xFFD9A441;
	private static final int CARD_BG = 0xFF1E242E;
	private static final int SLOT_BG = 0xFF101319;
	private static final int SLOT_BORDER = 0xFF3E4754;
	private static final int TEXT = 0xFFF0F2F5;
	private static final int DIM = 0xFF8E99A8;
	private static final int EMPTY_COLOR = 0xFF58616E;
	private static final int SET_ACTIVE = 0xFF55FF88;

	private static final int LABEL_X = EquipmentMenu.SLOT_X + 23;
	private static final int LABEL_MAX_W = EquipmentMenu.WIDTH - LABEL_X - 10;

	public EquipmentScreen(EquipmentMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, EquipmentMenu.WIDTH, EquipmentMenu.HEIGHT);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x0 = leftPos;
		int y0 = topPos;

		// Outer panel + gilded top rule.
		graphics.fill(x0, y0, x0 + imageWidth, y0 + imageHeight, PANEL_BG);
		graphics.outline(x0, y0, imageWidth, imageHeight, PANEL_BORDER);
		graphics.fill(x0 + 1, y0 + 1, x0 + imageWidth - 1, y0 + 2, HEADER_LINE);

		// Subtle cards behind each of the 4 equipment rows.
		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			int ry = y0 + EquipmentMenu.slotY(i) - 2;
			graphics.fill(x0 + 8, ry, x0 + imageWidth - 8, ry + 20, CARD_BG);
		}

		// Slot backgrounds & colored borders for typed equipment slots.
		for (Slot slot : menu.slots) {
			int sx = x0 + slot.x - 1;
			int sy = y0 + slot.y - 1;
			graphics.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
			int border = slot.index < EquipmentSlots.COUNT
					? EquipmentSlotType.forIndex(slot.index).accentColor()
					: SLOT_BORDER;
			graphics.outline(sx, sy, 18, 18, border);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.text(font, title, 8, 7, HEADER_LINE, false);

		// Active full-set armor badge in top-right header.
		if (minecraft != null && minecraft.player != null) {
			ArmorSetBonuses.ArmorSet activeSet = ArmorSetBonuses.activeFullSet(minecraft.player);
			if (activeSet != null) {
				Component badge = Component.translatable("container.tomyen.equipment.set_badge", activeSet.bonusName());
				var clipped = Language.getInstance().getVisualOrder(font.substrByWidth(badge, 98));
				int w = font.width(clipped);
				graphics.text(font, clipped, imageWidth - 8 - w, 7, SET_ACTIVE, false);
			}
		}

		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			int y = EquipmentMenu.slotY(i);
			EquipmentSlotType type = EquipmentSlotType.forIndex(i);
			ItemStack stack = menu.slots.get(i).getItem();
			graphics.text(font, EquipmentSlots.slotTitle(i), LABEL_X, y, type.accentColor(), false);
			if (stack.isEmpty()) {
				graphics.text(font, Component.translatable("container.tomyen.equipment.empty"), LABEL_X, y + 9, EMPTY_COLOR, false);
			} else {
				var name = Language.getInstance().getVisualOrder(font.substrByWidth(stack.getHoverName(), LABEL_MAX_W));
				graphics.text(font, name, LABEL_X, y + 9, TEXT, false);
			}
		}

		graphics.text(font, playerInventoryTitle, EquipmentMenu.INVENTORY_X, EquipmentMenu.INVENTORY_Y - 10, DIM, false);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractTooltip(graphics, mouseX, mouseY);
		if (hoveredSlot != null && hoveredSlot.index < EquipmentSlots.COUNT && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
			EquipmentSlotType type = EquipmentSlotType.forIndex(hoveredSlot.index);
			Component hint = Component.translatable("container.tomyen.equipment.empty_hint", type.displayName());
			graphics.setTooltipForNextFrame(font, font.split(hint, 170), mouseX, mouseY);
		}
	}
}
