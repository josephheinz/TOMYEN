package com.jheinz.tomyen.boss.crimson;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Sovereign's Blood Crown — signature Tier 3 boss trophy dropped by The Crimson Sovereign.
 * Mounts on a Boss Trophy Stand to radiate a base-wide sanguine aura.
 */
public class SovereignCrownTrophyItem extends Item {
	public SovereignCrownTrophyItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.sovereign_crown_trophy.tier")
				.withStyle(ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.tomyen.sovereign_crown_trophy.stand")
				.withStyle(ChatFormatting.RED));
		tooltip.accept(Component.translatable("tooltip.tomyen.sovereign_crown_trophy.lore")
				.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}
}
