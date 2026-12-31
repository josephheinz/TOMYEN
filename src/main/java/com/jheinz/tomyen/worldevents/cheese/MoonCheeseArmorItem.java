package com.jheinz.tomyen.worldevents.cheese;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Moon Cheese Armor piece: carries the Emergency Cheese Nibble hint; full-set Lunar Stride bonus tooltip is appended
 * automatically by {@link com.jheinz.tomyen.client.equipment.EquipmentClient}.
 */
public class MoonCheeseArmorItem extends Item {
	public MoonCheeseArmorItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.moon_cheese_armor.nibble")
				.withStyle(ChatFormatting.YELLOW));
	}
}
