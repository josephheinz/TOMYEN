package com.jheinz.tomyen.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.ModNetworking;
import com.jheinz.tomyen.blueprint.Blueprints;
import com.jheinz.tomyen.client.scrapbench.BenchGui;
import com.jheinz.tomyen.foundry.FoundryRecipe;
import com.jheinz.tomyen.foundry.FoundryRecipes;
import com.jheinz.tomyen.industry.RefineryRecipe;
import com.jheinz.tomyen.industry.RefineryRecipes;
import com.jheinz.tomyen.station.StationRecipe;
import com.jheinz.tomyen.station.StationRecipes;

/**
 * Reusable Minecraft-native-styled Recipe Book drawer for TOMYEN's custom workbenches
 * (Weapon Station, Foundry, Refinery, Fusion Reactor, Centrifuge, Bloomery).
 *
 * <p>Features the vanilla green Recipe Book toggle button, live search bar, "Showing Craftable" filter,
 * paginated 5×4 recipe grid using vanilla recipe-book sprites, rich ingredient/temperature/fuel tooltips,
 * ghost ingredient previews in empty input slots, and one-click (or Shift-click stack) auto-fill!
 */
public final class WorkbenchRecipeBook {
	public static final int PANEL_W = 147;
	public static final int PANEL_H = 166;
	public static final int PANEL_GAP = 4;
	public static final int SHIFT_RIGHT = 77;
	private static final int BTN_W = 20;
	private static final int BTN_H = 18;
	private static final int COLS = 5;
	private static final int ROWS = 4;
	private static final int PER_PAGE = COLS * ROWS;
	private static final int CELL = 25;

	private static final Identifier BOOK_BTN = Identifier.withDefaultNamespace("recipe_book/button");
	private static final Identifier BOOK_BTN_HL = Identifier.withDefaultNamespace("recipe_book/button_highlighted");
	private static final Identifier FILTER_ON = Identifier.withDefaultNamespace("recipe_book/filter_enabled");
	private static final Identifier FILTER_ON_HL = Identifier.withDefaultNamespace("recipe_book/filter_enabled_highlighted");
	private static final Identifier FILTER_OFF = Identifier.withDefaultNamespace("recipe_book/filter_disabled");
	private static final Identifier FILTER_OFF_HL = Identifier.withDefaultNamespace("recipe_book/filter_disabled_highlighted");
	private static final Identifier SLOT_OK = Identifier.withDefaultNamespace("recipe_book/slot_craftable");
	private static final Identifier SLOT_NO = Identifier.withDefaultNamespace("recipe_book/slot_uncraftable");
	private static final Identifier PAGE_PREV = Identifier.withDefaultNamespace("recipe_book/page_backward");
	private static final Identifier PAGE_PREV_HL = Identifier.withDefaultNamespace("recipe_book/page_backward_highlighted");
	private static final Identifier PAGE_NEXT = Identifier.withDefaultNamespace("recipe_book/page_forward");
	private static final Identifier PAGE_NEXT_HL = Identifier.withDefaultNamespace("recipe_book/page_forward_highlighted");

	/** Remembered across bench opens within the session, just like vanilla's recipe book. */
	private static boolean openState = false;

	public record Ingredient(Item item, int count) {
	}

	public record Entry(
			ItemStack result,
			List<Ingredient> inputs,
			@Nullable Identifier blueprint,
			List<Component> extraNotes) {
	}

	private final List<Entry> allEntries;
	private final int buttonRelX;
	private final int buttonRelY;
	private final int inputSlotCount;

	private boolean open = openState;
	private boolean craftableOnly = false;
	private boolean searchFocused = false;
	private String query = "";
	private int page = 0;
	private @Nullable Entry selectedGhost = null;

	public WorkbenchRecipeBook(List<Entry> entries, int buttonRelX, int buttonRelY, int inputSlotCount) {
		this.allEntries = entries;
		this.buttonRelX = buttonRelX;
		this.buttonRelY = buttonRelY;
		this.inputSlotCount = inputSlotCount;
	}

