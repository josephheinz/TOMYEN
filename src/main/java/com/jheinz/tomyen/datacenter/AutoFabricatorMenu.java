package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 3x3 recipe blueprint grid + output slot + stock limit & auto-export buttons for the AI Auto-Fabricator. */
public class AutoFabricatorMenu extends AbstractContainerMenu {
	public static final int GRID_X = 22;
	public static final int GRID_Y = 24;
	public static final int OUTPUT_X = 104;
	public static final int OUTPUT_Y = 42;

	public static final int BTN_CYCLE_STOCK = 0;
	public static final int BTN_TOGGLE_EXPORT = 1;

	private static final int INV_START = AutoFabricatorBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final @Nullable AutoFabricatorBlockEntity fabricator;
	private final ContainerData data;

	public AutoFabricatorMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(AutoFabricatorBlockEntity.SIZE), null,
				new SimpleContainerData(AutoFabricatorBlockEntity.DATA_COUNT));
	}

	public AutoFabricatorMenu(int containerId, Inventory inventory, Container container,
			@Nullable AutoFabricatorBlockEntity fabricator, ContainerData data) {
		super(DataCenters.AUTO_FABRICATOR_MENU, containerId);
		checkContainerSize(container, AutoFabricatorBlockEntity.SIZE);
		checkContainerDataCount(data, AutoFabricatorBlockEntity.DATA_COUNT);
		this.container = container;
		this.fabricator = fabricator;
		this.data = data;

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				addSlot(new Slot(container, row * 3 + col, GRID_X + col * 18, GRID_Y + row * 18));
			}
		}
		addSlot(new Slot(container, AutoFabricatorBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addStandardInventorySlots(inventory, 8, 96);
		addDataSlots(data);
	}

	public int flops() {
		return (data.get(AutoFabricatorBlockEntity.DATA_FLOPS_HIGH) << 15)
				| (data.get(AutoFabricatorBlockEntity.DATA_FLOPS_LOW) & 0x7FFF);
	}

	public int aiTier() {
		return data.get(AutoFabricatorBlockEntity.DATA_TIER);
	}

	public int targetStock() {
		int idx = Math.floorMod(data.get(AutoFabricatorBlockEntity.DATA_STOCK_PRESET),
				AutoFabricatorBlockEntity.STOCK_PRESETS.length);
		return AutoFabricatorBlockEntity.STOCK_PRESETS[idx];
	}

	public int currentStock() {
		return data.get(AutoFabricatorBlockEntity.DATA_CURRENT_STOCK);
	}

	public boolean isAutoExport() {
		return data.get(AutoFabricatorBlockEntity.DATA_AUTO_EXPORT) != 0;
	}

	public int status() {
		return data.get(AutoFabricatorBlockEntity.DATA_STATUS);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (fabricator == null) {
			return true;
		}
		if (id == BTN_CYCLE_STOCK) {
			fabricator.cycleStockPreset();
			return true;
		}
		if (id == BTN_TOGGLE_EXPORT) {
			fabricator.toggleAutoExport();
			return true;
		}
		return false;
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
			if (!moveItemStackTo(stack, 0, 9, false)) {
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
