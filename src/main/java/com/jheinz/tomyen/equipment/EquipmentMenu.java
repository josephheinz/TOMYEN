package com.jheinz.tomyen.equipment;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Skyblock-style 4-slot Equipment menu (Necklace, Ring 1, Ring 2, Belt / Cloak) above the player's inventory.
 * Shift-clicking any accessory from inventory automatically places it into its matching equipment slot.
 */
public class EquipmentMenu extends AbstractContainerMenu {
	public static final int WIDTH = 176;
	public static final int SLOT_X = 12;
	public static final int SLOT_Y = 22;
	public static final int SLOT_SPACING = 21;
	public static final int INVENTORY_X = 8;
	public static final int INVENTORY_Y = 114;
	public static final int HEIGHT = INVENTORY_Y + 82;

	private static final int INVENTORY_START = EquipmentSlots.COUNT;
	private static final int HOTBAR_START = INVENTORY_START + 27;
	private static final int INVENTORY_END = HOTBAR_START + 9;

	private final Container equipment;

	/** Client side constructor: synced slots over player inventory. */
	public EquipmentMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new EquipmentSlots.EquipmentContainer(inventory.player));
	}

	public EquipmentMenu(int containerId, Inventory inventory, Container equipment) {
		super(Equipment.MENU, containerId);
		this.equipment = equipment;
		equipment.startOpen(inventory.player);

		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			addSlot(new TypedEquipmentSlot(equipment, i, SLOT_X, slotY(i), inventory.player));
		}
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	public static int slotY(int index) {
		return SLOT_Y + index * SLOT_SPACING;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (index < INVENTORY_START) {
			if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.getItem() instanceof AccessoryItem accessory) {
			boolean moved = switch (accessory.slotType()) {
				case NECKLACE -> moveItemStackTo(stack, EquipmentSlots.NECKLACE, EquipmentSlots.NECKLACE + 1, false);
				case RING -> moveItemStackTo(stack, EquipmentSlots.RING_1, EquipmentSlots.RING_2 + 1, false);
				case BELT_CLOAK -> moveItemStackTo(stack, EquipmentSlots.BELT_CLOAK, EquipmentSlots.BELT_CLOAK + 1, false);
			};
			if (!moved) {
				boolean fromInventory = index < HOTBAR_START;
				if (!moveItemStackTo(stack, fromInventory ? HOTBAR_START : INVENTORY_START,
						fromInventory ? INVENTORY_END : HOTBAR_START, false)) {
					return ItemStack.EMPTY;
				}
			}
		} else {
			boolean fromInventory = index < HOTBAR_START;
			if (!moveItemStackTo(stack, fromInventory ? HOTBAR_START : INVENTORY_START,
					fromInventory ? INVENTORY_END : HOTBAR_START, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return player.isAlive();
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		equipment.stopOpen(player);
	}

	private static class TypedEquipmentSlot extends Slot {
		private final int equipmentIndex;
		private final Player owner;

		TypedEquipmentSlot(Container container, int index, int x, int y, Player owner) {
			super(container, index, x, y);
			this.equipmentIndex = index;
			this.owner = owner;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return EquipmentSlots.accepts(equipmentIndex, stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
			super.setByPlayer(newStack, oldStack);
			if (!newStack.isEmpty() && !owner.level().isClientSide()) {
				owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
						SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.7f, 1.2f);
			}
		}
	}
}
