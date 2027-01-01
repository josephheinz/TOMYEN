package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.datacenter.GearReforge;
import com.jheinz.tomyen.datacenter.GearReforge.GearCategory;
import com.jheinz.tomyen.datacenter.GearReforge.ReforgeRarity;
import com.jheinz.tomyen.datacenter.GearReforge.ReforgeType;
import com.jheinz.tomyen.datacenter.ReforgeAnvilBlockEntity;
import com.jheinz.tomyen.datacenter.ReforgeAnvilMenu;
import com.jheinz.tomyen.datacenter.TransmutationCosts;

/**
 * Procedural dark-slate & antique-gold Neural Reforge Anvil console:
 * Reforge / Apply Stone, Deep Calibrate (to 100% PERFECT), and Compute Rarity Ascension (up to DIVINE).
 */
public class ReforgeAnvilScreen extends AbstractContainerScreen<ReforgeAnvilMenu> {
	private static final int WIDTH = 236;
	private static final int HEIGHT = 206;

	private static final int BG = 0xFF0E141C;
	private static final int PANEL = 0xFF151F2A;
	private static final int CYAN = 0xFF42F0FF;
	private static final int GOLD = 0xFFFFCA4D;
	private static final int GREEN = 0xFF4CFF88;
	private static final int PURPLE = 0xFFC57BFF;
	private static final int RED = 0xFFFF5555;
	private static final int TEXT = 0xFFE8F4F8;
	private static final int DIM = 0xFF8AA2B2;

	private Button reforgeBtn;
	private Button calibrateBtn;
	private Button ascendBtn;
	private Button cancelBtn;

	public ReforgeAnvilScreen(ReforgeAnvilMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		int by = topPos + 97;
		reforgeBtn = addRenderableWidget(Button.builder(Component.literal("Reforge"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ReforgeAnvilMenu.BTN_REFORGE))
				.bounds(leftPos + 10, by, 70, 17).build());
		calibrateBtn = addRenderableWidget(Button.builder(Component.literal("Calibrate"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ReforgeAnvilMenu.BTN_CALIBRATE))
				.bounds(leftPos + 83, by, 68, 17).build());
		ascendBtn = addRenderableWidget(Button.builder(Component.literal("Ascend"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ReforgeAnvilMenu.BTN_ASCEND))
				.bounds(leftPos + 154, by, 72, 17).build());
		cancelBtn = addRenderableWidget(Button.builder(Component.literal("Cancel"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ReforgeAnvilMenu.BTN_CANCEL))
				.bounds(leftPos + 178, topPos + 74, 46, 15).build());
		refreshButtons();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshButtons();
	}

	private void refreshButtons() {
		ItemStack gear = menu.getSlot(ReforgeAnvilBlockEntity.SLOT_GEAR).getItem();
		ItemStack stone = menu.getSlot(ReforgeAnvilBlockEntity.SLOT_STONE).getItem();
		GearCategory cat = GearReforge.categoryOf(gear);
		GearReforge current = GearReforge.of(gear);
		ReforgeType stoneType = ReforgeType.forStone(stone);
		boolean creative = minecraft != null && minecraft.player != null && minecraft.player.hasInfiniteMaterials();
		boolean canPay = creative || (menu.isClusterOnline() && menu.liveFlops() > 0);
		boolean busy = menu.isWorking();

		if (reforgeBtn != null) {
			if (stoneType != null) {
				reforgeBtn.setMessage(Component.literal("Apply Stone"));
				reforgeBtn.active = !busy && canPay && cat != null && stoneType.supports(cat);
			} else {
				reforgeBtn.setMessage(Component.literal("Reforge"));
				reforgeBtn.active = !busy && canPay && cat != null;
			}
		}
		if (calibrateBtn != null) {
			calibrateBtn.active = !busy && canPay && current != null && current.quality() < 100;
		}
		if (ascendBtn != null) {
			boolean canAscend = current != null && current.rarity().next() != null;
			ascendBtn.setMessage(Component.literal(canAscend ? "-> " + current.rarity().next().label() : "MAX TIER"));
			ascendBtn.active = !busy && canPay && canAscend;
		}
		if (cancelBtn != null) {
			cancelBtn.visible = busy;
			cancelBtn.active = busy;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, BG);
		graphics.outline(x, y, imageWidth, imageHeight, menu.isWorking() ? GOLD : CYAN);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 17, 0xFF15232E);
		graphics.fill(x + 1, y + 16, x + imageWidth - 1, y + 17, GOLD);

		graphics.text(font, title, x + 8, y + 5, GOLD, true);
		String netTxt = menu.isClusterOnline()
				? TransmutationCosts.formatFlops(menu.liveFlops()) + " | T" + menu.aiTier()
				: "NO CLUSTER (32m)";
		graphics.text(font, Component.literal(netTxt), x + imageWidth - font.width(netTxt) - 8, y + 5,
				menu.isClusterOnline() ? CYAN : RED, true);

		// Left Slot Box (Gear + Stone)
		graphics.fill(x + 10, y + 21, x + 90, y + 66, PANEL);
		graphics.outline(x + 10, y + 21, 80, 45, 0xFF284254);
		drawSlot(graphics, x + ReforgeAnvilMenu.GEAR_X, y + ReforgeAnvilMenu.SLOT_Y, CYAN);
		drawSlot(graphics, x + ReforgeAnvilMenu.STONE_X, y + ReforgeAnvilMenu.SLOT_Y, GOLD);
		graphics.text(font, Component.literal("Gear"), x + ReforgeAnvilMenu.GEAR_X - 2, y + 51, CYAN, false);
		graphics.text(font, Component.literal("Stone"), x + ReforgeAnvilMenu.STONE_X - 4, y + 51, GOLD, false);

