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

/** Two arbitrary input items + one AI-synthesized output above the player's inventory. */
public class AiSynthesizerMenu extends AbstractContainerMenu {
	public static final int INPUT_A_X = 36;
	public static final int INPUT_B_X = 62;
	public static final int INPUT_Y = 35;
	public static final int OUTPUT_X = 124;
	public static final int OUTPUT_Y = 35;

	private static final int INV_START = AiSynthesizerBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final ContainerData data;

	public AiSynthesizerMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(AiSynthesizerBlockEntity.SIZE),
				new SimpleContainerData(AiSynthesizerBlockEntity.DATA_COUNT));
	}

	public AiSynthesizerMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
		super(DataCenters.AI_SYNTHESIZER_MENU, containerId);
		checkContainerSize(container, AiSynthesizerBlockEntity.SIZE);
		checkContainerDataCount(data, AiSynthesizerBlockEntity.DATA_COUNT);
		this.container = container;
		this.data = data;

		addSlot(new Slot(container, AiSynthesizerBlockEntity.INPUT_A, INPUT_A_X, INPUT_Y));
		addSlot(new Slot(container, AiSynthesizerBlockEntity.INPUT_B, INPUT_B_X, INPUT_Y));
		addSlot(new Slot(container, AiSynthesizerBlockEntity.OUTPUT, OUTPUT_X, OUTPUT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addStandardInventorySlots(inventory, 8, 84);
		addDataSlots(data);
	}

	public int progress() {
		return data.get(AiSynthesizerBlockEntity.DATA_PROGRESS);
	}

	public int modelTier() {
		return data.get(AiSynthesizerBlockEntity.DATA_TIER);
	}

	public boolean isHallucinating() {
		return data.get(AiSynthesizerBlockEntity.DATA_HALLUCINATING) != 0;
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
			if (!moveItemStackTo(stack, 0, 2, false)) {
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
