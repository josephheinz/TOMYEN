package com.jheinz.tomyen.equipment;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.MyMod;

/**
 * Typed wearable accessory slot embedded directly in the player's vanilla {@link InventoryMenu}
 * (slot indices 46..49: Necklace, Ring 1, Ring 2, Belt / Cloak).
 */
public class TypedEquipmentSlot extends Slot {
	public static final int INVENTORY_MENU_START = InventoryMenu.SHIELD_SLOT + 1; // 46
	public static final int INVENTORY_MENU_END = INVENTORY_MENU_START + EquipmentSlots.COUNT; // 50

	/** Slot coordinates in the attached right-edge wing of the vanilla Survival Inventory. */
	public static final int SURVIVAL_SLOT_X = 179;
	public static final int SURVIVAL_SLOT_Y = 8;
	public static final int SLOT_STEP = 18;

	public static final Identifier EMPTY_SLOT_NECKLACE = MyMod.id("container/slot/necklace");
	public static final Identifier EMPTY_SLOT_RING = MyMod.id("container/slot/ring");
	public static final Identifier EMPTY_SLOT_BELT_CLOAK = MyMod.id("container/slot/belt_cloak");

	private final int equipmentIndex;
	private final Player owner;

	public TypedEquipmentSlot(Container container, int equipmentIndex, int x, int y, Player owner) {
		super(container, equipmentIndex, x, y);
		this.equipmentIndex = equipmentIndex;
		this.owner = owner;
	}

	public int equipmentIndex() {
		return equipmentIndex;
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
	public Identifier getNoItemIcon() {
		return switch (EquipmentSlotType.forIndex(equipmentIndex)) {
			case NECKLACE -> EMPTY_SLOT_NECKLACE;
			case RING -> EMPTY_SLOT_RING;
			case BELT_CLOAK -> EMPTY_SLOT_BELT_CLOAK;
		};
	}

	@Override
	public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
		super.setByPlayer(newStack, oldStack);
		if (!newStack.isEmpty() && !ItemStack.isSameItemSameComponents(newStack, oldStack)
				&& !owner.level().isClientSide()) {
			owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
					SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.7f, 1.2f);
		}
	}
}
