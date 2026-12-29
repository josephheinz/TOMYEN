package com.jheinz.tomyen.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 15-slot Cashier Cage Exchange Menu:
 * <ul>
 *   <li>Drop up to 15 stacks of Emeralds ($1), Emerald Blocks ($9), or Casino Chips ($1–$5,000) into the deposit tray.</li>
 *   <li>Click any of the 7 chip denominations ($1, $5, $25, $100, $500, $1K, $5K) in x1 / x10 / MAX mode to mint exact chips!</li>
 *   <li>Click Cash Out to convert deposit credit 1:1 into Emerald Blocks + Emeralds — safely capped to inventory room so
 *       remaining credit stays intact in the tray (zero deleted emeralds, zero floor overflow!).</li>
 * </ul>
 */
public class ChipCageMenu extends AbstractContainerMenu {
	public static final int DEPOSIT_SLOTS = 15;
	public static final int DEPOSIT_COLS = 5;
	public static final int DEPOSIT_ROWS = 3;
	public static final int DEPOSIT_X = 12;
	public static final int DEPOSIT_Y = 32;
	public static final int INV_X = 40;
	public static final int INV_Y = 124;

	public static final int BTN_BUY_X1_BASE = 0;   // 0..6
	public static final int BTN_BUY_X10_BASE = 10; // 10..16
	public static final int BTN_BUY_MAX_BASE = 20; // 20..26
	public static final int BTN_CASH_OUT = 30;

	private final Container deposit = new SimpleContainer(DEPOSIT_SLOTS);
	private final ContainerLevelAccess access;

	public ChipCageMenu(int containerId, Inventory playerInv) {
		this(containerId, playerInv, ContainerLevelAccess.NULL);
	}

