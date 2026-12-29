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

/** Interactive menu for the AI Enchantment & Gear Synthesizer. */
public class EnchantSynthesizerMenu extends AbstractContainerMenu {
	public static final int SLOT_TARGET_X = 24;
	public static final int SLOT_DONOR_X = 56;
	public static final int SLOT_Y = 30;

	public static final int BTN_PREV = 0;
	public static final int BTN_NEXT = 1;
	public static final int BTN_IMPRINT = 2;
	public static final int BTN_FUSE = 3;
	public static final int BTN_PURGE = 4;

	private static final int INV_START = EnchantSynthesizerBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final @Nullable EnchantSynthesizerBlockEntity synth;
	private final ContainerData data;

	public EnchantSynthesizerMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(EnchantSynthesizerBlockEntity.SIZE), null,
				new SimpleContainerData(EnchantSynthesizerBlockEntity.DATA_COUNT));
	}

	public EnchantSynthesizerMenu(int containerId, Inventory inventory, Container container,
			@Nullable EnchantSynthesizerBlockEntity synth, ContainerData data) {
		super(DataCenters.ENCHANT_SYNTHESIZER_MENU, containerId);
		checkContainerSize(container, EnchantSynthesizerBlockEntity.SIZE);
		checkContainerDataCount(data, EnchantSynthesizerBlockEntity.DATA_COUNT);
		this.container = container;
		this.synth = synth;
		this.data = data;

		addSlot(new Slot(container, EnchantSynthesizerBlockEntity.SLOT_TARGET, SLOT_TARGET_X, SLOT_Y));
		addSlot(new Slot(container, EnchantSynthesizerBlockEntity.SLOT_DONOR, SLOT_DONOR_X, SLOT_Y));
		addStandardInventorySlots(inventory, 22, 102);
		addDataSlots(data);
	}

	public int flops() {
		return (data.get(EnchantSynthesizerBlockEntity.DATA_FLOPS_HIGH) << 15)
				| (data.get(EnchantSynthesizerBlockEntity.DATA_FLOPS_LOW) & 0x7FFF);
	}

	public int aiTier() {
		return data.get(EnchantSynthesizerBlockEntity.DATA_TIER);
	}

	public int selectedIndex() {
		return Math.floorMod(data.get(EnchantSynthesizerBlockEntity.DATA_SELECTED),
				EnchantSynthesizerBlockEntity.OPTIONS.size());
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (synth == null || !(player instanceof ServerPlayer sp)) {
			return true;
		}
		switch (id) {
			case BTN_PREV -> synth.cycleSelected(-1);
			case BTN_NEXT -> synth.cycleSelected(1);
			case BTN_IMPRINT -> synth.imprintSelected(sp);
			case BTN_FUSE -> synth.fuseItems(sp);
			case BTN_PURGE -> synth.purgeCurses(sp);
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
