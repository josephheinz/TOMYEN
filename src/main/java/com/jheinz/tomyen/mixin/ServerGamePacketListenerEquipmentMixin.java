package com.jheinz.tomyen.mixin;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.equipment.TypedEquipmentSlot;

/**
 * Allows Creative-mode inventory slot packets to target TOMYEN's 4 appended accessory slots
 * (indices 46..49 in {@link net.minecraft.world.inventory.InventoryMenu}) while rejecting
 * non-matching items server-side.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerEquipmentMixin {
	@ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
	private int tomyen$allowCreativeAccessorySlots(int originalMaxSlot) {
		return TypedEquipmentSlot.INVENTORY_MENU_END - 1;
	}

	@Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
	private void tomyen$validateCreativeAccessorySlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
		int slotNum = packet.slotNum();
		if (slotNum >= TypedEquipmentSlot.INVENTORY_MENU_START && slotNum < TypedEquipmentSlot.INVENTORY_MENU_END) {
			ItemStack stack = packet.itemStack();
			int equipIndex = slotNum - TypedEquipmentSlot.INVENTORY_MENU_START;
			if (!stack.isEmpty() && !EquipmentSlots.accepts(equipIndex, stack)) {
				ci.cancel();
			}
		}
	}
}
