package com.jheinz.tomyen.client.equipment;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

import com.jheinz.tomyen.equipment.ArmorSetBonuses;
import com.jheinz.tomyen.equipment.EquipmentSlotType;
import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.equipment.TypedEquipmentSlot;

/**
 * Shared vanilla-styled attached right side-panel renderer, bounds check, and tooltip helper
 * for TOMYEN's 4 embedded accessory slots in both Survival {@code InventoryScreen} and
 * Creative {@code CreativeModeInventoryScreen}'s Survival Inventory tab.
 */
public final class InventoryAccessoryPanel {
	// Survival InventoryScreen attached right wing (imageWidth = 176)
	public static final int SURVIVAL_PANEL_X = 173;
	public static final int SURVIVAL_PANEL_Y = 2;
	public static final int SURVIVAL_PANEL_W = 29;
	public static final int SURVIVAL_SLOT_X = TypedEquipmentSlot.SURVIVAL_SLOT_X; // 179
	public static final int SURVIVAL_SLOT_Y = TypedEquipmentSlot.SURVIVAL_SLOT_Y; // 8
	public static final int SURVIVAL_EFFECTS_SHIFT = 28;

	// CreativeModeInventoryScreen Survival Inventory tab attached right wing (imageWidth = 195)
	public static final int CREATIVE_PANEL_X = 192;
	public static final int CREATIVE_PANEL_Y = 0;
	public static final int CREATIVE_PANEL_W = 28;
	public static final int CREATIVE_SLOT_X = 197;
	public static final int CREATIVE_SLOT_Y = 6;
	public static final int CREATIVE_EFFECTS_SHIFT = 27;

	public static final int BASE_PANEL_H = 82;
	private static final int SET_BADGE_EXTRA_H = 13;
	private static final int SET_BADGE_W = 18;
	private static final int SET_BADGE_H = 10;

	// Authentic vanilla inventory palette (verified from inventory.png & tab_inventory.png)
	private static final int BORDER_BLACK = 0xFF000000;
	private static final int BEVEL_LIGHT = 0xFFFFFFFF;
	private static final int BODY_GREY = 0xFFC6C6C6;
	private static final int BEVEL_DARK = 0xFF555555;
	private static final int SLOT_SHADOW = 0xFF373737;
	private static final int SLOT_FILL = 0xFF8B8B8B;
	private static final int BADGE_BG = 0xFF232730;

	private InventoryAccessoryPanel() {
	}

	public static ArmorSetBonuses.ArmorSet activeSet() {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc != null ? mc.player : null;
		return player != null ? ArmorSetBonuses.activeFullSet(player) : null;
	}

	public static int panelHeight(boolean hasActiveSet) {
		return hasActiveSet ? BASE_PANEL_H + SET_BADGE_EXTRA_H : BASE_PANEL_H;
	}

	/** Draws the seamless vanilla-styled attached right wing + 4 recessed slot wells + optional 4/4 set badge. */
	public static void drawSurvivalPanel(GuiGraphicsExtractor graphics, int leftPos, int topPos) {
		drawPanel(graphics, leftPos + SURVIVAL_PANEL_X, topPos + SURVIVAL_PANEL_Y, SURVIVAL_PANEL_W,
				leftPos + SURVIVAL_SLOT_X, topPos + SURVIVAL_SLOT_Y);
	}

	/** Draws the matching attached right wing on Creative's Survival Inventory tab. */
	public static void drawCreativePanel(GuiGraphicsExtractor graphics, int leftPos, int topPos) {
		drawPanel(graphics, leftPos + CREATIVE_PANEL_X, topPos + CREATIVE_PANEL_Y, CREATIVE_PANEL_W,
				leftPos + CREATIVE_SLOT_X, topPos + CREATIVE_SLOT_Y);
	}

