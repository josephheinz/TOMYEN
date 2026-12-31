package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.item.Items;

/**
 * 27-slot paged Smart Storage Core menu. Clicking a slot pulls that stack straight out of its linked chest;
 * shift-clicking from your inventory deposits directly into the network. Buttons 0/1 flip pages, Button 2 auto-sorts!
 */
public class StorageCoreMenu extends AbstractContainerMenu {
	public static final int VIEW_SLOTS = 27;
	public static final int BTN_PREV = 0;
	public static final int BTN_NEXT = 1;
	public static final int BTN_SORT_IN = 2;

	private record SlotRef(Container container, int slotIndex) {
	}

	private final @Nullable StorageCoreBlockEntity core;
	private final SimpleContainer view = new SimpleContainer(VIEW_SLOTS);
	private final List<SlotRef> currentRefs = new ArrayList<>();
	private final ContainerData pageData = new SimpleContainerData(3); // page, totalPages, totalItems
	private int page;

	public StorageCoreMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null);
	}

	public StorageCoreMenu(int containerId, Inventory inventory, @Nullable StorageCoreBlockEntity core) {
		super(DataCenters.STORAGE_CORE_MENU, containerId);
		this.core = core;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int idx = row * 9 + col;
				addSlot(new Slot(view, idx, 8 + col * 18, 20 + row * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return false;
					}

					@Override
					public void onTake(Player player, ItemStack stack) {
						super.onTake(player, stack);
						pullFromBacking(idx, player);
					}
				});
			}
		}
		addStandardInventorySlots(inventory, 8, 94);
		addDataSlots(pageData);
		refreshView();
	}

	public int page() {
		return pageData.get(0);
	}

	public int totalPages() {
		return Math.max(1, pageData.get(1));
	}

	public int totalStacks() {
		return pageData.get(2);
	}

	private void refreshView() {
		if (core == null) {
			return;
		}
		List<SlotRef> all = new ArrayList<>();
		for (Container c : core.linkedContainers()) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				if (!c.getItem(i).isEmpty()) {
					all.add(new SlotRef(c, i));
				}
			}
		}
		int totalPages = Math.max(1, (all.size() + VIEW_SLOTS - 1) / VIEW_SLOTS);
		page = Math.max(0, Math.min(page, totalPages - 1));
		pageData.set(0, page);
		pageData.set(1, totalPages);
		pageData.set(2, all.size());

		currentRefs.clear();
		int start = page * VIEW_SLOTS;
		for (int i = 0; i < VIEW_SLOTS; i++) {
			int idx = start + i;
			if (idx < all.size()) {
				SlotRef ref = all.get(idx);
				currentRefs.add(ref);
				view.setItem(i, ref.container().getItem(ref.slotIndex()).copy());
			} else {
				currentRefs.add(null);
				view.setItem(i, ItemStack.EMPTY);
			}
		}
		broadcastChanges();
	}

	private void pullFromBacking(int viewIndex, Player player) {
		if (core == null || viewIndex < 0 || viewIndex >= currentRefs.size()) {
			return;
		}
		SlotRef ref = currentRefs.get(viewIndex);
		if (ref != null) {
			// Preserve any un-taken remainder (e.g., right-click half-stack split or partial shift-click withdraw)!
			ItemStack remaining = view.getItem(viewIndex);
			ref.container().setItem(ref.slotIndex(), remaining.isEmpty() ? ItemStack.EMPTY : remaining.copy());
			ref.container().setChanged();
			if (core.isHallucinating() && player instanceof ServerPlayer sp && sp.getRandom().nextInt(5) == 0) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.storage_hallucinate")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				sp.getInventory().add(new ItemStack(Items.POISONOUS_POTATO));
			}
		}
		refreshView();
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (core == null) {
			return true;
		}
		switch (buttonId) {
			case BTN_PREV -> {
				page = Math.max(0, page - 1);
				refreshView();
			}
			case BTN_NEXT -> {
				page++;
				refreshView();
			}
			case BTN_SORT_IN -> {
				if (player instanceof ServerPlayer sp) {
					int moved = core.depositMatching(sp);
					sp.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.storage_sorted", moved)
							.withStyle(ChatFormatting.AQUA));
				}
				refreshView();
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return core == null || (!core.isRemoved()
				&& player.distanceToSqr(core.getBlockPos().getX() + 0.5, core.getBlockPos().getY() + 0.5,
				core.getBlockPos().getZ() + 0.5) <= 64.0);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		if (index < VIEW_SLOTS) {
			if (core == null) {
				return ItemStack.EMPTY;
			}
			if (!moveItemStackTo(stack, VIEW_SLOTS, VIEW_SLOTS + 36, true)) {
				return ItemStack.EMPTY;
			}
			pullFromBacking(index, player);
			// Return EMPTY after one atomic pull so doClick's while-loop never chains into refreshed slots or hangs.
			return ItemStack.EMPTY;
		} else {
			if (core == null) {
				return ItemStack.EMPTY;
			}
			if (core.depositStack(stack)) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
			refreshView();
			return ItemStack.EMPTY;
		}
	}
}
