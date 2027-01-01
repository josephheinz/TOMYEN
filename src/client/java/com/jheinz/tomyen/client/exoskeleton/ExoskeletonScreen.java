package com.jheinz.tomyen.client.exoskeleton;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.exoskeleton.ExoModuleItem;
import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.exoskeleton.ExoskeletonItem;
import com.jheinz.tomyen.exoskeleton.ExoskeletonMenu;

/**
 * 224x222 riveted dark-gunmetal &amp; amber 2-column industrial bay for the Exoskeleton (up to 10 sockets:
 * 2 columns of 5 rows, never overflowing vertically). Unexpanded slots appear as locked aux bays.
 */
public class ExoskeletonScreen extends AbstractContainerScreen<ExoskeletonMenu> {
	private static final int WIDTH = ExoskeletonMenu.WIDTH;
	private static final int HEIGHT = ExoskeletonMenu.HEIGHT;

	// Industrial gunmetal & amber palette (warm brass-gold accent on Mk II).
	private static final int PANEL_TOP = 0xF41E2329;
	private static final int PANEL_BOTTOM = 0xF413161B;
	private static final int HEADER_BG = 0xFF171B20;
	private static final int BORDER_OUTER = 0xFF0A0C0F;
	private static final int BORDER_INNER = 0xFF5A636E;
	private static final int RIVET_DARK = 0xFF0E1114;
	private static final int RIVET_LIGHT = 0xFF838D99;
	private static final int CARD_BG = 0xD8161A1F;
	private static final int CARD_LOCKED_BG = 0xA0101317;
	private static final int CARD_BORDER = 0xFF39404A;
	private static final int CARD_LOCKED_BORDER = 0xFF262B32;
	private static final int SLOT_BG = 0xFF0D1014;
	private static final int SLOT_BORDER = 0xFF454D57;
	private static final int TEXT = 0xFFE8ECF0;
	private static final int DIM = 0xFF8E97A3;
	private static final int DARK = 0xFF535B66;
	private static final int LOCKED_TEXT = 0xFF3F4650;
	private static final int AMBER = 0xFFE89B25;
	private static final int MK2_BRASS = 0xFFFFC845;

	private static final int CARD_WIDTH = 102;
	private static final int CARD_HEIGHT = 18;
	private static final int LABEL_OFFSET_X = 21;
	private static final int LABEL_WIDTH = CARD_WIDTH - LABEL_OFFSET_X - 4;

	private static final Component EMPTY_SOCKET = Component.translatable("container.tomyen.exoskeleton.empty_socket");
	private static final Component LOCKED_SOCKET = Component.translatable("container.tomyen.exoskeleton.locked_socket");