	public ChipCageMenu(int containerId, Inventory playerInv, ContainerLevelAccess access) {
		super(Casinos.CHIP_CAGE_MENU, containerId);
		this.access = access;

		for (int row = 0; row < DEPOSIT_ROWS; row++) {
			for (int col = 0; col < DEPOSIT_COLS; col++) {
				int idx = row * DEPOSIT_COLS + col;
				addSlot(new Slot(deposit, idx, DEPOSIT_X + col * 18, DEPOSIT_Y + row * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return itemValue(stack) > 0;
					}
				});
			}
		}

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInv, col, INV_X + col * 18, INV_Y + 58));
		}
	}

	public static int itemValue(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		if (stack.is(Items.EMERALD)) return 1;
		if (stack.is(Items.EMERALD_BLOCK)) return 9;
		if (stack.getItem() instanceof CasinoChipItem chip) return chip.value();
		return 0;
	}

	/** Live total credit ($) currently sitting inside the 15 deposit slots. */
	public int creditValue() {
		long total = 0L;
		for (int i = 0; i < DEPOSIT_SLOTS; i++) {
			ItemStack st = deposit.getItem(i);
			total += (long) itemValue(st) * st.getCount();
		}
		return (int) Math.min(Integer.MAX_VALUE, total);
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (!(player instanceof ServerPlayer sp)) {
			return true;
		}
		int credit = creditValue();
		if (credit <= 0) {
			return false;
		}

		if (buttonId == BTN_CASH_OUT) {
			int payout = CasinoChipItem.maxEmeraldCashout(sp, credit);
			if (payout <= 0) {
				sp.sendOverlayMessage(Component.literal("Inventory full! Clear a slot to cash out Emeralds.")
						.withStyle(ChatFormatting.RED));
				return false;
			}
			if (!deductExact(sp, payout)) {
				return false;
			}
			CasinoChipItem.giveEmeralds(sp, payout);
			playSound(sp, true);
			int blocks = payout / 9;
			int remEm = payout % 9;
			String emStr = blocks > 0
					? blocks + " Emerald Block" + (blocks == 1 ? "" : "s") + (remEm > 0 ? " + " + remEm + " Emerald" + (remEm == 1 ? "" : "s") : "")
					: payout + " Emerald" + (payout == 1 ? "" : "s");
			int left = credit - payout;
			if (left > 0) {
				sp.sendOverlayMessage(Component.literal("Cashed out $" + payout + " -> " + emStr + " ($" + left + " kept in tray!)")
						.withStyle(ChatFormatting.YELLOW));
			} else {
				sp.sendOverlayMessage(Component.literal("Cashed out $" + payout + " -> " + emStr + "!")
						.withStyle(ChatFormatting.AQUA));
			}
			broadcastChanges();
			return true;
		}

		int denomIdx;
		int maxWanted;
		if (buttonId >= BTN_BUY_X1_BASE && buttonId < BTN_BUY_X1_BASE + DiegeticTableBlockEntity.DENOM_COUNT) {
			denomIdx = buttonId - BTN_BUY_X1_BASE;
			maxWanted = 1;
		} else if (buttonId >= BTN_BUY_X10_BASE && buttonId < BTN_BUY_X10_BASE + DiegeticTableBlockEntity.DENOM_COUNT) {
			denomIdx = buttonId - BTN_BUY_X10_BASE;
			maxWanted = 10;
		} else if (buttonId >= BTN_BUY_MAX_BASE && buttonId < BTN_BUY_MAX_BASE + DiegeticTableBlockEntity.DENOM_COUNT) {
			denomIdx = buttonId - BTN_BUY_MAX_BASE;
			maxWanted = Integer.MAX_VALUE;
		} else {
			return false;
		}

		int unitVal = DiegeticTableBlockEntity.DENOM_VALUES[denomIdx];
		Item chipItem = DiegeticTableBlockEntity.denomItem(denomIdx);
		int affordable = credit / unitVal;
		int invSpace = CasinoChipItem.inventoryCapacityFor(sp, chipItem);
		if (invSpace <= 0) {
			sp.sendOverlayMessage(Component.literal("Inventory full! Clear a slot to receive chips.")
					.withStyle(ChatFormatting.RED));
			return false;
		}
		int count = Math.min(Math.min(affordable, maxWanted), invSpace);
		if (count <= 0) {
			return false;
		}

		int cost = count * unitVal;
		if (!deductExact(sp, cost)) {
			return false;
		}

		int rem = count;
		while (rem > 0) {
			int batch = Math.min(64, rem);
			CasinoChipItem.giveOrDrop(sp, new ItemStack(chipItem, batch));
			rem -= batch;
		}
		playSound(sp, false);
		broadcastChanges();
		return true;
	}

	/**
	 * Deducts {@code cost} dollars cleanly from the 15 deposit slots without ever losing a single emerald:
	 * if a larger item (e.g. Emerald Block or $5K chip) must be broken for exact change, puts exact change back
	 * into the deposit tray (or gives/drops overflow safely if all 15 slots are full — NEVER silently deletes!).
	 */
	private boolean deductExact(ServerPlayer sp, int cost) {
		if (creditValue() < cost) return false;
		int rem = cost;

		while (rem > 0) {
			int bestSlot = -1;
			int bestVal = 0;
			for (int i = 0; i < DEPOSIT_SLOTS; i++) {
				ItemStack st = deposit.getItem(i);
				int v = itemValue(st);
				if (v > 0 && v <= rem && v > bestVal) {
					bestVal = v;
					bestSlot = i;
				}
			}
			if (bestSlot < 0) break;
			ItemStack st = deposit.getItem(bestSlot);
			int take = Math.min(st.getCount(), rem / bestVal);
			st.shrink(take);
			rem -= take * bestVal;
			if (st.isEmpty()) deposit.setItem(bestSlot, ItemStack.EMPTY);
		}

		if (rem > 0) {
			int bestSlot = -1;
			int bestVal = Integer.MAX_VALUE;
			for (int i = 0; i < DEPOSIT_SLOTS; i++) {
				ItemStack st = deposit.getItem(i);
				int v = itemValue(st);
				if (v > rem && v < bestVal) {
					bestVal = v;
					bestSlot = i;
				}
			}
			if (bestSlot < 0) return false;
			ItemStack st = deposit.getItem(bestSlot);
			boolean wasBlock = st.is(Items.EMERALD_BLOCK);
			st.shrink(1);
			if (st.isEmpty()) deposit.setItem(bestSlot, ItemStack.EMPTY);
			int change = bestVal - rem;
			putChangeBack(sp, change, wasBlock);
		}
		deposit.setChanged();
		return true;
	}

	private void putChangeBack(ServerPlayer sp, int change, boolean asEmeralds) {
		if (change <= 0) return;
		if (asEmeralds) {
			int blocks = change / 9;
			int ems = change % 9;
			if (blocks > 0) insertIntoDepositOrPlayer(sp, new ItemStack(Items.EMERALD_BLOCK, blocks));
			if (ems > 0) insertIntoDepositOrPlayer(sp, new ItemStack(Items.EMERALD, ems));
		} else {
			int rem = change;
			for (int d = DiegeticTableBlockEntity.DENOM_COUNT - 1; d >= 0 && rem > 0; d--) {
				int v = DiegeticTableBlockEntity.DENOM_VALUES[d];
				int cnt = rem / v;
				rem %= v;
				while (cnt > 0) {
					int batch = Math.min(64, cnt);
					insertIntoDepositOrPlayer(sp, new ItemStack(DiegeticTableBlockEntity.denomItem(d), batch));
					cnt -= batch;
				}
			}
		}
	}

	private void insertIntoDepositOrPlayer(ServerPlayer sp, ItemStack stack) {
		for (int i = 0; i < DEPOSIT_SLOTS && !stack.isEmpty(); i++) {
			ItemStack cur = deposit.getItem(i);
			if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, stack) && cur.getCount() < cur.getMaxStackSize()) {
				int move = Math.min(stack.getCount(), cur.getMaxStackSize() - cur.getCount());
				cur.grow(move);
				stack.shrink(move);
			}
		}
		for (int i = 0; i < DEPOSIT_SLOTS && !stack.isEmpty(); i++) {
			if (deposit.getItem(i).isEmpty()) {
				deposit.setItem(i, stack.copy());
				stack.setCount(0);
			}
		}
		// Never silently discard overflow change if all 15 slots were already occupied!
		if (!stack.isEmpty()) {
			CasinoChipItem.giveOrDrop(sp, stack);
		}
	}

	private void playSound(ServerPlayer sp, boolean cashout) {
		access.execute((lvl, pos) -> {
			if (lvl instanceof ServerLevel sl) {
				sl.playSound(null, pos,
						cashout ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.AMETHYST_BLOCK_CHIME,
						SoundSource.BLOCKS, 0.7f, cashout ? 1.25f : 1.55f);
			}
		});
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack cur = slot.getItem();
		ItemStack copy = cur.copy();
		if (index < DEPOSIT_SLOTS) {
			if (!moveItemStackTo(cur, DEPOSIT_SLOTS, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (itemValue(cur) <= 0 || !moveItemStackTo(cur, 0, DEPOSIT_SLOTS, false)) {
				return ItemStack.EMPTY;
			}
		}
		if (cur.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		clearContainer(player, deposit);
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, Casinos.CHIP_CAGE);
	}
}
