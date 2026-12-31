package com.jheinz.tomyen.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.equipment.AccessoryItem;
import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.equipment.TypedEquipmentSlot;

/**
 * Appends TOMYEN's 4 typed wearable accessory slots (Necklace, Ring 1, Ring 2, Belt / Cloak)
 * directly to the player's vanilla {@link InventoryMenu} at slot indices 46..49, positioned in
 * an attached right-edge wing aligned with the 4 vanilla armor slots, and wires Shift-click
 * quick-move in both directions.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuEquipmentMixin extends AbstractContainerMenu {
	@Shadow
	@Final
	private Player owner;

	protected InventoryMenuEquipmentMixin(MenuType<?> type, int containerId) {
		super(type, containerId);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void tomyen$appendAccessorySlots(Inventory inventory, boolean active, Player player, CallbackInfo ci) {
		EquipmentSlots.EquipmentContainer equipment = new EquipmentSlots.EquipmentContainer(owner);
		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			int y = TypedEquipmentSlot.SURVIVAL_SLOT_Y + i * TypedEquipmentSlot.SLOT_STEP;
			addSlot(new TypedEquipmentSlot(equipment, i, TypedEquipmentSlot.SURVIVAL_SLOT_X, y, owner));
		}
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void tomyen$quickMoveAccessory(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
		if (index < 0 || index >= slots.size()) {
			return;
		}
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return;
		}

		// Shift-click OUT of one of the 4 accessory slots (46..49) into main inventory / hotbar (9..44).
		if (index >= TypedEquipmentSlot.INVENTORY_MENU_START && index < TypedEquipmentSlot.INVENTORY_MENU_END) {
			ItemStack stack = slot.getItem();
			ItemStack original = stack.copy();
			if (!moveItemStackTo(stack, InventoryMenu.INV_SLOT_START, InventoryMenu.USE_ROW_SLOT_END, false)) {
				cir.setReturnValue(ItemStack.EMPTY);
				return;
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY, original);
			} else {
				slot.setChanged();
			}
			if (stack.getCount() == original.getCount()) {
				cir.setReturnValue(ItemStack.EMPTY);
				return;
			}
			slot.onTake(player, stack);
			cir.setReturnValue(original);
			return;
		}

		// Shift-click an AccessoryItem FROM player inventory / hotbar (9..44) INTO its matching accessory slot(s).
		if (index >= InventoryMenu.INV_SLOT_START && index < InventoryMenu.USE_ROW_SLOT_END) {
			ItemStack stack = slot.getItem();
			if (stack.getItem() instanceof AccessoryItem accessory) {
				ItemStack original = stack.copy();
				int targetStart;
				int targetEnd;
				switch (accessory.slotType()) {
					case NECKLACE -> {
						targetStart = TypedEquipmentSlot.INVENTORY_MENU_START + EquipmentSlots.NECKLACE;
						targetEnd = targetStart + 1;
					}
					case RING -> {
						targetStart = TypedEquipmentSlot.INVENTORY_MENU_START + EquipmentSlots.RING_1;
						targetEnd = TypedEquipmentSlot.INVENTORY_MENU_START + EquipmentSlots.RING_2 + 1;
					}
					case BELT_CLOAK -> {
						targetStart = TypedEquipmentSlot.INVENTORY_MENU_START + EquipmentSlots.BELT_CLOAK;
						targetEnd = targetStart + 1;
					}
					default -> {
						return;
					}
				}
				if (moveItemStackTo(stack, targetStart, targetEnd, false)) {
					if (stack.isEmpty()) {
						slot.setByPlayer(ItemStack.EMPTY, original);
					} else {
						slot.setChanged();
					}
					if (stack.getCount() == original.getCount()) {
						cir.setReturnValue(ItemStack.EMPTY);
						return;
					}
					slot.onTake(player, stack);
					cir.setReturnValue(original);
				}
				// If matching accessory slot(s) are already occupied, fall through to vanilla inv <-> hotbar move.
			}
		}
	}
}
