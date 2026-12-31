package com.jheinz.tomyen.wacky.fax;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import com.jheinz.tomyen.wacky.WackyMachines;

/**
 * Printed thermal paper slip stamped with a Fax Machine's unique {@code 555-XXXX} number.
 * Right-click any other Fax Machine with this slip to dial &amp; link it across any distance or dimension!
 */
public class FaxNumberSlipItem extends Item {
	public FaxNumberSlipItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		String number = stack.get(WackyMachines.FAX_NUMBER);
		if (number != null && !number.isBlank()) {
			tooltip.accept(Component.literal("Fax #: " + number).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			tooltip.accept(Component.translatable("tooltip.tomyen.fax_number_slip.linked").withStyle(ChatFormatting.GRAY));
		} else {
			tooltip.accept(Component.translatable("tooltip.tomyen.fax_number_slip.blank").withStyle(ChatFormatting.GRAY));
		}
	}
}
