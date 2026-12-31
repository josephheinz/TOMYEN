package com.jheinz.tomyen.client.casino.slot;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import com.jheinz.tomyen.casino.slot.SlotMachines;

/** Client-side registration for Slot Machine &amp; Golden Trophy Bait tooltips. */
public final class SlotMachinesClient {
	private SlotMachinesClient() {
	}

	public static void initialize() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Item item = stack.getItem();
			if (item == SlotMachines.SLOT_MACHINE.asItem()) {
				lines.add(Component.translatable("tooltip.tomyen.slot_machine.spin")
						.withStyle(ChatFormatting.GREEN));
				lines.add(Component.translatable("tooltip.tomyen.slot_machine.high_stakes")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.translatable("tooltip.tomyen.slot_machine.jackpot")
						.withStyle(ChatFormatting.AQUA));
			} else if (item == SlotMachines.GOLDEN_TROPHY_BAIT) {
				lines.add(Component.translatable("tooltip.tomyen.golden_trophy_bait.lore")
						.withStyle(ChatFormatting.GOLD));
			}
		});
	}
}
