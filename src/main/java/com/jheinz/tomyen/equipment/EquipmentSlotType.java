package com.jheinz.tomyen.equipment;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The three accessory categories that fill the four Skyblock-style equipment slots
 * (Necklace, Ring 1, Ring 2, Belt / Cloak).
 */
public enum EquipmentSlotType {
	NECKLACE("necklace", ChatFormatting.GOLD, 0xFFE5B74B),
	RING("ring", ChatFormatting.AQUA, 0xFF56D4E8),
	BELT_CLOAK("belt_cloak", ChatFormatting.LIGHT_PURPLE, 0xFFB87AF2);

	private final String id;
	private final ChatFormatting chatColor;
	private final int accentColor;

	EquipmentSlotType(String id, ChatFormatting chatColor, int accentColor) {
		this.id = id;
		this.chatColor = chatColor;
		this.accentColor = accentColor;
	}

	public String id() {
		return id;
	}

	public ChatFormatting chatColor() {
		return chatColor;
	}

	public int accentColor() {
		return accentColor;
	}

	public Component displayName() {
		return Component.translatable("equipment.tomyen.slot_type." + id);
	}

	/** Which slot type belongs at equipment index 0..3. */
	public static EquipmentSlotType forIndex(int index) {
		return switch (index) {
			case EquipmentSlots.NECKLACE -> NECKLACE;
			case EquipmentSlots.RING_1, EquipmentSlots.RING_2 -> RING;
			default -> BELT_CLOAK;
		};
	}
}
