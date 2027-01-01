package com.jheinz.tomyen.client.datacenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.datacenter.DataCenterNetworking;
import com.jheinz.tomyen.datacenter.TransmutationCosts;
import com.jheinz.tomyen.datacenter.TransmutationTableBlockEntity;
import com.jheinz.tomyen.datacenter.TransmutationTableMenu;

/**
 * Searchable alchemical catalog + live compute telemetry console for the AI Transmutation Table.
 */
public class TransmutationTableScreen extends AbstractContainerScreen<TransmutationTableMenu> {
	private static final int WIDTH = 362;
	private static final int HEIGHT = 224;

	private static final int GRID_X = 10;
	private static final int GRID_Y = 41;
	private static final int GRID_COLS = 8;
	private static final int GRID_ROWS = 9;
	private static final int CELL = 18;
	private static final int SCROLL_X = 158;
	private static final int SCROLL_Y = 41;
	private static final int SCROLL_W = 8;
	private static final int SCROLL_H = GRID_ROWS * CELL;

	private static final int BG = 0xFF0D141B;
	private static final int PANEL = 0xFF131D27;
	private static final int BORDER_CYAN = 0xFF2CC5D8;
	private static final int BORDER_GOLD = 0xFFD9A640;
	private static final int BORDER_RED = 0xFFFF4545;
	private static final int TEXT = 0xFFE6F3F8;
	private static final int DIM = 0xFF8AA1B0;
	private static final int CYAN = 0xFF42F0FF;
	private static final int GOLD = 0xFFFFCB4D;
	private static final int GREEN = 0xFF4CFF88;
	private static final int RED = 0xFFFF5555;

	private EditBox searchBox;
	private Button clearSearchBtn;
	private Button repeatBtn;
	private Button cancelBtn;
	private Button scanSampleBtn;

	private List<Item> filteredItems = List.of();
	private int scrollRow;
	private boolean draggingScroll;

	public TransmutationTableScreen(TransmutationTableMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();

		searchBox = new EditBox(font, leftPos + 10, topPos + 23, 142, 14, Component.literal("Search items"));
		searchBox.setMaxLength(48);
		searchBox.setHint(Component.literal("Search items...").withStyle(ChatFormatting.DARK_GRAY));
		searchBox.setResponder(this::rebuildFilter);
		addRenderableWidget(searchBox);

		clearSearchBtn = addRenderableWidget(Button.builder(Component.literal("x"), b -> {
			searchBox.setValue("");
			searchBox.setFocused(false);
			setFocused(null);
		}).bounds(leftPos + 154, topPos + 23, 14, 14).build());

		repeatBtn = addRenderableWidget(Button.builder(Component.literal("Repeat: ON"),
						b -> ClientPlayNetworking.send(new DataCenterNetworking.TransmutationToggleRepeat()))
				.bounds(leftPos + 194, topPos + 79, 76, 15).build());

		cancelBtn = addRenderableWidget(Button.builder(Component.literal("Cancel"),
						b -> ClientPlayNetworking.send(new DataCenterNetworking.TransmutationCancelJob()))
				.bounds(leftPos + 273, topPos + 79, 44, 15).build());

		scanSampleBtn = addRenderableWidget(Button.builder(Component.literal("Scan"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TransmutationTableMenu.BTN_SCAN_SAMPLE))
				.bounds(leftPos + 320, topPos + 79, 32, 15).build());

		rebuildFilter(searchBox.getValue());
		refreshButtons();
	}

	private void rebuildFilter(String rawQuery) {
		String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
		List<Item> all = TransmutationCosts.catalog();
		if (q.isEmpty()) {
			filteredItems = all;
		} else {
			List<Item> matches = new ArrayList<>();
			for (Item item : all) {
				Identifier id = BuiltInRegistries.ITEM.getKey(item);
				String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
				if (name.contains(q) || id.getPath().toLowerCase(Locale.ROOT).contains(q)
						|| id.getNamespace().toLowerCase(Locale.ROOT).contains(q)) {
					matches.add(item);
				}
			}
			filteredItems = matches;
		}
		scrollRow = 0;
	}

	private int maxScrollRow() {
		int totalRows = (filteredItems.size() + GRID_COLS - 1) / GRID_COLS;
		return Math.max(0, totalRows - GRID_ROWS);
	}