		// Right Telemetry Card (Current Reforge & Compute Costs)
		int rx = x + 95;
		int ry = y + 21;
		int rw = 131;
		graphics.fill(rx, ry, rx + rw, ry + 45, PANEL);
		graphics.outline(rx, ry, rw, 45, 0xFF284254);

		ItemStack gear = menu.getSlot(ReforgeAnvilBlockEntity.SLOT_GEAR).getItem();
		ItemStack stone = menu.getSlot(ReforgeAnvilBlockEntity.SLOT_STONE).getItem();
		GearCategory cat = GearReforge.categoryOf(gear);
		GearReforge current = GearReforge.of(gear);
		ReforgeType stoneType = ReforgeType.forStone(stone);

		if (cat == null) {
			graphics.text(font, Component.literal("Slot any Gear"), rx + 6, ry + 6, TEXT, false);
			graphics.text(font, Component.literal("Guns, Weapons, Armor,"), rx + 6, ry + 18, DIM, false);
			graphics.text(font, Component.literal("Drills & Accessories"), rx + 6, ry + 29, DIM, false);
		} else {
			String line1;
			int col1;
			if (current != null) {
				line1 = current.type().displayName() + " (" + current.quality() + "%)";
				col1 = rarityArgb(current.rarity());
			} else {
				line1 = "Unreforged " + GearReforge.categoryLabel(gear);
				col1 = DIM;
			}
			graphics.text(font, Component.literal(font.plainSubstrByWidth(line1, rw - 10)), rx + 5, ry + 5, col1, false);

			ReforgeRarity r = current != null ? current.rarity() : ReforgeRarity.baseFor(gear);
			String line2;
			int col2;
			if (stoneType != null) {
				line2 = stoneType.supports(cat)
						? "Stone: " + stoneType.displayName() + " (" + formatCost(stoneType.stoneComputeCost()) + ")"
						: "Stone incompatible!";
				col2 = stoneType.supports(cat) ? GOLD : RED;
			} else {
				line2 = "Roll: " + formatCost(GearReforge.standardReforgeCost(r));
				col2 = CYAN;
			}
			graphics.text(font, Component.literal(font.plainSubstrByWidth(line2, rw - 10)), rx + 5, ry + 18, col2, false);

			String line3;
			int col3;
			if (current == null) {
				line3 = "Rarity: " + r.label();
				col3 = DIM;
			} else if (current.rarity().next() != null) {
				line3 = "Ascend: " + formatCost(current.rarity().ascendFlopSec());
				col3 = PURPLE;
			} else {
				line3 = "MAX DIVINE RARITY!";
				col3 = CYAN;
			}
			graphics.text(font, Component.literal(font.plainSubstrByWidth(line3, rw - 10)), rx + 5, ry + 31, col3, false);
		}

		// Middle Compute Channel Bar (y = 70..92)
		int bx = x + 10;
		int by = y + 71;
		int bw = menu.isWorking() ? 164 : 216;
		graphics.fill(bx, by, bx + bw, by + 20, PANEL);
		graphics.outline(bx, by, bw, 20, menu.isWorking() ? GOLD : 0xFF284254);

		if (menu.isWorking() && menu.requiredFlopSec() > 0L) {
			long acc = Math.min(menu.requiredFlopSec(), menu.accumulatedFlopSec());
			long req = menu.requiredFlopSec();
			int fill = (int) Math.min(bw - 4, ((bw - 4) * acc) / req);
			if (fill > 0) {
				graphics.fill(bx + 2, by + 2, bx + 2 + fill, by + 11, CYAN);
				graphics.fill(bx + 2, by + 11, bx + 2 + fill, by + 18, 0xFF2292A8);
			}
			double pct = (acc * 100.0) / req;
			int flops = menu.liveFlops();
			String eta = flops > 0 ? "ETA " + TransmutationCosts.formatDuration((long) Math.ceil((double) (req - acc) / flops)) : "OFFLINE";
			String prog = String.format(Locale.ROOT, "%.1f%%  %s", pct, eta);
			graphics.text(font, Component.literal(font.plainSubstrByWidth(prog, bw - 8)),
					bx + (bw - font.width(prog)) / 2, by + 6, TEXT, true);
		} else {
			String ready = menu.isClusterOnline()
					? "Higher AI Tier & FLOPS boost rare rolls & Calibration %"
					: "Link to an active Cluster Terminal within 32 blocks";
			graphics.text(font, Component.literal(font.plainSubstrByWidth(ready, bw - 10)),
					bx + 6, by + 6, menu.isClusterOnline() ? DIM : RED, false);
		}

		// Player inventory
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + ReforgeAnvilMenu.INV_X + col * 18,
						y + ReforgeAnvilMenu.INV_Y + row * 18, 0xFF2B3E4D);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + ReforgeAnvilMenu.INV_X + col * 18,
					y + ReforgeAnvilMenu.INV_Y + 58, 0xFF2B3E4D);
		}
	}

	private static int rarityArgb(ReforgeRarity rarity) {
		return switch (rarity) {
			case COMMON -> 0xFFFFFFFF;
			case UNCOMMON -> 0xFF55FF55;
			case RARE -> 0xFF5555FF;
			case EPIC -> 0xFFAA00FF;
			case LEGENDARY -> 0xFFFFAA00;
			case MYTHIC -> 0xFFFF55FF;
			case DIVINE -> 0xFF55FFFF;
		};
	}

	private static String formatCost(long flopSec) {
		if (flopSec >= 36_000L) {
			return TransmutationCosts.formatFlopHours(flopSec);
		}
		if (flopSec >= 1_000L) {
			return String.format(Locale.ROOT, "%.1fk FLOP·s", flopSec / 1000.0);
		}
		return flopSec + " FLOP·s";
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A1118);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