	private static void drawPanel(GuiGraphicsExtractor graphics, int x0, int y0, int width, int slotX, int slotY) {
		ArmorSetBonuses.ArmorSet activeSet = activeSet();
		int height = panelHeight(activeSet != null);
		int x1 = x0 + width;
		int y1 = y0 + height;

		// Outer black border (top, right, bottom) with vanilla 1px rounded right corners.
		graphics.fill(x0 + 2, y0, x1 - 2, y0 + 1, BORDER_BLACK);
		graphics.fill(x1 - 2, y0 + 1, x1 - 1, y0 + 2, BORDER_BLACK);
		graphics.fill(x1 - 1, y0 + 2, x1, y1 - 2, BORDER_BLACK);
		graphics.fill(x1 - 2, y1 - 2, x1 - 1, y1 - 1, BORDER_BLACK);
		graphics.fill(x0 + 2, y1 - 1, x1 - 2, y1, BORDER_BLACK);

		// Main mid-grey body overlapping the host inventory's right edge bevel (x0..x0+2) seamlessly.
		graphics.fill(x0, y0 + 1, x1 - 2, y1 - 2, BODY_GREY);
		graphics.fill(x0 + 2, y1 - 2, x1 - 2, y1 - 1, BODY_GREY);

		// Top 2px light bevel.
		graphics.fill(x0 + 1, y0 + 1, x1 - 2, y0 + 2, BEVEL_LIGHT);
		graphics.fill(x0 + 1, y0 + 2, x1 - 3, y0 + 3, BEVEL_LIGHT);

		// Right 2px dark bevel.
		graphics.fill(x1 - 3, y0 + 3, x1 - 1, y1 - 2, BEVEL_DARK);
		graphics.fill(x1 - 2, y0 + 2, x1 - 1, y0 + 3, BEVEL_DARK);

		// Bottom 2px dark bevel.
		graphics.fill(x0 + 1, y1 - 3, x1 - 2, y1 - 1, BEVEL_DARK);
		graphics.fill(x0, y1 - 2, x0 + 2, y1 - 1, BEVEL_DARK);

		// Inner top-right bevel transition pixel (authentic vanilla corner).
		graphics.fill(x1 - 3, y0 + 2, x1 - 2, y0 + 3, BODY_GREY);

		// 4 authentic vanilla recessed 18x18 slot wells.
		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			drawSlotWell(graphics, slotX - 1, slotY - 1 + i * TypedEquipmentSlot.SLOT_STEP);
		}