	private void refreshButtons() {
		if (repeatBtn != null) {
			repeatBtn.setMessage(Component.literal("Repeat: " + (menu.isAutoRepeat() ? "ON" : "OFF")));
		}
		if (cancelBtn != null) {
			cancelBtn.active = menu.targetItem() != null || menu.accumulatedFlopSec() > 0L;
		}
		if (scanSampleBtn != null) {
			scanSampleBtn.active = menu.getSlot(TransmutationTableBlockEntity.SLOT_SAMPLE).hasItem();
		}
		if (clearSearchBtn != null && searchBox != null) {
			clearSearchBtn.active = !searchBox.getValue().isEmpty();
		}
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshButtons();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (searchBox != null && searchBox.isFocused()) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				searchBox.setFocused(false);
				setFocused(null);
				return true;
			}
			if (searchBox.keyPressed(event)) {
				return true;
			}
			// Swallow inventory close key (E) while typing in the search bar
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();

		// Clicking outside searchBox blurs it
		if (searchBox != null && searchBox.isFocused()
				&& !(mx >= searchBox.getX() && mx < searchBox.getX() + searchBox.getWidth()
				&& my >= searchBox.getY() && my < searchBox.getY() + searchBox.getHeight())) {
			searchBox.setFocused(false);
			if (getFocused() == searchBox) {
				setFocused(null);
			}
		}

		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			// Scrollbar click
			int sx = leftPos + SCROLL_X;
			int sy = topPos + SCROLL_Y;
			if (mx >= sx && mx < sx + SCROLL_W && my >= sy && my < sy + SCROLL_H) {
				draggingScroll = true;
				updateScrollFromMouse(my);
				return true;
			}

