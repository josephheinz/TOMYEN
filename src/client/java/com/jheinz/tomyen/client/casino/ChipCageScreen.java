package com.jheinz.tomyen.client.casino;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.casino.ChipCageMenu;
import com.jheinz.tomyen.casino.DiegeticTableBlockEntity;

/**
 * Vegas Mahogany & Emerald Cashier Cage Exchange GUI:
 * 15 deposit slots for Emeralds / Emerald Blocks / Chips + x1/x10/MAX denomination picker ($1–$5,000) + 1:1 Cash Out!
 */
public class ChipCageScreen extends AbstractContainerScreen<ChipCageMenu> {
	private static final int WIDTH = 242;
	private static final int HEIGHT = 208;

	private static final String[] DENOM_LABELS = {"$1", "$5", "$25", "$100", "$500", "$1,000", "$5,000"};
	private static final int[] DENOM_SWATCH = {
			0xFFF2F4F8, 0xFFDF3232, 0xFF1EB854, 0xFF282B3A, 0xFF8C38D8, 0xFFF0B828, 0xFF28D4E6
	};

	private int mode = 0; // 0 = x1, 1 = x10, 2 = MAX
	private Button mode1Btn;
	private Button mode10Btn;
	private Button modeMaxBtn;
	private final Button[] denomBtns = new Button[DiegeticTableBlockEntity.DENOM_COUNT];
	private Button cashOutBtn;

	public ChipCageScreen(ChipCageMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		int rx = leftPos + 110;
		int ry = topPos + 24;

		// Multiplier selector: x1 / x10 / MAX
		mode1Btn = addRenderableWidget(Button.builder(Component.literal("x1"), b -> setMode(0))
				.bounds(rx, ry, 38, 14).build());
		mode10Btn = addRenderableWidget(Button.builder(Component.literal("x10"), b -> setMode(1))
				.bounds(rx + 41, ry, 38, 14).build());
		modeMaxBtn = addRenderableWidget(Button.builder(Component.literal("MAX"), b -> setMode(2))
				.bounds(rx + 82, ry, 38, 14).build());

		// 7 Chip Denomination buttons ($1, $5, $25, $100, $500, $1,000, $5,000)
		int gy = ry + 18;
		for (int i = 0; i < DiegeticTableBlockEntity.DENOM_COUNT; i++) {
			final int idx = i;
			int bx;
			int by;
			int bw;
			if (i < 6) {
				bx = rx + (i % 2) * 62;
				by = gy + (i / 2) * 18;
				bw = 58;
			} else {
				// Full-width $5,000 High-Roller button
				bx = rx;
				by = gy + 3 * 18;
				bw = 120;
			}
			denomBtns[i] = addRenderableWidget(Button.builder(Component.literal(DENOM_LABELS[i]), b -> buyDenom(idx))
					.bounds(bx, by, bw, 16).build());
		}

		// Cash out deposit tray -> Emeralds 1:1
		cashOutBtn = addRenderableWidget(Button.builder(Component.literal("Cash Out Emeralds"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChipCageMenu.BTN_CASH_OUT))
				.bounds(leftPos + 11, topPos + 92, 92, 18).build());

		refreshButtons();
	}

	private void setMode(int newMode) {
		this.mode = newMode;
		refreshButtons();
	}

	private void buyDenom(int denomIdx) {
		int base = switch (mode) {
			case 1 -> ChipCageMenu.BTN_BUY_X10_BASE;
			case 2 -> ChipCageMenu.BTN_BUY_MAX_BASE;
			default -> ChipCageMenu.BTN_BUY_X1_BASE;
		};
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, base + denomIdx);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshButtons();
	}

	private void refreshButtons() {
		int credit = menu.creditValue();
		if (mode1Btn != null) mode1Btn.active = mode != 0;
		if (mode10Btn != null) mode10Btn.active = mode != 1;
		if (modeMaxBtn != null) modeMaxBtn.active = mode != 2;
		for (int i = 0; i < DiegeticTableBlockEntity.DENOM_COUNT; i++) {
			if (denomBtns[i] != null) {
				denomBtns[i].active = credit >= DiegeticTableBlockEntity.DENOM_VALUES[i];
			}
		}
		if (cashOutBtn != null) {
			cashOutBtn.active = credit > 0;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		// Mahogany outer frame + gilded brass border + emerald felt header
		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF24130D);
		graphics.outline(x, y, imageWidth, imageHeight, 0xFFD9AE48);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 18, 0xFF10482A);
		graphics.fill(x + 1, y + 18, x + imageWidth - 1, y + 19, 0xFFD9AE48);

		// Title + live Credit display
		graphics.text(font, title, x + 8, y + 5, 0xFFFFD84D, true);
		String creditTxt = "CREDIT: $" + String.format("%,d", menu.creditValue());
		int cw = font.width(creditTxt);
		graphics.text(font, Component.literal(creditTxt), x + imageWidth - cw - 8, y + 5, 0xFF4CFF88, true);

		// Left panel label
		graphics.text(font, Component.literal("Deposit (15 Slots)"), x + 12, y + 22, 0xFFE8D8B0, false);

		// 15 Deposit slot boxes (3x5 emerald-trimmed wells)
		for (int row = 0; row < ChipCageMenu.DEPOSIT_ROWS; row++) {
			for (int col = 0; col < ChipCageMenu.DEPOSIT_COLS; col++) {
				drawSlotBox(graphics, x + ChipCageMenu.DEPOSIT_X + col * 18, y + ChipCageMenu.DEPOSIT_Y + row * 18, 0xFF2FA866);
			}
		}

		// Right panel subtle backdrop behind denomination picker
		graphics.fill(x + 106, y + 21, x + imageWidth - 7, y + 114, 0xFF180E0A);
		graphics.outline(x + 106, y + 21, imageWidth - 113, 93, 0xFF6B4A24);

		// Divider & Player inventory slots
		graphics.fill(x + 8, y + 118, x + imageWidth - 8, y + 119, 0xFF5A3622);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlotBox(graphics, x + ChipCageMenu.INV_X + col * 18, y + ChipCageMenu.INV_Y + row * 18, 0xFF5A3E2A);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlotBox(graphics, x + ChipCageMenu.INV_X + col * 18, y + ChipCageMenu.INV_Y + 58, 0xFF6B4A2A);
		}
	}

	private static void drawSlotBox(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF100A08);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (int i = 0; i < DiegeticTableBlockEntity.DENOM_COUNT; i++) {
			Button b = denomBtns[i];
			if (b != null) {
				int sx = b.getX() - leftPos + 3;
				int sy = b.getY() - topPos + 4;
				graphics.fill(sx, sy, sx + 4, sy + b.getHeight() - 8, DENOM_SWATCH[i]);
			}
		}
	}
}