	public ExoskeletonScreen(ExoskeletonMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	private int accent() {
		return menu.isMk2() ? MK2_BRASS : AMBER;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x0 = leftPos, y0 = topPos, x1 = x0 + imageWidth, y1 = y0 + imageHeight;
		int accent = accent();

		// Gunmetal chassis panel + beveled steel frame.
		graphics.fillGradient(x0, y0, x1, y1, PANEL_TOP, PANEL_BOTTOM);
		graphics.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 20, HEADER_BG);
		graphics.outline(x0 - 1, y0 - 1, imageWidth + 2, imageHeight + 2, BORDER_OUTER);
		graphics.outline(x0, y0, imageWidth, imageHeight, BORDER_INNER);

		// Subtle horizontal plating seams.
		graphics.horizontalLine(x0 + 4, x1 - 5, y0 + 20, accent);
		graphics.horizontalLine(x0 + 4, x1 - 5, y0 + 21, 0xFF0B0D10);
		graphics.horizontalLine(x0 + 6, x1 - 7, y0 + 127, 0xFF2D333C);
		graphics.horizontalLine(x0 + 6, x1 - 7, y0 + 128, 0xFF0C0E11);

		// Industrial corner brackets & metallic rivets.
		drawCornerBrackets(graphics, x0, y0, x1, y1, accent);
		drawRivet(graphics, x0 + 4, y0 + 4);
		drawRivet(graphics, x1 - 6, y0 + 4);
		drawRivet(graphics, x0 + 4, y1 - 6);
		drawRivet(graphics, x1 - 6, y1 - 6);

		// 2-column bay (10 positions: active sockets + locked aux rail bays).
		int activeCount = menu.socketCount();
		for (int i = 0; i < ExoSockets.MAX_COUNT; i++) {
			int sx = x0 + ExoskeletonMenu.socketX(i);
			int sy = y0 + ExoskeletonMenu.socketY(i);
			int cardX = sx - 3;
			int cardY = sy - 1;
			boolean unlocked = i < activeCount;

			if (!unlocked) {
				graphics.fill(cardX, cardY, cardX + CARD_WIDTH, cardY + CARD_HEIGHT, CARD_LOCKED_BG);
				graphics.outline(cardX, cardY, CARD_WIDTH, CARD_HEIGHT, CARD_LOCKED_BORDER);
				// Recessed blank socket plate.
				graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0B0D10);
				graphics.outline(sx - 1, sy - 1, 18, 18, CARD_LOCKED_BORDER);
				continue;
			}

			ItemStack stack = menu.slots.get(i).getItem();
			int stripColor = stack.getItem() instanceof ExoModuleItem mod
					? 0xFF000000 | mod.module().color()
					: stack.isEmpty() ? 0xFF3E454F : accent;

			graphics.fill(cardX, cardY, cardX + CARD_WIDTH, cardY + CARD_HEIGHT, CARD_BG);
			graphics.outline(cardX, cardY, CARD_WIDTH, CARD_HEIGHT, CARD_BORDER);
			// Status bar along card's left edge.
			graphics.fill(cardX, cardY, cardX + 2, cardY + CARD_HEIGHT, stripColor);
			// Slot recess.
			graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, SLOT_BG);
			graphics.outline(sx - 1, sy - 1, 18, 18, stack.isEmpty() ? accent : stripColor);
		}

		// Player inventory slots (centered).
		for (int i = activeCount; i < menu.slots.size(); i++) {
			Slot slot = menu.slots.get(i);
			int sx = x0 + slot.x - 1, sy = y0 + slot.y - 1;
			graphics.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
			graphics.outline(sx, sy, 18, 18, menu.isDeviceSlot(slot) ? accent : SLOT_BORDER);
		}
	}

	private static void drawCornerBrackets(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		int len = 9;
		graphics.fill(x0, y0, x0 + len, y0 + 1, color);
		graphics.fill(x0, y0, x0 + 1, y0 + len, color);
		graphics.fill(x1 - len, y0, x1, y0 + 1, color);
		graphics.fill(x1 - 1, y0, x1, y0 + len, color);
		graphics.fill(x0, y1 - 1, x0 + len, y1, color);
		graphics.fill(x0, y1 - len, x0 + 1, y1, color);
		graphics.fill(x1 - len, y1 - 1, x1, y1, color);
		graphics.fill(x1 - 1, y1 - len, x1, y1, color);
	}

	private static void drawRivet(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.fill(x, y, x + 2, y + 2, RIVET_DARK);
		graphics.fill(x, y, x + 1, y + 1, RIVET_LIGHT);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int accent = accent();
		// Header: Suit tier title on left, Sockets X/Y counter on right.
		graphics.text(font, title, 10, 7, menu.isMk2() ? MK2_BRASS : TEXT, false);
		Component countText = Component.translatable("item.tomyen.exoskeleton.sockets",
				menu.filledSockets(), menu.socketCount());
		graphics.text(font, countText, imageWidth - 10 - font.width(countText), 7, accent, false);

		int activeCount = menu.socketCount();
		for (int i = 0; i < ExoSockets.MAX_COUNT; i++) {
			int labelX = ExoskeletonMenu.socketX(i) + LABEL_OFFSET_X;
			int y = ExoskeletonMenu.socketY(i);
			if (i >= activeCount) {
				graphics.text(font, (i + 1) + " · AUX", labelX, y, LOCKED_TEXT, false);
				graphics.text(font, Component.translatable("container.tomyen.exoskeleton.locked"), labelX, y + 8, LOCKED_TEXT, false);
				continue;
			}
			ItemStack stack = menu.slots.get(i).getItem();
			if (stack.isEmpty()) {
				graphics.text(font, (i + 1) + " · OPEN", labelX, y, DIM, false);
				graphics.text(font, Component.translatable("container.tomyen.exoskeleton.empty"), labelX, y + 8, DARK, false);
				continue;
			}
			String badge = (i + 1) + " · " + ExoskeletonItem.compactSocketKind(stack);
			graphics.text(font, badge, labelX, y, DIM, false);
			int nameColor = stack.getItem() instanceof ExoModuleItem module ? 0xFF000000 | module.module().color() : TEXT;
			graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(stack.getHoverName(), LABEL_WIDTH)),
					labelX, y + 8, nameColor, false);
		}

		graphics.text(font, playerInventoryTitle, ExoskeletonMenu.INVENTORY_X, ExoskeletonMenu.INVENTORY_Y - 10, DIM, false);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractTooltip(graphics, mouseX, mouseY);
		int activeCount = menu.socketCount();
		if (hoveredSlot != null && hoveredSlot.index < activeCount && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
			graphics.setTooltipForNextFrame(font, font.split(EMPTY_SOCKET, 185), mouseX, mouseY);
			return;
		}
		if (menu.getCarried().isEmpty()) {
			for (int i = activeCount; i < ExoSockets.MAX_COUNT; i++) {
				int cardX = ExoskeletonMenu.socketX(i) - 3;
				int cardY = ExoskeletonMenu.socketY(i) - 1;
				if (isHovering(cardX, cardY, CARD_WIDTH, CARD_HEIGHT, mouseX, mouseY)) {
					graphics.setTooltipForNextFrame(font, font.split(LOCKED_SOCKET, 180), mouseX, mouseY);
					return;
				}
			}
		}
	}
}