			// Catalog grid item click
			Item clicked = hoveredCatalogItem(mx, my);
			if (clicked != null) {
				Identifier id = BuiltInRegistries.ITEM.getKey(clicked);
				ClientPlayNetworking.send(new DataCenterNetworking.TransmutationSelectTarget(id.toString()));
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15f));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (draggingScroll) {
			updateScrollFromMouse(event.y());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingScroll = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int max = maxScrollRow();
		if (max > 0 && mx >= leftPos + 6 && mx <= leftPos + 174 && my >= topPos + 38 && my <= topPos + HEIGHT - 6) {
			scrollRow = Mth.clamp(scrollRow + (scrollY < 0 ? 2 : -2), 0, max);
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	private void updateScrollFromMouse(double mouseY) {
		int max = maxScrollRow();
		if (max <= 0) {
			scrollRow = 0;
			return;
		}
		float frac = Mth.clamp((float) ((mouseY - (topPos + SCROLL_Y) - 10.0) / Math.max(1.0, SCROLL_H - 20.0)), 0.0f, 1.0f);
		scrollRow = Math.round(frac * max);
	}

	private Item hoveredCatalogItem(double mx, double my) {
		int gx = leftPos + GRID_X;
		int gy = topPos + GRID_Y;
		if (mx < gx || mx >= gx + GRID_COLS * CELL || my < gy || my >= gy + GRID_ROWS * CELL) {
			return null;
		}
		int col = (int) ((mx - gx) / CELL);
		int row = (int) ((my - gy) / CELL);
		int idx = (scrollRow + row) * GRID_COLS + col;
		return idx >= 0 && idx < filteredItems.size() ? filteredItems.get(idx) : null;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;

		boolean alert = menu.isOverheatRisk();
		graphics.fill(x, y, x + imageWidth, y + imageHeight, BG);
		graphics.outline(x, y, imageWidth, imageHeight, alert ? BORDER_RED : BORDER_CYAN);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 18, 0xFF14212C);
		graphics.fill(x + 1, y + 17, x + imageWidth - 1, y + 18, BORDER_GOLD);

		graphics.text(font, title, x + 8, y + 5, GOLD, true);

		String status;
		int statusColor;
		if (!menu.isAlchemyUnlocked()) {
			status = "LOCKED: RESEARCH AI ALCHEMY";
			statusColor = RED;
		} else if (!menu.isClusterOnline()) {
			status = "NO CLUSTER (32m)";
			statusColor = RED;
		} else if (alert) {
			status = "OVERHEAT " + menu.heat() + "C (25% GLITCH!)";
			statusColor = RED;
		} else if (menu.isOutputFull()) {
			status = "OUTPUT FULL";
			statusColor = GOLD;
		} else if (menu.isWorking()) {
			status = "TRANSMUTING";
			statusColor = CYAN;
		} else {
			status = "READY";
			statusColor = GREEN;
		}
		graphics.text(font, Component.literal(status), x + imageWidth - font.width(status) - 8, y + 5, statusColor, true);

		renderCatalogPanel(graphics, x, y, mouseX, mouseY);
		renderConsolePanel(graphics, x, y);
		renderInventorySlots(graphics, x, y);
	}

	private void renderCatalogPanel(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
		graphics.fill(x + 7, y + 21, x + 172, y + HEIGHT - 6, PANEL);
		graphics.outline(x + 7, y + 21, 165, HEIGHT - 27, 0xFF23394A);

		int max = maxScrollRow();
		scrollRow = Mth.clamp(scrollRow, 0, max);

		Item activeTarget = menu.targetItem();
		int gx = x + GRID_X;
		int gy = y + GRID_Y;
		int startIdx = scrollRow * GRID_COLS;

		for (int row = 0; row < GRID_ROWS; row++) {
			for (int col = 0; col < GRID_COLS; col++) {
				int idx = startIdx + row * GRID_COLS + col;
				int cx = gx + col * CELL;
				int cy = gy + row * CELL;
				boolean has = idx < filteredItems.size();
				Item item = has ? filteredItems.get(idx) : null;
				boolean selected = has && item == activeTarget;
				boolean hovered = has && mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL;

				int cellBg = selected ? 0xFF173D4A : hovered ? 0xFF1F3342 : 0xFF0E161E;
				graphics.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, cellBg);
				if (selected) {
					graphics.outline(cx, cy, CELL - 1, CELL - 1, GOLD);
				} else if (hovered) {
					graphics.outline(cx, cy, CELL - 1, CELL - 1, CYAN);
					graphics.requestCursor(CursorTypes.POINTING_HAND);
				}
				if (has) {
					graphics.item(new ItemStack(item), cx + 1, cy + 1);
				}
			}
		}

		if (filteredItems.isEmpty()) {
			Component empty = Component.literal("No matching items");
			graphics.text(font, empty, gx + (GRID_COLS * CELL - font.width(empty)) / 2, gy + 72, DIM, false);
		}

		// Scrollbar track + thumb
		int sx = x + SCROLL_X;
		int sy = y + SCROLL_Y;
		graphics.fill(sx, sy, sx + SCROLL_W, sy + SCROLL_H, 0xFF0A1117);
		graphics.outline(sx, sy, SCROLL_W, SCROLL_H, 0xFF284252);
		int thumbH = max == 0 ? SCROLL_H - 2 : Math.max(16, (SCROLL_H * GRID_ROWS) / (max + GRID_ROWS));
		int thumbY = max == 0 ? sy + 1 : sy + 1 + (int) (((float) scrollRow / max) * (SCROLL_H - thumbH - 2));
		graphics.fill(sx + 1, thumbY, sx + SCROLL_W - 1, thumbY + thumbH, draggingScroll ? GOLD : BORDER_CYAN);

		String countStr = filteredItems.size() + " items  |  Click to select";
		graphics.text(font, Component.literal(countStr), x + 10, y + HEIGHT - 15, DIM, false);
	}

	private void renderConsolePanel(GuiGraphicsExtractor graphics, int x, int y) {
		int px = x + 188;
		int py = y + 21;
		int pw = 168;

		// Top Active Job Card
		graphics.fill(px, py, px + pw, py + 78, PANEL);
		graphics.outline(px, py, pw, 78, BORDER_GOLD);

		Item target = menu.targetItem();
		int iconX = px + 6;
		int iconY = py + 6;
		graphics.fill(iconX - 1, iconY - 1, iconX + 17, iconY + 17, 0xFF0B1218);
		graphics.outline(iconX - 1, iconY - 1, 18, 18, target != null ? CYAN : 0xFF2E4352);

		int flops = menu.liveFlops();
		if (target != null) {
			ItemStack stack = new ItemStack(target);
			graphics.item(stack, iconX, iconY);

			String name = font.plainSubstrByWidth(stack.getHoverName().getString(), 132);
			graphics.text(font, Component.literal(name), iconX + 22, iconY, TEXT, false);

			long req = menu.effectiveRequiredFlopSec();
			String costTxt = TransmutationCosts.formatFlopHours(req) + (menu.hasMatchingSample() ? " (-25%)" : "");
			graphics.text(font, Component.literal(costTxt), iconX + 22, iconY + 10,
					menu.hasMatchingSample() ? GOLD : TransmutationCosts.tierColor(TransmutationCosts.costFlopSeconds(target)), false);

			long accum = Math.min(req, menu.accumulatedFlopSec());
			long rem = Math.max(0L, req - accum);
			double pct = req > 0L ? (accum * 100.0) / req : 0.0;

			String rateTxt = flops > 0 ? TransmutationCosts.formatFlops(flops) : "0 FLOPS";
			String etaTxt;
			if (!menu.isAlchemyUnlocked()) {
				etaTxt = "Locked";
			} else if (!menu.isClusterOnline() || flops <= 0) {
				etaTxt = "Offline";
			} else if (menu.isOutputFull()) {
				etaTxt = "Output Full";
			} else {
				long etaSec = (long) Math.ceil((double) rem / flops);
				etaTxt = "ETA " + TransmutationCosts.formatDuration(etaSec);
			}
			graphics.text(font, Component.literal(rateTxt), px + 6, py + 29, CYAN, false);
			graphics.text(font, Component.literal(etaTxt), px + pw - font.width(etaTxt) - 6, py + 29,
					menu.isWorking() ? GREEN : GOLD, false);

			// Progress bar
			int bx = px + 6;
			int by = py + 41;
			int bw = pw - 12;
			graphics.fill(bx, by, bx + bw, by + 10, 0xFF0A1219);
			graphics.outline(bx, by, bw, 10, 0xFF284759);
			int fillW = req > 0L ? (int) Math.min(bw - 2, ((bw - 2) * accum) / req) : 0;
			if (fillW > 0) {
				graphics.fill(bx + 1, by + 1, bx + 1 + fillW, by + 5, CYAN);
				graphics.fill(bx + 1, by + 5, bx + 1 + fillW, by + 9, 0xFF2496B0);
			}
			String pctStr = String.format(Locale.ROOT, "%.1f%%", pct);
			graphics.text(font, Component.literal(pctStr), bx + (bw - font.width(pctStr)) / 2, by + 1, TEXT, true);
		} else {
			graphics.text(font, Component.literal("No target selected"), iconX + 22, iconY + 1, DIM, false);
			graphics.text(font, Component.literal("Pick item or drop Sample"), iconX + 22, iconY + 11, 0xFF6B808E, false);
			String rateTxt = flops > 0 ? "Cluster: " + TransmutationCosts.formatFlops(flops) : "Cluster: OFFLINE";
			graphics.text(font, Component.literal(rateTxt), px + 6, py + 31, flops > 0 ? CYAN : RED, false);
			graphics.fill(px + 6, py + 42, px + pw - 6, py + 51, 0xFF0A1219);
			graphics.outline(px + 6, py + 42, pw - 12, 9, 0xFF233745);
		}

		// Middle Machine Slots Panel (Sample Scan + Output)
		int sy = y + 103;
		graphics.fill(px, sy, px + pw, sy + 28, PANEL);
		graphics.outline(px, sy, pw, 28, 0xFF23394A);

		drawSlot(graphics, x + TransmutationTableMenu.SLOT_SAMPLE_X, y + TransmutationTableMenu.SLOT_MACHINE_Y, BORDER_GOLD);
		graphics.text(font, Component.literal("Sample"), x + 220, sy + 5, GOLD, false);
		graphics.text(font, Component.literal("-25% cost"), x + 220, sy + 15, menu.hasMatchingSample() ? GREEN : DIM, false);

		drawSlot(graphics, x + TransmutationTableMenu.SLOT_OUTPUT_X, y + TransmutationTableMenu.SLOT_MACHINE_Y, BORDER_CYAN);
		graphics.text(font, Component.literal("Output"), x + 291, sy + 10, CYAN, false);
	}

	private void renderInventorySlots(GuiGraphicsExtractor graphics, int x, int y) {
		int invX = x + TransmutationTableMenu.PLAYER_INV_X;
		int invY = y + TransmutationTableMenu.PLAYER_INV_Y;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, invX + col * 18, invY + row * 18, 0xFF2B3E4D);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, invX + col * 18, invY + 58, 0xFF2B3E4D);
		}
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0A1118);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractTooltip(graphics, mouseX, mouseY);
		Item hovered = hoveredCatalogItem(mouseX, mouseY);
		if (hovered != null) {
			long baseCost = TransmutationCosts.costFlopSeconds(hovered);
			boolean sampleMatches = menu.getSlot(TransmutationTableBlockEntity.SLOT_SAMPLE).getItem().is(hovered);
			long effective = TransmutationCosts.effectiveCostFlopSeconds(hovered, sampleMatches);
			List<Component> lines = new ArrayList<>();
			lines.add(new ItemStack(hovered).getHoverName());
			lines.add(Component.literal("Tier: " + TransmutationCosts.tierLabel(baseCost))
					.withStyle(ChatFormatting.GOLD));
			lines.add(Component.literal("Cost: " + TransmutationCosts.formatFlopHours(effective)
					+ (sampleMatches ? " (-25% Sample)" : ""))
					.withStyle(ChatFormatting.AQUA));
			int flops = menu.liveFlops();
			if (flops > 0) {
				long secs = (long) Math.ceil((double) effective / flops);
				lines.add(Component.literal("Est. Time: " + TransmutationCosts.formatDuration(secs)
						+ " @ " + TransmutationCosts.formatFlops(flops))
						.withStyle(ChatFormatting.GREEN));
			} else {
				lines.add(Component.literal("Link an online cluster within 32m").withStyle(ChatFormatting.RED));
			}
			lines.add(Component.literal("Click to transmute").withStyle(ChatFormatting.DARK_GRAY));
			graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