		// Compact 4/4 active Armor Set Bonus pip indicator below the 4th slot.
		if (activeSet != null) {
			int bx = slotX - 1;
			int by = slotY - 1 + EquipmentSlots.COUNT * TypedEquipmentSlot.SLOT_STEP + 2;
			drawSetBonusBadge(graphics, bx, by, activeSet);
		}
	}

	private static void drawSlotWell(GuiGraphicsExtractor graphics, int sx, int sy) {
		graphics.fill(sx, sy, sx + 18, sy + 18, SLOT_FILL);
		graphics.fill(sx, sy, sx + 17, sy + 1, SLOT_SHADOW);
		graphics.fill(sx, sy, sx + 1, sy + 17, SLOT_SHADOW);
		graphics.fill(sx + 1, sy + 17, sx + 18, sy + 18, BEVEL_LIGHT);
		graphics.fill(sx + 17, sy + 1, sx + 18, sy + 18, BEVEL_LIGHT);
	}

	private static void drawSetBonusBadge(GuiGraphicsExtractor graphics, int bx, int by, ArmorSetBonuses.ArmorSet set) {
		// Recessed 18x10 dark pill well.
		graphics.fill(bx, by, bx + SET_BADGE_W, by + SET_BADGE_H, BADGE_BG);
		graphics.fill(bx, by, bx + SET_BADGE_W - 1, by + 1, SLOT_SHADOW);
		graphics.fill(bx, by, bx + 1, by + SET_BADGE_H - 1, SLOT_SHADOW);
		graphics.fill(bx + 1, by + SET_BADGE_H - 1, bx + SET_BADGE_W, by + SET_BADGE_H, BEVEL_LIGHT);
		graphics.fill(bx + SET_BADGE_W - 1, by + 1, bx + SET_BADGE_W, by + SET_BADGE_H, BEVEL_LIGHT);

		int base = setAccentColor(set);
		int r = Math.min(255, ((base >> 16) & 0xFF) + 55);
		int g = Math.min(255, ((base >> 8) & 0xFF) + 55);
		int b = Math.min(255, (base & 0xFF) + 55);
		int highlight = 0xFF000000 | (r << 16) | (g << 8) | b;

		// 4 crisp illuminated armor-piece pips representing the active 4/4 set bonus.
		for (int i = 0; i < 4; i++) {
			int px = bx + 2 + i * 4;
			graphics.fill(px, by + 3, px + 2, by + 4, highlight);
			graphics.fill(px, by + 4, px + 2, by + 7, base);
		}
	}

	private static int setAccentColor(ArmorSetBonuses.ArmorSet set) {
		return switch (set) {
			case BLOOM_STEEL -> 0xFFC0C6CE;
			case MAGMASTEEL -> 0xFFFF9A2E;
			case FROSTSTEEL -> 0xFF5CE1FF;
			case SOUL_STEEL -> 0xFF39C6B8;
			case VOIDSTEEL -> 0xFFC975FF;
			case STAR_STEEL -> 0xFFFFE55A;
			case MOON_CHEESE -> 0xFFF5C836;
			case QUAKESCALE -> 0xFFD99A3B;
			case EMBERSCALE -> 0xFFFF6E24;
			case GLACIERSCALE -> 0xFF7AD8FF;
			case STORMSCALE -> 0xFF5CE8FF;
		};
	}

	public static boolean isInsideSurvivalPanel(double mouseX, double mouseY, int leftPos, int topPos) {
		int h = panelHeight(activeSet() != null);
		return mouseX >= leftPos + SURVIVAL_PANEL_X
				&& mouseX < leftPos + SURVIVAL_PANEL_X + SURVIVAL_PANEL_W
				&& mouseY >= topPos + SURVIVAL_PANEL_Y
				&& mouseY < topPos + SURVIVAL_PANEL_Y + h;
	}

	public static boolean isInsideCreativePanel(double mouseX, double mouseY, int leftPos, int topPos) {
		int h = panelHeight(activeSet() != null);
		return mouseX >= leftPos + CREATIVE_PANEL_X
				&& mouseX < leftPos + CREATIVE_PANEL_X + CREATIVE_PANEL_W
				&& mouseY >= topPos + CREATIVE_PANEL_Y
				&& mouseY < topPos + CREATIVE_PANEL_Y + h;
	}

	/** Returns the equipment slot index (0..3) if {@code slot} is one of our 4 accessory slots (or its Creative wrapper), else -1. */
	public static int accessoryIndexOf(Slot slot) {
		if (slot instanceof TypedEquipmentSlot typed) {
			return typed.equipmentIndex();
		}
		if (slot != null && slot.container instanceof EquipmentSlots.EquipmentContainer) {
			int idx = slot.getContainerSlot();
			if (idx >= TypedEquipmentSlot.INVENTORY_MENU_START && idx < TypedEquipmentSlot.INVENTORY_MENU_END) {
				return idx - TypedEquipmentSlot.INVENTORY_MENU_START;
			}
			if (idx >= 0 && idx < EquipmentSlots.COUNT) {
				return idx;
			}
		}
		return -1;
	}

	/**
	 * Renders empty accessory slot hover tooltips or the active 4/4 Armor Set Bonus badge tooltip
	 * when the cursor is not carrying an item.
	 */
	public static void renderTooltips(GuiGraphicsExtractor graphics, Font font, Slot hoveredSlot,
			int leftPos, int topPos, int mouseX, int mouseY, boolean creative) {
		int equipIdx = accessoryIndexOf(hoveredSlot);
		if (equipIdx >= 0 && !hoveredSlot.hasItem()) {
			EquipmentSlotType type = EquipmentSlotType.forIndex(equipIdx);
			Component heading = slotTooltipHeading(equipIdx).copy().withStyle(type.chatColor());
			Component hint = Component.translatable("container.tomyen.equipment.empty_hint", type.displayName())
					.withStyle(ChatFormatting.GRAY);
			List<FormattedCharSequence> lines = new ArrayList<>();
			lines.add(heading.getVisualOrderText());
			lines.addAll(font.split(hint, 170));
			graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
			return;
		}

		ArmorSetBonuses.ArmorSet activeSet = activeSet();
		if (activeSet != null && hoveredSlot == null) {
			int slotX = creative ? CREATIVE_SLOT_X : SURVIVAL_SLOT_X;
			int slotY = creative ? CREATIVE_SLOT_Y : SURVIVAL_SLOT_Y;
			int bx = leftPos + slotX - 1;
			int by = topPos + slotY - 1 + EquipmentSlots.COUNT * TypedEquipmentSlot.SLOT_STEP + 2;
			if (mouseX >= bx && mouseX < bx + SET_BADGE_W && mouseY >= by && mouseY < by + SET_BADGE_H) {
				Component header = Component.translatable("container.tomyen.equipment.set_badge_tooltip",
						activeSet.bonusName()).withStyle(ChatFormatting.GREEN);
				Component desc = activeSet.bonusDescription().copy().withStyle(ChatFormatting.YELLOW);
				List<FormattedCharSequence> lines = new ArrayList<>();
				lines.add(header.getVisualOrderText());
				lines.addAll(font.split(desc, 180));
				graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
			}
		}
	}

	private static Component slotTooltipHeading(int equipIdx) {
		return switch (equipIdx) {
			case EquipmentSlots.NECKLACE -> Component.translatable("equipment.tomyen.slot_tooltip.necklace");
			case EquipmentSlots.RING_1 -> Component.translatable("equipment.tomyen.slot_tooltip.ring_1");
			case EquipmentSlots.RING_2 -> Component.translatable("equipment.tomyen.slot_tooltip.ring_2");
			default -> Component.translatable("equipment.tomyen.slot_tooltip.belt_cloak");
		};
	}
}
