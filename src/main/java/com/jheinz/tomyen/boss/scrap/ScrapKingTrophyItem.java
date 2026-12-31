package com.jheinz.tomyen.boss.scrap;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Signature boss trophy dropped by The Scrap King: a rusted-brass gear &amp; wrench crown that mounts on a
 * Boss Trophy Stand. Tooltip lines are automatically wrapped to a clean width by {@code TooltipWrapper}.
 */
public class ScrapKingTrophyItem extends Item {
	public ScrapKingTrophyItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.scrap_king_crown_trophy.lore").withStyle(ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.tomyen.scrap_king_crown_trophy.mount").withStyle(ChatFormatting.GRAY));
	}
}
