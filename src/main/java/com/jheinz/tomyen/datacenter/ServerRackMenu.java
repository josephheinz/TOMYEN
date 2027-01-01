package com.jheinz.tomyen.datacenter;

import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 4 compute blade bays, 1 RAM/Safety chip slot and 1 power fuel slot above the player's inventory. */
public class ServerRackMenu extends AbstractContainerMenu {
	public static final int BLADE_X = 26;
	public static final int BLADE_Y = 26;
	public static final int CHIP_X = 116;
	public static final int CHIP_Y = 26;
	public static final int FUEL_X = 142;
	public static final int FUEL_Y = 26;

	private static final int INV_START = ServerRackBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final ContainerData data;

	public ServerRackMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(ServerRackBlockEntity.SIZE),
				new SimpleContainerData(ServerRackBlockEntity.DATA_COUNT));
	}

	public ServerRackMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
		super(DataCenters.SERVER_RACK_MENU, containerId);
		checkContainerSize(container, ServerRackBlockEntity.SIZE);
		checkContainerDataCount(data, ServerRackBlockEntity.DATA_COUNT);
		this.container = container;
		this.data = data;

		for (int i = 0; i < ServerRackBlockEntity.BLADE_SLOTS; i++) {
			addSlot(new Slot(container, i, BLADE_X + i * 20, BLADE_Y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return ServerRackBlockEntity.isBlade(stack);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		addSlot(new Slot(container, ServerRackBlockEntity.CHIP_SLOT, CHIP_X, CHIP_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return ServerRackBlockEntity.isChip(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		addSlot(new Slot(container, ServerRackBlockEntity.FUEL_SLOT, FUEL_X, FUEL_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return ServerRackBlockEntity.fuelPower(stack) > 0;
			}
		});

		addStandardInventorySlots(inventory, 8, 84);
		addDataSlots(data);
	}

	public float burnFraction() {
		int total = data.get(ServerRackBlockEntity.DATA_BURN_TOTAL);
		return total == 0 ? 0.0f : Mth.clamp((float) data.get(ServerRackBlockEntity.DATA_BURN) / total, 0.0f, 1.0f);
	}

	public int flops() {
		return data.get(ServerRackBlockEntity.DATA_FLOPS);
	}

	public int heat() {
		return data.get(ServerRackBlockEntity.DATA_HEAT);
	}

	public int gridWatts() {
		return data.get(ServerRackBlockEntity.DATA_GRID_WATTS);
	}

	public boolean isGridPowered() {
		return gridWatts() > 0;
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
			if (ServerRackBlockEntity.isBlade(stack)) {
				moved = moveItemStackTo(stack, 0, ServerRackBlockEntity.BLADE_SLOTS, false);
			} else if (ServerRackBlockEntity.isChip(stack)) {
				moved = moveItemStackTo(stack, ServerRackBlockEntity.CHIP_SLOT, ServerRackBlockEntity.CHIP_SLOT + 1, false);
			} else if (ServerRackBlockEntity.fuelPower(stack) > 0) {
				moved = moveItemStackTo(stack, ServerRackBlockEntity.FUEL_SLOT, ServerRackBlockEntity.FUEL_SLOT + 1, false);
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
