package com.jheinz.tomyen.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.Event;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MyMod;

/**
 * Caps tooltip lore width on all TOMYEN items (and any TOMYEN tooltip lines added to vanilla items) to a readable
 * column width using Minecraft's {@link Font} word-boundary splitter, preserving all inline colors/styles and
 * applying a clean hanging indent to wrapped bulleted lines.
 */
public final class TooltipWrapper {
	/** Maximum lore line width in GUI pixels (~36-40 characters in Minecraft's default font). */
	public static final int MAX_WIDTH = 200;

	private static final Identifier WRAP_PHASE = MyMod.id("tooltip_wrap");

	/** Raw ores, scrap, canisters, and progression materials that receive a 1-line survival station hint. */
	private static final Set<String> MATERIAL_HINTS = Set.of(
			"shale_chunk", "oil_shale", "deepslate_oil_shale", "bauxite", "bauxite_ore",
			"raw_tungsten", "raw_uranium", "raw_meteoric_iron", "meteorite_stone",
			"meteoric_iron_ore", "meteoric_iron_ingot", "void_flux", "soul_charge",
			"crude_oil_canister", "kerosene_canister", "rocket_fuel_canister", "napalm_canister",
			"empty_canister", "crude_oil_bucket", "mk2_plating_kit", "mk3_plating_kit",
			"alien_alloy", "alien_reactor", "screws", "spring", "tech_scrap", "rusty_scrap",
			"old_boot", "crude_silicon", "silicon", "silicon_wafer", "computer_chip",
			"ectoplasm", "steel_ingot", "aluminium_ingot", "duralumin_ingot",
			"tungsten_ingot", "enriched_uranium", "depleted_uranium", "star_crystal_shard",
			"fae_dust", "ancient_dragon_scale", "ender_dragon_scale", "rubber", "tar",
			"fish_oil", "uranium_power_cell", "singularity_silicon", "vacuum_kit",
			"raw_silver", "raw_fae_silver", "servo_arm", "optic_lens", "cathode_tube",
			"iron_drill_bit", "steel_drill_bit");

	private TooltipWrapper() {
	}

