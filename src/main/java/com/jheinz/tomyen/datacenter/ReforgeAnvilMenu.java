package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.datacenter.GearReforge.ReforgeType;

/**
 * Container menu for the Neural Reforge Anvil: Gear slot, optional Reforge Stone slot,
 * player inventory, and Reforge / Calibrate / Ascend / Cancel menu buttons.
 */
public class ReforgeAnvilMenu extends AbstractContainerMenu {
	public static final int GEAR_X = 24;
	public static final int STONE_X = 62;
	public static final int SLOT_Y = 30;

	public static final int INV_X = 38;
	public static final int INV_Y = 124;

	public static final int BTN_REFORGE = 0;
	public static final int BTN_CALIBRATE = 1;
	public static final int BTN_ASCEND = 2;
	public static final int BTN_CANCEL = 3;

	private static final int INV_START = ReforgeAnvilBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final @Nullable ReforgeAnvilBlockEntity anvil;
	private final ContainerData data;

	public ReforgeAnvilMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(ReforgeAnvilBlockEntity.SIZE), null,
				new SimpleContainerData(ReforgeAnvilBlockEntity.DATA_COUNT));
	}

	public ReforgeAnvilMenu(int containerId, Inventory inventory, Container container,
			@Nullable ReforgeAnvilBlockEntity anvil, ContainerData data) {
		super(DataCenters.REFORGE_ANVIL_MENU, containerId);
		checkContainerSize(container, ReforgeAnvilBlockEntity.SIZE);
		checkContainerDataCount(data, ReforgeAnvilBlockEntity.DATA_COUNT);
		this.container = container;
		this.anvil = anvil;
		this.data = data;

		// Slot 0: Any reforgable Weapon, Gun, Armor, Tool, or Accessory
		addSlot(new Slot(container, ReforgeAnvilBlockEntity.SLOT_GEAR, GEAR_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return GearReforge.categoryOf(stack) != null;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});

		// Slot 1: Optional Reforge Stone
		addSlot(new Slot(container, ReforgeAnvilBlockEntity.SLOT_STONE, STONE_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return ReforgeType.forStone(stack) != null;
			}
		});

		addStandardInventorySlots(inventory, INV_X, INV_Y);
		addDataSlots(data);
	}

	public int liveFlops() {
		return (data.get(ReforgeAnvilBlockEntity.DATA_FLOPS_HI) << 15)
				| (data.get(ReforgeAnvilBlockEntity.DATA_FLOPS_LO) & 0x7FFF);
	}

	public int aiTier() {
		return data.get(ReforgeAnvilBlockEntity.DATA_AI_TIER);
	}

	public int activeJob() {
		return data.get(ReforgeAnvilBlockEntity.DATA_JOB_TYPE);
	}

	public long accumulatedFlopSec() {
		long p0 = data.get(ReforgeAnvilBlockEntity.DATA_ACCUM_0) & 0x7FFFL;
		long p1 = data.get(ReforgeAnvilBlockEntity.DATA_ACCUM_1) & 0x7FFFL;
		long p2 = data.get(ReforgeAnvilBlockEntity.DATA_ACCUM_2) & 0x7FFFL;
		return p0 | (p1 << 15) | (p2 << 30);
	}

	public long requiredFlopSec() {
		long p0 = data.get(ReforgeAnvilBlockEntity.DATA_REQ_0) & 0x7FFFL;
		long p1 = data.get(ReforgeAnvilBlockEntity.DATA_REQ_1) & 0x7FFFL;
		long p2 = data.get(ReforgeAnvilBlockEntity.DATA_REQ_2) & 0x7FFFL;
		return p0 | (p1 << 15) | (p2 << 30);
	}

	public boolean isClusterOnline() {
		return (data.get(ReforgeAnvilBlockEntity.DATA_FLAGS) & ReforgeAnvilBlockEntity.FLAG_ONLINE) != 0;
	}

	public boolean isWorking() {
		return (data.get(ReforgeAnvilBlockEntity.DATA_FLAGS) & ReforgeAnvilBlockEntity.FLAG_WORKING) != 0;
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (anvil == null || !(player instanceof ServerPlayer sp)) {
			return true;
		}
		switch (buttonId) {
			case BTN_REFORGE -> anvil.triggerReforgeOrStone(sp);
			case BTN_CALIBRATE -> anvil.triggerCalibrate(sp);
			case BTN_ASCEND -> anvil.triggerAscend(sp);
			case BTN_CANCEL -> anvil.cancelJob(sp);
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < INV_START) {
			if (!moveItemStackTo(stack, INV_START, INV_END, true)) {
				return ItemStack.EMPTY;
			}
		} else {
			boolean moved = false;
			if (ReforgeType.forStone(stack) != null) {
				moved = moveItemStackTo(stack, ReforgeAnvilBlockEntity.SLOT_STONE, ReforgeAnvilBlockEntity.SLOT_STONE + 1, false);
			} else if (GearReforge.categoryOf(stack) != null) {
				moved = moveItemStackTo(stack, ReforgeAnvilBlockEntity.SLOT_GEAR, ReforgeAnvilBlockEntity.SLOT_GEAR + 1, false);
			}
			if (!moved) {
				boolean fromInv = index < HOTBAR_START;
				if (!moveItemStackTo(stack, fromInv ? HOTBAR_START : INV_START, fromInv ? INV_END : HOTBAR_START, false)) {
					return ItemStack.EMPTY;
				}
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}
}
