package com.jheinz.tomyen.datacenter;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the Data Center Fiber Power Generator: Fuel input slot (hopper-friendly),
 * Empty container output slot, optional permanent Core slot (Alien Reactor / Fusion Core),
 * and live Watt / Watt-hour telemetry.
 */
public class FiberPowerGeneratorMenu extends AbstractContainerMenu {
	public static final int FUEL_X = 28;
	public static final int EMPTY_X = 80;
	public static final int CORE_X = 132;
	public static final int SLOT_Y = 76;

	public static final int INV_X = 8;
	public static final int INV_Y = 114;

	private static final int INV_START = FiberPowerGeneratorBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final ContainerData data;

	public FiberPowerGeneratorMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(FiberPowerGeneratorBlockEntity.SIZE),
				new SimpleContainerData(FiberPowerGeneratorBlockEntity.DATA_COUNT));
	}

	public FiberPowerGeneratorMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
		super(DataCenters.FIBER_POWER_GENERATOR_MENU, containerId);
		checkContainerSize(container, FiberPowerGeneratorBlockEntity.SIZE);
		checkContainerDataCount(data, FiberPowerGeneratorBlockEntity.DATA_COUNT);
		this.container = container;
		this.data = data;

		// Slot 0: Fuel Input
		addSlot(new Slot(container, FiberPowerGeneratorBlockEntity.SLOT_FUEL, FUEL_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return FiberPowerGeneratorBlockEntity.fuelWattHours(stack) > 0L;
			}
		});

		// Slot 1: Empty Container Output (extract only)
		addSlot(new Slot(container, FiberPowerGeneratorBlockEntity.SLOT_EMPTY_OUT, EMPTY_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});

		// Slot 2: Permanent Reactor Core (Alien Reactor / Fusion Core)
		addSlot(new Slot(container, FiberPowerGeneratorBlockEntity.SLOT_CORE, CORE_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return FiberPowerGeneratorBlockEntity.isValidCore(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});

		addStandardInventorySlots(inventory, INV_X, INV_Y);
		addDataSlots(data);
	}

	public int bufferWh() {
		return (data.get(FiberPowerGeneratorBlockEntity.DATA_BUFFER_WH_HI) << 15)
				| (data.get(FiberPowerGeneratorBlockEntity.DATA_BUFFER_WH_LO) & 0x7FFF);
	}

	public int drawWatts() {
		return (data.get(FiberPowerGeneratorBlockEntity.DATA_DRAW_W_HI) << 15)
				| (data.get(FiberPowerGeneratorBlockEntity.DATA_DRAW_W_LO) & 0x7FFF);
	}

	public int capacityWatts() {
		return (data.get(FiberPowerGeneratorBlockEntity.DATA_CAP_W_HI) << 15)
				| (data.get(FiberPowerGeneratorBlockEntity.DATA_CAP_W_LO) & 0x7FFF);
	}

	public int passiveCoreWatts() {
		return data.get(FiberPowerGeneratorBlockEntity.DATA_PASSIVE_W);
	}

	public int totalWh() {
		return (data.get(FiberPowerGeneratorBlockEntity.DATA_TOTAL_WH_HI) << 15)
				| (data.get(FiberPowerGeneratorBlockEntity.DATA_TOTAL_WH_LO) & 0x7FFF);
	}

	public int flags() {
		return data.get(FiberPowerGeneratorBlockEntity.DATA_FLAGS);
	}

	public boolean isActive() {
		return (flags() & FiberPowerGeneratorBlockEntity.FLAG_ACTIVE) != 0;
	}

	public boolean hasCore() {
		return (flags() & FiberPowerGeneratorBlockEntity.FLAG_HAS_CORE) != 0;
	}

	public boolean isClusterLinked() {
		return (flags() & FiberPowerGeneratorBlockEntity.FLAG_CLUSTER_LINKED) != 0;
	}

	public boolean isNoFuel() {
		return (flags() & FiberPowerGeneratorBlockEntity.FLAG_NO_FUEL) != 0;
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
			if (FiberPowerGeneratorBlockEntity.isValidCore(stack)) {
				moved = moveItemStackTo(stack, FiberPowerGeneratorBlockEntity.SLOT_CORE,
						FiberPowerGeneratorBlockEntity.SLOT_CORE + 1, false);
			} else if (FiberPowerGeneratorBlockEntity.fuelWattHours(stack) > 0L) {
				moved = moveItemStackTo(stack, FiberPowerGeneratorBlockEntity.SLOT_FUEL,
						FiberPowerGeneratorBlockEntity.SLOT_FUEL + 1, false);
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