	public static void initialize() {
		ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, WRAP_PHASE);
		ItemTooltipCallback.EVENT.register(WRAP_PHASE, (stack, context, flag, lines) -> wrapTooltip(stack, lines));
	}

	private static void wrapTooltip(ItemStack stack, List<Component> lines) {
		if (lines.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		// Search tree indexing (Recipe Book / Creative Search) calls getTooltipLines off the render thread,
		// where Font glyph lookup throws RenderSystem wrong-thread errors — skip wrapping off-thread!
		if (mc == null || !mc.isSameThread()) {
			return;
		}

		boolean tomyenItem = isTomyenItem(stack);
		boolean shiftHeld = mc.hasShiftDown();
		if (stack.getItem() instanceof GunItem && !shiftHeld) {
			collapseGunControlHints(lines);
		}
		if (tomyenItem) {
			String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			if (MATERIAL_HINTS.contains(path)) {
				// Insert concise 1-line survival station hint right below the item name (before F3+H / advanced lines).
				int insertAt = Math.min(1, lines.size());
				lines.add(insertAt, Component.translatable("tooltip.tomyen.material." + path).withStyle(ChatFormatting.GRAY));
			}
			appendDiscoveryLines(stack, lines, shiftHeld, true);
		} else if (shiftHeld) {
			appendDiscoveryLines(stack, lines, true, false);
		}

		if (lines.size() <= 1) {
			return;
		}
		Font font = mc.font;
		if (font == null) {
			return;
		}

		List<Component> wrapped = null;

		// Keep line 0 (item display name) intact; wrap lore/description lines from index 1 onward.
		for (int i = 1; i < lines.size(); i++) {
			Component line = lines.get(i);
			if (!tomyenItem && !containsTomyenTranslation(line)) {
				if (wrapped != null) {
					wrapped.add(line);
				}
				continue;
			}

			String raw = line.getString();
			if (raw.isBlank() || isRegistryIdLine(raw) || font.width(line) <= MAX_WIDTH) {
				if (wrapped != null) {
					wrapped.add(line);
				}
				continue;
			}

			if (wrapped == null) {
				wrapped = new ArrayList<>(lines.size() + 4);
				for (int j = 0; j < i; j++) {
					wrapped.add(lines.get(j));
				}
			}

			String continuationIndent = hangingIndent(raw);
			int indentPx = continuationIndent.isEmpty() ? 0 : font.width(continuationIndent);
			int splitWidth = Math.max(80, MAX_WIDTH - indentPx);

			List<FormattedText> parts = font.getSplitter().splitLines(line, splitWidth, Style.EMPTY);
			if (parts.isEmpty()) {
				wrapped.add(line);
				continue;
			}
			for (int p = 0; p < parts.size(); p++) {
				MutableComponent rebuilt = toComponent(parts.get(p));
				if (p > 0 && !continuationIndent.isEmpty()) {
					rebuilt = Component.literal(continuationIndent).withStyle(line.getStyle()).append(rebuilt);
				}
				wrapped.add(rebuilt);
			}
		}

		if (wrapped != null) {
			lines.clear();
			lines.addAll(wrapped);
		}
	}

	/**
	 * Appends a compact dynamic "Used in:" / "Made in:" station discovery line computed directly from TOMYEN's
	 * custom-station recipe registries. Long tooltips collapse behind Shift so combat/tool cards stay clean.
	 */
	private static void appendDiscoveryLines(ItemStack stack, List<Component> lines, boolean shiftHeld, boolean tomyenItem) {
		List<String> uses = ItemDiscoveryIndex.usedIn(stack.getItem());
		List<String> sources = tomyenItem ? ItemDiscoveryIndex.madeIn(stack.getItem()) : List.of();
		if (uses.isEmpty() && sources.isEmpty()) {
			return;
		}
		int insertAt = findInsertionIndex(lines);
		if (!tomyenItem) {
			// Vanilla items only show TOMYEN station usage while Shift is held (zero clutter in normal play).
			if (!uses.isEmpty()) {
				lines.add(insertAt, stationLine("tooltip.tomyen.discovery.stations", ChatFormatting.GOLD, uses, ChatFormatting.AQUA));
			}
			return;
		}

		// Keep tooltips compact: show inline on short tooltips (<= 4 content lines), or expand on Shift.
		boolean compactEnough = insertAt <= 4;
		if (!uses.isEmpty()) {
			if (compactEnough || shiftHeld) {
				lines.add(insertAt++, stationLine("tooltip.tomyen.discovery.used_in", ChatFormatting.GOLD, uses, ChatFormatting.AQUA));
			} else {
				lines.add(insertAt++, Component.translatable("tooltip.tomyen.discovery.shift_uses").withStyle(ChatFormatting.DARK_GRAY));
			}
		}
		if (!sources.isEmpty() && (shiftHeld || (uses.isEmpty() && insertAt <= 3))) {
			lines.add(insertAt, stationLine("tooltip.tomyen.discovery.made_in", ChatFormatting.GREEN, sources, ChatFormatting.GRAY));
		}
	}

	private static MutableComponent stationLine(String labelKey, ChatFormatting labelColor, List<String> stations, ChatFormatting listColor) {
		return Component.translatable(labelKey).withStyle(labelColor)
				.append(Component.literal(" " + String.join(", ", stations)).withStyle(listColor));
	}

	/**
	 * Collapses verbose dark-gray firearm control tutorial lines into a single {@code Hold [Shift] for controls}
	 * prompt when Shift is not held, keeping firearm hover cards sleek and scannable.
	 */
	private static void collapseGunControlHints(List<Component> lines) {
		int firstRemoved = -1;
		for (int i = lines.size() - 1; i >= 1; i--) {
			if (isGunControlHint(lines.get(i))) {
				lines.remove(i);
				firstRemoved = i;
			}
		}
		if (firstRemoved >= 1) {
			lines.add(firstRemoved, Component.literal("Hold ").withStyle(ChatFormatting.DARK_GRAY)
					.append(Component.literal("[Shift]").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(" for controls").withStyle(ChatFormatting.DARK_GRAY)));
		}
	}

	private static boolean isGunControlHint(Component line) {
		// Only collapse dark-gray control/tutorial hints (never gold/red warnings or gray status lines).
		if (line.getStyle().getColor() == null
				|| line.getStyle().getColor().getValue() != 0x555555) {
			return false;
		}
		if (line.getContents() instanceof TranslatableContents tc) {
			String key = tc.getKey();
			return key.endsWith(".hint") || key.endsWith("_hint") || key.endsWith(".switch_fire_mode");
		}
		return false;
	}

	/** Finds where to insert discovery lines just before Skyblock rarity footers or F3+H advanced tooltip lines. */
	private static int findInsertionIndex(List<Component> lines) {
		for (int i = 1; i < lines.size(); i++) {
			Component c = lines.get(i);
			String raw = c.getString();
			if (isRegistryIdLine(raw) || (raw.contains(":") && !raw.contains(" ") && raw.indexOf(':') > 0)) {
				return i;
			}
			if (c.getStyle().isBold() && isSkyblockFooter(raw)) {
				// Also step back past the blank spacer line immediately preceding the footer if present.
				return (i > 1 && lines.get(i - 1).getString().isBlank()) ? i - 1 : i;
			}
		}
		return lines.size();
	}

	private static boolean isSkyblockFooter(String raw) {
		String trimmed = raw.replace("✦", "").trim();
		return trimmed.startsWith("COMMON ") || trimmed.startsWith("UNCOMMON ")
				|| trimmed.startsWith("RARE ") || trimmed.startsWith("EPIC ")
				|| trimmed.startsWith("LEGENDARY ") || trimmed.startsWith("MYTHIC ")
				|| trimmed.startsWith("DIVINE ");
	}

	private static boolean isTomyenItem(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return MyMod.MOD_ID.equals(id.getNamespace());
	}

	private static boolean containsTomyenTranslation(Component component) {
		if (component.getContents() instanceof TranslatableContents tc && tc.getKey().contains("." + MyMod.MOD_ID + ".")) {
			return true;
		}
		for (Component sibling : component.getSiblings()) {
			if (containsTomyenTranslation(sibling)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isRegistryIdLine(String raw) {
		return raw.startsWith(MyMod.MOD_ID + ":") && !raw.contains(" ");
	}

	/**
	 * If a lore line begins with a bullet or leading spaces (e.g. {@code "• "}, {@code "- "}, {@code "  • "}),
	 * returns matching spaces for wrapped continuation lines so list items stay aligned.
	 */
	private static String hangingIndent(String raw) {
		int spaces = 0;
		while (spaces < raw.length() && raw.charAt(spaces) == ' ') {
			spaces++;
		}
		if (spaces < raw.length()) {
			char marker = raw.charAt(spaces);
			if ((marker == '\u2022' || marker == '-' || marker == '*')
					&& spaces + 1 < raw.length() && raw.charAt(spaces + 1) == ' ') {
				return " ".repeat(Math.min(spaces + 2, 6));
			}
		}
		return spaces > 0 ? " ".repeat(Math.min(spaces, 4)) : "";
	}

	/** Converts a {@link FormattedText} segment from {@link Font#getSplitter()} back into a styled {@link MutableComponent}. */
	private static MutableComponent toComponent(FormattedText text) {
		MutableComponent result = Component.empty();
		text.visit((style, content) -> {
			if (!content.isEmpty()) {
				result.append(Component.literal(content).withStyle(style));
			}
			return Optional.empty();
		}, Style.EMPTY);
		return result;
	}
}