	public boolean isOpen() {
		return open;
	}

	/** Computes the workbench's {@code leftPos}, shifted right when the Recipe Book is open (if screen is wide enough). */
	public int updateScreenLeftPos(int screenWidth, int imageWidth) {
		if (open && screenWidth >= imageWidth + PANEL_W + PANEL_GAP + 8) {
			return (screenWidth - imageWidth) / 2 + SHIFT_RIGHT;
		}
		return (screenWidth - imageWidth) / 2;
	}

	private int panelX(int leftPos) {
		return leftPos - PANEL_W - PANEL_GAP;
	}

	private int panelY(int topPos) {
		return topPos;
	}

	private int btnX(int leftPos) {
		return leftPos + buttonRelX;
	}

	private int btnY(int topPos) {
		return topPos + buttonRelY;
	}

	private List<Entry> visibleEntries(Player player, AbstractContainerMenu menu) {
		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<Entry> list = new ArrayList<>();
		for (Entry entry : allEntries) {
			if (craftableOnly && (!isUnlocked(player, entry) || !isAffordable(player, menu, entry))) {
				continue;
			}
			if (!needle.isEmpty() && !matchesQuery(entry, needle)) {
				continue;
			}
			list.add(entry);
		}
		return list;
	}

	private static boolean matchesQuery(Entry entry, String needle) {
		if (entry.result().getHoverName().getString().toLowerCase(Locale.ROOT).contains(needle)) {
			return true;
		}
		for (Ingredient ing : entry.inputs()) {
			if (new ItemStack(ing.item()).getHoverName().getString().toLowerCase(Locale.ROOT).contains(needle)) {
				return true;
			}
		}
		return false;
	}

	private boolean isUnlocked(Player player, Entry entry) {
		return entry.blueprint() == null || Blueprints.knows(player, entry.blueprint());
	}

	private int haveCount(Player player, AbstractContainerMenu menu, Item item) {
		int total = BenchGui.carried(player, item);
		for (int i = 0; i < Math.min(inputSlotCount, menu.slots.size()); i++) {
			ItemStack s = menu.getSlot(i).getItem();
			if (s.is(item)) {
				total += s.getCount();
			}
		}
		return total;
	}

	private boolean isAffordable(Player player, AbstractContainerMenu menu, Entry entry) {
		for (Ingredient ing : entry.inputs()) {
			int needed = 0;
			for (Ingredient other : entry.inputs()) {
				if (other.item() == ing.item()) {
					needed += other.count();
				}
			}
			if (haveCount(player, menu, ing.item()) < needed) {
				return false;
			}
		}
		return true;
	}

	// --- Rendering ---------------------------------------------------------------------------------------------

