package com.jheinz.tomyen.equipment;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A wearable accessory for the 4-slot Equipment panel. Right-clicking it in hand immediately equips or swaps
 * it into its matching slot with an equip chime.
 */
public class AccessoryItem extends Item {
	private final EquipmentSlotType slotType;
	private final boolean tinkerCombo;
	private final List<String> effectKeys;

	public AccessoryItem(Properties properties, EquipmentSlotType slotType, boolean tinkerCombo, List<String> effectKeys) {
		super(properties);
		this.slotType = slotType;
		this.tinkerCombo = tinkerCombo;
		this.effectKeys = List.copyOf(effectKeys);
	}

	public EquipmentSlotType slotType() {
		return slotType;
	}

	public boolean isTinkerCombo() {
		return tinkerCombo;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			if (EquipmentSlots.equipFromHand(serverPlayer, hand)) {
				return InteractionResult.SUCCESS;
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		if (tinkerCombo) {
			tooltip.accept(Component.translatable("tooltip.tomyen.equipment.tinker_combo", slotType.displayName())
					.withStyle(ChatFormatting.GOLD));
		} else {
			tooltip.accept(Component.translatable("tooltip.tomyen.equipment.slot_badge", slotType.displayName())
					.withStyle(slotType.chatColor()));
		}
		for (String key : effectKeys) {
			tooltip.accept(Component.translatable(key).withStyle(ChatFormatting.GRAY));
		}
		tooltip.accept(Component.translatable("tooltip.tomyen.equipment.quick_equip").withStyle(ChatFormatting.DARK_GRAY));
	}
}
