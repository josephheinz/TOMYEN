package com.jheinz.tomyen.util;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Shared Hypixel Skyblock-style hover tooltip builder for active-ability weapons and gadgets.
 * Produces the iconic clean hierarchy:
 * <ul>
 *   <li>Gold {@code Ability: <Name>  } + Bold Yellow {@code RIGHT CLICK} / {@code HOLD RIGHT CLICK}</li>
 *   <li>Crisp Gray 1–2 line effect description with inline colored numbers</li>
 *   <li>Compact Dark Gray {@code Cooldown: } + Green {@code Xs} (or Cost line)</li>
 *   <li>Bold uppercase {@code RARITY CATEGORY} footer placed at the bottom via {@link SkyblockItem}</li>
 * </ul>
 */
public final class SkyblockTooltip {
	private SkyblockTooltip() {
	}

	/** Marker interface for items that render a Skyblock-style rarity + category footer and rarity-matched name. */
	public interface SkyblockItem {
		/** Uppercase Skyblock category label shown in the bold bottom footer (e.g. "POLEARM", "SCYTHE", "CANNON"). */
		String skyblockCategory();
	}

	/** Gold {@code Ability: <name>  } + bold yellow trigger badge (e.g. {@code RIGHT CLICK}). */
	public static void ability(Consumer<Component> tooltip, String name, String trigger) {
		tooltip.accept(Component.literal("Ability: " + name + "  ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(trigger).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)));
	}

	/** Gold {@code Passive: <name>} header for signature weapon passives. */
	public static void passive(Consumer<Component> tooltip, String name) {
		tooltip.accept(Component.literal("Passive: " + name).withStyle(ChatFormatting.GOLD));
	}

	/** Appends a compact {@code Cooldown: <time>} line in dark gray + green. */
	public static void cooldown(Consumer<Component> tooltip, String time) {
		tooltip.accept(Component.literal("Cooldown: ").withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.literal(time).withStyle(ChatFormatting.GREEN)));
	}

	/** Appends a compact {@code <label>: <value>} cost/stat line (e.g. {@code Soul Cost: 3 Souls}). */
	public static void cost(Consumer<Component> tooltip, String label, String value, ChatFormatting valueColor) {
		tooltip.accept(Component.literal(label + ": ").withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.literal(value).withStyle(valueColor)));
	}

	/** Appends a compact top status line (e.g. {@code Active Form: Sabre} or {@code Trapped Souls: 3/10}). */
	public static void status(Consumer<Component> tooltip, String label, String value, ChatFormatting valueColor) {
		tooltip.accept(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(value).withStyle(valueColor, ChatFormatting.BOLD)));
	}

	/** Starts a gray description line that can chain highlighted numeric/keyword spans via {@link #hl}. */
	public static MutableComponent text(String grayText) {
		return Component.literal(grayText).withStyle(ChatFormatting.GRAY);
	}

	/** Highlighted inline span (red for damage, green for blocks/duration/heal, gold for multipliers/charges, aqua for frost/tech). */
	public static MutableComponent hl(String value, ChatFormatting color) {
		return Component.literal(value).withStyle(color);
	}

	/** Convenience builder for alternating gray text and colored highlights: {@code line(tooltip, "Deal ", hl("12", RED), " dmg.")}. */
	public static void line(Consumer<Component> tooltip, Object... parts) {
		MutableComponent out = Component.empty().withStyle(ChatFormatting.GRAY);
		for (Object part : parts) {
			if (part instanceof Component c) {
				out.append(c);
			} else if (part != null) {
				out.append(Component.literal(part.toString()).withStyle(ChatFormatting.GRAY));
			}
		}
		tooltip.accept(out);
	}
}