	public void render(GuiGraphicsExtractor graphics, Font font, Player player, AbstractContainerMenu menu,
			int leftPos, int topPos, int mouseX, int mouseY) {
		// 1. Toggle button (vanilla green book icon)
		int bx = btnX(leftPos), by = btnY(topPos);
		boolean hoverBtn = mouseX >= bx && mouseX < bx + BTN_W && mouseY >= by && mouseY < by + BTN_H;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hoverBtn ? BOOK_BTN_HL : BOOK_BTN, bx, by, BTN_W, BTN_H);
		if (hoverBtn) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
		}

		// 2. Ghost ingredients in empty input slots if a recipe was clicked
		if (selectedGhost != null) {
			for (int i = 0; i < Math.min(selectedGhost.inputs().size(), Math.min(inputSlotCount, menu.slots.size())); i++) {
				Slot slot = menu.getSlot(i);
				if (!slot.hasItem()) {
					Ingredient ing = selectedGhost.inputs().get(i);
					ItemStack ghost = new ItemStack(ing.item(), ing.count());
					int sx = leftPos + slot.x;
					int sy = topPos + slot.y;
					graphics.fill(sx, sy, sx + 16, sy + 16, 0x38FF5555);
					graphics.fakeItem(ghost, sx, sy);
					if (ing.count() > 1) {
						graphics.itemDecorations(font, ghost, sx, sy);
					}
					graphics.fill(sx, sy, sx + 16, sy + 16, 0x558B8B8B);
				}
			}
		}

		if (!open) {
			return;
		}

		int px = panelX(leftPos), py = panelY(topPos);
		BenchGui.panel(graphics, px, py, px + PANEL_W, py + PANEL_H);

		// Search box
		int sbx = px + 8, sby = py + 11, sbw = 96, sbh = 16;
		graphics.fill(sbx - 1, sby - 1, sbx + sbw + 1, sby + sbh + 1, searchFocused ? 0xFFFFFFFF : 0xFF373737);
		graphics.fill(sbx, sby, sbx + sbw, sby + sbh, 0xFF181818);
		String displayQuery = query;
		if (displayQuery.isEmpty() && !searchFocused) {
			graphics.text(font, Component.translatable("gui.recipebook.search_hint").withStyle(ChatFormatting.ITALIC),
					sbx + 4, sby + 4, 0xFF888888, false);
		} else {
			String clipped = font.plainSubstrByWidth(displayQuery, sbw - 10, true);
			String cursor = searchFocused && ((System.currentTimeMillis() / 500) % 2 == 0) ? "_" : "";
			graphics.text(font, clipped + cursor, sbx + 4, sby + 4, 0xFFFFFFFF, false);
		}

		// Craftable-only filter button
		int fx = px + 110, fy = py + 11, fw = 26, fh = 16;
		boolean hoverFilter = mouseX >= fx && mouseX < fx + fw && mouseY >= fy && mouseY < fy + fh;
		Identifier filterSprite = craftableOnly
				? (hoverFilter ? FILTER_ON_HL : FILTER_ON)
				: (hoverFilter ? FILTER_OFF_HL : FILTER_OFF);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, filterSprite, fx, fy, fw, fh);
		if (hoverFilter) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
		}

		// Paginated 5×4 grid
		List<Entry> visible = visibleEntries(player, menu);
		int totalPages = Math.max(1, (visible.size() + PER_PAGE - 1) / PER_PAGE);
		page = Mth.clamp(page, 0, totalPages - 1);
		int start = page * PER_PAGE;
		int end = Math.min(visible.size(), start + PER_PAGE);

		int gridX = px + 11;
		int gridY = py + 32;
		for (int i = start; i < end; i++) {
			int idx = i - start;
			int cx = gridX + (idx % COLS) * CELL;
			int cy = gridY + (idx / COLS) * CELL;
			Entry entry = visible.get(i);
			boolean unlocked = isUnlocked(player, entry);
			boolean affordable = unlocked && isAffordable(player, menu, entry);
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, affordable ? SLOT_OK : SLOT_NO, cx, cy, CELL, CELL);
			if (selectedGhost == entry) {
				graphics.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 0x40FFFF55);
			}
			BenchGui.item(graphics, entry.result(), cx + 4, cy + 4, !unlocked, affordable);
			if (mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL) {
				graphics.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 0x35FFFFFF);
				graphics.requestCursor(unlocked ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
			}
		}

		if (visible.isEmpty()) {
			Component empty = Component.literal("No recipes");
			graphics.text(font, empty, px + (PANEL_W - font.width(empty)) / 2, gridY + 42, 0xFF555555, false);
		}

		// Footer page controls
		int footerY = py + 139;
		if (totalPages > 1) {
			int prevX = px + 36, nextX = px + PANEL_W - 36 - 12;
			if (page > 0) {
				boolean hPrev = mouseX >= prevX && mouseX < prevX + 12 && mouseY >= footerY && mouseY < footerY + 17;
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hPrev ? PAGE_PREV_HL : PAGE_PREV, prevX, footerY, 12, 17);
				if (hPrev) graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
			if (page < totalPages - 1) {
				boolean hNext = mouseX >= nextX && mouseX < nextX + 12 && mouseY >= footerY && mouseY < footerY + 17;
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hNext ? PAGE_NEXT_HL : PAGE_NEXT, nextX, footerY, 12, 17);
				if (hNext) graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
			String pageStr = (page + 1) + "/" + totalPages;
			graphics.text(font, pageStr, px + (PANEL_W - font.width(pageStr)) / 2, footerY + 5, 0xFF404040, false);
		} else {
			String countStr = visible.size() + (visible.size() == 1 ? " recipe" : " recipes");
			graphics.text(font, countStr, px + (PANEL_W - font.width(countStr)) / 2, footerY + 5, 0xFF555555, false);
		}
	}

	public boolean renderTooltip(GuiGraphicsExtractor graphics, Font font, Player player, AbstractContainerMenu menu,
			int leftPos, int topPos, int mouseX, int mouseY) {
		int bx = btnX(leftPos), by = btnY(topPos);
		if (mouseX >= bx && mouseX < bx + BTN_W && mouseY >= by && mouseY < by + BTN_H) {
			graphics.setTooltipForNextFrame(font, Component.translatable("gui.tomyen.recipe_book.toggle"), mouseX, mouseY);
			return true;
		}
		if (!open) {
			return false;
		}
		int px = panelX(leftPos), py = panelY(topPos);
		int fx = px + 110, fy = py + 11;
		if (mouseX >= fx && mouseX < fx + 26 && mouseY >= fy && mouseY < fy + 16) {
			graphics.setTooltipForNextFrame(font, Component.translatable(craftableOnly
					? "gui.recipebook.toggleRecipes.craftable" : "gui.recipebook.toggleRecipes.all"), mouseX, mouseY);
			return true;
		}

		List<Entry> visible = visibleEntries(player, menu);
		int start = page * PER_PAGE;
		int end = Math.min(visible.size(), start + PER_PAGE);
		int gridX = px + 11, gridY = py + 32;
		for (int i = start; i < end; i++) {
			int idx = i - start;
			int cx = gridX + (idx % COLS) * CELL;
			int cy = gridY + (idx / COLS) * CELL;
			if (mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL) {
				Entry entry = visible.get(i);
				graphics.setTooltipForNextFrame(font, buildTooltip(player, menu, entry), Optional.empty(), mouseX, mouseY);
				return true;
			}
		}
		return false;
	}

	private List<Component> buildTooltip(Player player, AbstractContainerMenu menu, Entry entry) {
		List<Component> lines = new ArrayList<>();
		ItemStack res = entry.result();
		lines.add(res.getCount() > 1
				? Component.translatable("container.tomyen.scrap_bench.result_count", res.getHoverName(), res.getCount())
				: res.getHoverName());
		if (entry.blueprint() != null) {
			lines.addAll(BenchGui.blueprintLines(player, entry.blueprint()));
		}
		for (Ingredient ing : entry.inputs()) {
			Component name = new ItemStack(ing.item()).getHoverName();
			lines.add(BenchGui.costLine(ing.count(), name, haveCount(player, menu, ing.item())));
		}
		lines.addAll(entry.extraNotes());
		if (isUnlocked(player, entry)) {
			lines.add(Component.translatable("gui.tomyen.recipe_book.click_fill").withStyle(ChatFormatting.DARK_GRAY));
		}
		return lines;
	}

	// --- Input Handling ----------------------------------------------------------------------------------------

	/** Returns true if the click was consumed by the toggle button or Recipe Book panel. */
	public boolean mouseClicked(MouseButtonEvent event, Player player, AbstractContainerMenu menu, int leftPos, int topPos,
			Runnable onToggleOpen) {
		double mx = event.x(), my = event.y();
		int bx = btnX(leftPos), by = btnY(topPos);
		if (mx >= bx && mx < bx + BTN_W && my >= by && my < by + BTN_H) {
			open = !open;
			openState = open;
			searchFocused = false;
			playClick();
			onToggleOpen.run();
			return true;
		}
		if (!open) {
			return false;
		}
		int px = panelX(leftPos), py = panelY(topPos);
		if (mx < px || mx >= px + PANEL_W || my < py || my >= py + PANEL_H) {
			searchFocused = false;
			return false;
		}

		// Search box click
		int sbx = px + 8, sby = py + 11;
		if (mx >= sbx && mx < sbx + 96 && my >= sby && my < sby + 16) {
			searchFocused = true;
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
				query = "";
				page = 0;
			}
			return true;
		}
		searchFocused = false;

		// Filter button click
		int fx = px + 110, fy = py + 11;
		if (mx >= fx && mx < fx + 26 && my >= fy && my < fy + 16) {
			craftableOnly = !craftableOnly;
			page = 0;
			playClick();
			return true;
		}

		List<Entry> visible = visibleEntries(player, menu);
		int totalPages = Math.max(1, (visible.size() + PER_PAGE - 1) / PER_PAGE);
		int footerY = py + 139;
		if (totalPages > 1) {
			int prevX = px + 36, nextX = px + PANEL_W - 36 - 12;
			if (page > 0 && mx >= prevX && mx < prevX + 12 && my >= footerY && my < footerY + 17) {
				page--;
				playClick();
				return true;
			}
			if (page < totalPages - 1 && mx >= nextX && mx < nextX + 12 && my >= footerY && my < footerY + 17) {
				page++;
				playClick();
				return true;
			}
		}

		// Recipe grid click
		int start = page * PER_PAGE;
		int end = Math.min(visible.size(), start + PER_PAGE);
		int gridX = px + 11, gridY = py + 32;
		for (int i = start; i < end; i++) {
			int idx = i - start;
			int cx = gridX + (idx % COLS) * CELL;
			int cy = gridY + (idx / COLS) * CELL;
			if (mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL) {
				Entry entry = visible.get(i);
				if (!isUnlocked(player, entry)) {
					return true;
				}
				selectedGhost = entry;
				playClick();
				sendFill(menu, entry, event.hasShiftDown());
				return true;
			}
		}
		return true;
	}

	public boolean mouseScrolled(double mx, double my, double scrollY, Player player, AbstractContainerMenu menu, int leftPos, int topPos) {
		if (!open) {
			return false;
		}
		int px = panelX(leftPos), py = panelY(topPos);
		if (mx < px || mx >= px + PANEL_W || my < py || my >= py + PANEL_H) {
			return false;
		}
		List<Entry> visible = visibleEntries(player, menu);
		int totalPages = Math.max(1, (visible.size() + PER_PAGE - 1) / PER_PAGE);
		if (totalPages > 1) {
			page = Mth.clamp(page + (scrollY < 0 ? 1 : -1), 0, totalPages - 1);
		}
		return true;
	}

	public boolean keyPressed(KeyEvent event) {
		if (!open || !searchFocused) {
			return false;
		}
		if (event.key() == InputConstants.KEY_ESCAPE) {
			searchFocused = false;
			return true;
		}
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			if (!query.isEmpty()) {
				query = query.substring(0, query.length() - 1);
				page = 0;
			}
			return true;
		}
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			searchFocused = false;
			return true;
		}
		// Swallow inventory close key (E) and other keys while typing in search!
		return true;
	}

	public boolean charTyped(CharacterEvent event) {
		if (!open || !searchFocused) {
			return false;
		}
		if (event.isAllowedChatCharacter() && query.length() < 32) {
			query += event.codepointAsString();
			page = 0;
			return true;
		}
		return false;
	}

	public boolean isInsidePanel(double mx, double my, int leftPos, int topPos) {
		if (!open) {
			return false;
		}
		int px = panelX(leftPos), py = panelY(topPos);
		return mx >= px && mx < px + PANEL_W && my >= py && my < py + PANEL_H;
	}

	private void sendFill(AbstractContainerMenu menu, Entry entry, boolean shift) {
		List<Identifier> ids = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for (Ingredient ing : entry.inputs()) {
			ids.add(BuiltInRegistries.ITEM.getKey(ing.item()));
			counts.add(ing.count());
		}
		ClientPlayNetworking.send(new ModNetworking.FillBenchRecipe(menu.containerId, ids, counts, shift));
	}

	private static void playClick() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	// --- Factory Builders for Each Custom Workbench ------------------------------------------------------------

	public static WorkbenchRecipeBook forWeaponStation(int btnX, int btnY) {
		List<Entry> list = new ArrayList<>();
		for (StationRecipe r : StationRecipes.ALL) {
			List<Ingredient> ins = new ArrayList<>();
			for (StationRecipe.Cost c : r.costs()) {
				ins.add(new Ingredient(c.item(), c.count()));
			}
			list.add(new Entry(r.result(), ins, r.blueprint(), List.of()));
		}
		return new WorkbenchRecipeBook(list, btnX, btnY, 4);
	}

	public static WorkbenchRecipeBook forFoundry(int btnX, int btnY) {
		List<Entry> list = new ArrayList<>();
		for (FoundryRecipe r : FoundryRecipes.ALL) {
			List<Ingredient> ins = new ArrayList<>();
			for (FoundryRecipe.Cost c : r.costs()) {
				ins.add(new Ingredient(c.item(), c.count()));
			}
			List<Component> notes = new ArrayList<>();
			if (r.minTemperature() > 0) {
				notes.add(Component.literal("Requires ≥ " + r.minTemperature() + "°C").withStyle(ChatFormatting.GOLD));
			}
			if (r.hasMaxTemperature()) {
				notes.add(Component.literal("Quench ≤ " + r.maxTemperature() + "°C").withStyle(ChatFormatting.AQUA));
			}
			if (r.minTemperature() > com.jheinz.tomyen.foundry.FoundryBlockEntity.OIL_MAX_TEMPERATURE) {
				notes.add(Component.literal("Fuel: Lava Bucket (up to 1,600°C)").withStyle(ChatFormatting.DARK_GRAY));
			} else {
				notes.add(Component.literal("Fuel: Crude Oil (≤1,000°C) or Lava Bucket").withStyle(ChatFormatting.DARK_GRAY));
			}
			list.add(new Entry(new ItemStack(r.resultItem(), r.resultCount()), ins, null, notes));
		}
		return new WorkbenchRecipeBook(list, btnX, btnY, 2);
	}

	public static WorkbenchRecipeBook forRefinery(int btnX, int btnY) {
		List<Entry> list = new ArrayList<>();
		for (RefineryRecipe r : RefineryRecipes.ALL) {
			List<Ingredient> ins = new ArrayList<>();
			for (RefineryRecipe.Cost c : r.costs()) {
				ins.add(new Ingredient(c.item(), c.count()));
			}
			List<Component> notes = new ArrayList<>();
			if (!r.byproducts().isEmpty()) {
				StringBuilder sb = new StringBuilder("Also yields: ");
				for (int i = 0; i < r.byproducts().size(); i++) {
					RefineryRecipe.Output o = r.byproducts().get(i);
					if (i > 0) sb.append(", ");
					sb.append(o.count()).append("× ").append(new ItemStack(o.item()).getHoverName().getString());
				}
				notes.add(Component.literal(sb.toString()).withStyle(ChatFormatting.YELLOW));
			}
			notes.add(Component.literal("Fuel: Coal, Charcoal, Tar, Crude Oil, or Lava").withStyle(ChatFormatting.DARK_GRAY));
			list.add(new Entry(new ItemStack(r.resultItem(), r.resultCount()), ins, null, notes));
		}
		return new WorkbenchRecipeBook(list, btnX, btnY, 3);
	}
}
