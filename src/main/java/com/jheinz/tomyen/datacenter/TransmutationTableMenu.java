package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Container menu for the AI Transmutation Table: holds the Sample Scan slot (-25% compute cost),
 * Output slot, player inventory, and live telemetry synced via {@link ContainerData}.
 */
public class TransmutationTableMenu extends AbstractContainerMenu {
	public static final int SLOT_SAMPLE_X = 198;
	public static final int SLOT_OUTPUT_X = 330;
	public static final int SLOT_MACHINE_Y = 109;
	public static final int PLAYER_INV_X = 192;
	public static final int PLAYER_INV_Y = 140;

	public static final int BTN_SCAN_SAMPLE = 0;

	private static final int INV_START = TransmutationTableBlockEntity.SIZE;
	private static final int HOTBAR_START = INV_START + 27;
	private static final int INV_END = HOTBAR_START + 9;

	private final Container container;
	private final @Nullable TransmutationTableBlockEntity table;
	private final ContainerData data;

	public TransmutationTableMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(TransmutationTableBlockEntity.SIZE), null,
				new SimpleContainerData(TransmutationTableBlockEntity.DATA_COUNT));
	}

	public TransmutationTableMenu(int containerId, Inventory inventory, Container container,
			@Nullable TransmutationTableBlockEntity table, ContainerData data) {
		super(DataCenters.TRANSMUTATION_TABLE_MENU, containerId);
		checkContainerSize(container, TransmutationTableBlockEntity.SIZE);
		checkContainerDataCount(data, TransmutationTableBlockEntity.DATA_COUNT);
		this.container = container;
		this.table = table;
		this.data = data;

		// Slot 0: Optional non-consumed Sample item (-25% compute cost)
		addSlot(new Slot(container, TransmutationTableBlockEntity.SLOT_SAMPLE, SLOT_SAMPLE_X, SLOT_MACHINE_Y) {
			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});

		// Slot 1: Synthesized output (extract only)
		addSlot(new Slot(container, TransmutationTableBlockEntity.SLOT_OUTPUT, SLOT_OUTPUT_X, SLOT_MACHINE_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});

		addStandardInventorySlots(inventory, PLAYER_INV_X, PLAYER_INV_Y);
		addDataSlots(data);
	}

	public @Nullable TransmutationTableBlockEntity table() {
		return table;
	}

	public @Nullable BlockPos tablePos() {
		return table != null ? table.getBlockPos() : null;
	}

	public int liveFlops() {
		return (data.get(TransmutationTableBlockEntity.DATA_FLOPS_HI) << 15)
				| (data.get(TransmutationTableBlockEntity.DATA_FLOPS_LO) & 0x7FFF);
	}

	public long accumulatedFlopSec() {
		long p0 = data.get(TransmutationTableBlockEntity.DATA_ACCUM_0) & 0x7FFFL;
		long p1 = data.get(TransmutationTableBlockEntity.DATA_ACCUM_1) & 0x7FFFL;
		long p2 = data.get(TransmutationTableBlockEntity.DATA_ACCUM_2) & 0x7FFFL;
		return p0 | (p1 << 15) | (p2 << 30);
	}

	public @Nullable Item targetItem() {
		int rawId = (data.get(TransmutationTableBlockEntity.DATA_TARGET_HI) << 15)
				| (data.get(TransmutationTableBlockEntity.DATA_TARGET_LO) & 0x7FFF);
		if (rawId <= 0) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.byId(rawId);
		return item != Items.AIR && TransmutationCosts.isTransmutable(item) ? item : null;
	}

	public int flags() {
		return data.get(TransmutationTableBlockEntity.DATA_FLAGS);
	}

	public int heat() {
		return data.get(TransmutationTableBlockEntity.DATA_HEAT);
	}

	public boolean isClusterOnline() {
		return (flags() & TransmutationTableBlockEntity.FLAG_ONLINE) != 0;
	}

	public boolean isAlchemyUnlocked() {
		return (flags() & TransmutationTableBlockEntity.FLAG_ALCHEMY_UNLOCKED) != 0;
	}

	public boolean isAutoRepeat() {
		return (flags() & TransmutationTableBlockEntity.FLAG_AUTO_REPEAT) != 0;
	}

	public boolean hasMatchingSample() {
		return (flags() & TransmutationTableBlockEntity.FLAG_SAMPLE_MATCH) != 0;
	}

	public boolean isOutputFull() {
		return (flags() & TransmutationTableBlockEntity.FLAG_OUTPUT_FULL) != 0;
	}

	public boolean isOverheatRisk() {
		return (flags() & TransmutationTableBlockEntity.FLAG_OVERHEAT_RISK) != 0;
	}

	public boolean isWorking() {
		return (flags() & TransmutationTableBlockEntity.FLAG_WORKING) != 0;
	}

	public long effectiveRequiredFlopSec() {
		Item target = targetItem();
		return target != null ? TransmutationCosts.effectiveCostFlopSeconds(target, hasMatchingSample()) : 0L;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (table == null || !(player instanceof ServerPlayer sp)) {
			return true;
		}
		if (id == BTN_SCAN_SAMPLE) {
			table.selectFromSample(sp);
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
			if (!moveItemStackTo(stack, TransmutationTableBlockEntity.SLOT_SAMPLE,
					TransmutationTableBlockEntity.SLOT_SAMPLE + 1, false)) {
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
