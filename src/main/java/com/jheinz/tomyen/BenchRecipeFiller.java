package com.jheinz.tomyen;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.foundry.FoundryMenu;
import com.jheinz.tomyen.industry.RefineryMenu;
import com.jheinz.tomyen.station.WeaponStationMenu;

/**
 * Server-side handler for clicking a recipe inside any custom TOMYEN workbench's Recipe Book:
 * safely returns existing input items to the player's inventory, then pulls 1 craft (or a full stack on Shift-Click)
 * of the requested ingredients into the bench's input slots.
 */
public final class BenchRecipeFiller {
	private BenchRecipeFiller() {
	}

	public static void handle(ServerPlayer player, ModNetworking.FillBenchRecipe payload) {
		AbstractContainerMenu menu = player.containerMenu;
		if (menu == null || menu.containerId != payload.containerId() || !menu.stillValid(player)) {
			return;
		}

		int inputSlots = allowedInputSlots(menu);
		if (inputSlots <= 0) {
			return;
		}

		List<Identifier> ids = payload.itemIds();
		List<Integer> counts = payload.counts();
		if (ids.isEmpty() || ids.size() != counts.size() || ids.size() > inputSlots) {
			return;
		}

		Item[] items = new Item[ids.size()];
		int[] perCraft = new int[ids.size()];
		for (int i = 0; i < ids.size(); i++) {
			Item item = BuiltInRegistries.ITEM.getValue(ids.get(i));
			int count = counts.get(i);
			if (item == null || item == Items.AIR || count <= 0 || count > 64) {
				return;
			}
			items[i] = item;
			perCraft[i] = count;
		}

		// Step 1: Return existing input slot contents back into player inventory before refilling.
		Inventory inv = player.getInventory();
		for (int i = 0; i < inputSlots; i++) {
			Slot slot = menu.getSlot(i);
			if (slot.hasItem()) {
				ItemStack existing = slot.getItem().copy();
				slot.setByPlayer(ItemStack.EMPTY);
				inv.placeItemBackInInventory(existing, Prediction.SERVER_ONLY);
			}
		}

		// Step 2: Determine how many crafts we can afford (1 on normal click, max stack on Shift-Click).
		int maxCrafts = payload.shift() ? 64 : 1;
		for (int i = 0; i < items.length; i++) {
			int totalNeededPerCraft = 0;
			for (int j = 0; j < items.length; j++) {
				if (items[j] == items[i]) {
					totalNeededPerCraft += perCraft[j];
				}
			}
			int have = countInInventory(inv, items[i]);
			int affordable = have / Math.max(1, totalNeededPerCraft);
			int stackCap = new ItemStack(items[i]).getMaxStackSize() / perCraft[i];
			maxCrafts = Math.min(maxCrafts, Math.min(affordable, Math.max(1, stackCap)));
		}

		if (maxCrafts <= 0) {
			menu.broadcastChanges();
			return;
		}

		// Step 3: Pull items from the player's inventory into each target input slot.
		for (int i = 0; i < items.length; i++) {
			Slot target = menu.getSlot(i);
			int want = perCraft[i] * maxCrafts;
			ItemStack placed = takeFromInventory(inv, items[i], want, target);
			if (!placed.isEmpty()) {
				target.setByPlayer(placed);
			}
		}

		menu.broadcastChanges();
	}

	private static int allowedInputSlots(AbstractContainerMenu menu) {
		if (menu instanceof WeaponStationMenu) return WeaponStationMenu.INPUT_COUNT;
		if (menu instanceof FoundryMenu) return 2;
		if (menu instanceof RefineryMenu) return 3;
		return 0;
	}

	private static int countInInventory(Inventory inv, Item item) {
		int total = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) {
				total += s.getCount();
			}
		}
		return total;
	}

	private static ItemStack takeFromInventory(Inventory inv, Item item, int amount, Slot targetSlot) {
		ItemStack result = ItemStack.EMPTY;
		int remaining = amount;
		for (int i = 0; i < Inventory.INVENTORY_SIZE && remaining > 0; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.is(item) || !targetSlot.mayPlace(stack)) {
				continue;
			}
			if (!result.isEmpty() && !ItemStack.isSameItemSameComponents(result, stack)) {
				continue;
			}
			int take = Math.min(remaining, stack.getCount());
			if (result.isEmpty()) {
				result = stack.copyWithCount(take);
			} else {
				result.grow(take);
			}
			stack.shrink(take);
			remaining -= take;
		}
		return result;
	}
}
