package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.bank.CardHolder;
import com.jheinz.tomyen.bank.DebitCardItem;
import com.jheinz.tomyen.bank.VaultContainer;
import com.jheinz.tomyen.bank.Vaults;

/**
 * 15-slot Cashier Cage Exchange Menu with full Debit Card support:
 * <ul>
 *   <li>Drop up to 15 stacks of Emeralds ($1), Emerald Blocks ($9), or Casino Chips ($1–$5,000) into the deposit tray.</li>
 *   <li>Optional Debit Card slot (or keep a linked Debit Card anywhere in your inventory!) lets you buy chips directly
 *       from your bank vault OR deposit chips/emeralds from the tray straight into your Debit Card vault 1:1.</li>
 *   <li>Click any of the 7 chip denominations ($1, $5, $25, $100, $500, $1K, $5K) in x1 / x10 / MAX mode to mint exact chips!</li>
 *   <li>Click Cash Out to convert deposit credit 1:1 into Emerald Blocks + Emeralds — safely capped to inventory room.</li>
 * </ul>
 */
public class ChipCageMenu extends AbstractContainerMenu {
	public static final int DEPOSIT_SLOTS = 15;
	public static final int CARD_SLOT = 15;
	public static final int TOTAL_CAGE_SLOTS = 16;

	public static final int DEPOSIT_COLS = 5;
	public static final int DEPOSIT_ROWS = 3;
	public static final int DEPOSIT_X = 12;
	public static final int DEPOSIT_Y = 32;
	public static final int CARD_X = 12;
	public static final int CARD_Y = 92;
	public static final int INV_X = 48;
	public static final int INV_Y = 128;

	public static final int BTN_BUY_X1_BASE = 0;   // 0..6
	public static final int BTN_BUY_X10_BASE = 10; // 10..16
	public static final int BTN_BUY_MAX_BASE = 20; // 20..26
	public static final int BTN_CASH_OUT = 30;
	public static final int BTN_DEPOSIT_CARD = 31;

	public static final int CARD_NONE = 0;
	public static final int CARD_UNLINKED = 1;
	public static final int CARD_OFFLINE = 2;
	public static final int CARD_ACTIVE = 3;

	private final Container deposit = new SimpleContainer(DEPOSIT_SLOTS);
	private final Container cardContainer = new SimpleContainer(1);
	private final ContainerLevelAccess access;
	private final Player player;
	private final ContainerData syncedData;

	public ChipCageMenu(int containerId, Inventory playerInv) {
		this(containerId, playerInv, ContainerLevelAccess.NULL, new SimpleContainerData(3));
	}

	public ChipCageMenu(int containerId, Inventory playerInv, ContainerLevelAccess access) {
		this(containerId, playerInv, access, null);
	}

	private ChipCageMenu(int containerId, Inventory playerInv, ContainerLevelAccess access, @Nullable ContainerData clientData) {
		super(Casinos.CHIP_CAGE_MENU, containerId);
		this.access = access;
		this.player = playerInv.player;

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

		// Slot 15: Optional Debit Card slot (also auto-detects any linked Debit Card in the player's inventory!)
		addSlot(new Slot(cardContainer, 0, CARD_X, CARD_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof DebitCardItem;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInv, col, INV_X + col * 18, INV_Y + 58));
		}

		if (clientData != null) {
			this.syncedData = clientData;
		} else {
			this.syncedData = new ContainerData() {
				@Override
				public int get(int index) {
					int bal = liveServerCardBalance();
					return switch (index) {
						case 0 -> liveServerCardStatus();
						case 1 -> bal & 0xFFFF;
						case 2 -> (bal >>> 16) & 0x7FFF;
						default -> 0;
					};
				}

				@Override
				public void set(int index, int value) {
				}

				@Override
				public int getCount() {
					return 3;
				}
			};
		}
		addDataSlots(this.syncedData);
	}

	public static int itemValue(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		if (stack.is(Items.EMERALD)) return 1;
		if (stack.is(Items.EMERALD_BLOCK)) return 9;
		if (stack.getItem() instanceof CasinoChipItem chip) return chip.value();
		return 0;
	}

	/** Finds the active Debit Card: explicit Card Slot first, then player's offhand/inventory. */
	public ItemStack activeDebitCard() {
		ItemStack inSlot = cardContainer.getItem(0);
		if (inSlot.getItem() instanceof DebitCardItem) {
			return inSlot;
		}
		return findLinkedDebitCard(player);
	}

	/** Finds the first linked Debit Card in a player's offhand or inventory (or first unlinked card if none linked). */
	public static ItemStack findLinkedDebitCard(Player player) {
		ItemStack off = player.getOffhandItem();
		if (off.getItem() instanceof DebitCardItem && DebitCardItem.holder(off) != null) {
			return off;
		}
		ItemStack unlinked = ItemStack.EMPTY;
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.getItem() instanceof DebitCardItem) {
				if (DebitCardItem.holder(st) != null) {
					return st;
				}
				if (unlinked.isEmpty()) {
					unlinked = st;
				}
			}
		}
		if (unlinked.isEmpty() && off.getItem() instanceof DebitCardItem) {
			return off;
		}
		return unlinked;
	}

	private int liveServerCardStatus() {
		ItemStack card = activeDebitCard();
		if (card.isEmpty()) return CARD_NONE;
		CardHolder holder = DebitCardItem.holder(card);
		if (holder == null) return CARD_UNLINKED;
		return Vaults.find(holder.id()) != null ? CARD_ACTIVE : CARD_OFFLINE;
	}

	private int liveServerCardBalance() {
		ItemStack card = activeDebitCard();
		if (card.isEmpty()) return 0;
		CardHolder holder = DebitCardItem.holder(card);
		if (holder == null) return 0;
		VaultContainer vault = Vaults.find(holder.id());
		return vault == null ? 0 : Vaults.emeralds(vault);
	}

	/** Synced status of the active Debit Card (client-safe). */
	public int cardStatus() {
		return syncedData.get(0);
	}

	/** Synced bank vault balance ($) of the active Debit Card (0 if none/offline; client-safe). */
	public int cardBalance() {
		if (cardStatus() != CARD_ACTIVE) {
			return 0;
		}
		return (syncedData.get(1) & 0xFFFF) | ((syncedData.get(2) & 0x7FFF) << 16);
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

	/** Combined buying power ($) from the 15-slot deposit tray plus an active linked Debit Card. */
	public int totalBuyingPower() {
		long total = (long) creditValue() + (long) cardBalance();
		return (int) Math.min(Integer.MAX_VALUE, total);
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (!(player instanceof ServerPlayer sp)) {
			return true;
		}
		int trayCredit = creditValue();

		if (buttonId == BTN_CASH_OUT) {
			if (trayCredit <= 0) {
				return false;
			}
			int payout = CasinoChipItem.maxEmeraldCashout(sp, trayCredit);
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
			int left = trayCredit - payout;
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

		if (buttonId == BTN_DEPOSIT_CARD) {
			if (trayCredit <= 0) {
				return false;
			}
			ItemStack card = activeDebitCard();
			if (card.isEmpty()) {
				sp.sendOverlayMessage(Component.literal("No Debit Card found! Put one in the Card slot or inventory.")
						.withStyle(ChatFormatting.RED));
				return false;
			}
			CardHolder holder = DebitCardItem.holder(card);
			if (holder == null) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.bank.debit_unlinked")
						.withStyle(ChatFormatting.YELLOW));
				return false;
			}
			VaultContainer vault = Vaults.find(holder.id());
			if (vault == null) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.bank.debit_offline", holder.name())
						.withStyle(ChatFormatting.RED));
				return false;
			}
			int fit = Vaults.maxDepositCapacity(vault, trayCredit);
			if (fit <= 0) {
				sp.sendOverlayMessage(Component.literal("Bank vault is full! Free space at an ATM to deposit more.")
						.withStyle(ChatFormatting.RED));
				return false;
			}
			if (!deductExact(sp, fit)) {
				return false;
			}
			Vaults.deposit(vault, fit);
			playSound(sp, true);
			int newBal = Vaults.emeralds(vault);
			int left = trayCredit - fit;
			if (left > 0) {
				sp.sendOverlayMessage(Component.literal("Deposited $" + fit + " to Debit Card (Vault: $" + newBal + ", $" + left + " kept in tray!)")
						.withStyle(ChatFormatting.YELLOW));
			} else if (sp.getUUID().equals(holder.id())) {
				sp.sendOverlayMessage(Component.literal("Deposited $" + fit + " to Debit Card! (Vault: $" + newBal + ")")
						.withStyle(ChatFormatting.GREEN));
			} else {
				sp.sendOverlayMessage(Component.literal("Deposited $" + fit + " to " + holder.name() + "'s Debit Card!")
						.withStyle(ChatFormatting.GREEN));
				vault.owner().sendOverlayMessage(Component.literal(sp.getName().getString() + " deposited $" + fit + " into your vault! (Vault: $" + newBal + ")")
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

		int bankBal = liveServerCardBalance();
		long totalCredit = (long) trayCredit + (long) bankBal;
		if (totalCredit <= 0L) {
			return false;
		}

		int unitVal = DiegeticTableBlockEntity.DENOM_VALUES[denomIdx];
		Item chipItem = DiegeticTableBlockEntity.denomItem(denomIdx);
		int affordable = (int) Math.min(Integer.MAX_VALUE, totalCredit / unitVal);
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

		long totalCostL = (long) count * unitVal;
		if (totalCostL > Integer.MAX_VALUE) {
			count = Integer.MAX_VALUE / unitVal;
			totalCostL = (long) count * unitVal;
		}
		int cost = (int) totalCostL;
		int fromTray = Math.min(cost, trayCredit);
		int fromCard = cost - fromTray;

		CardHolder holder = null;
		if (fromCard > 0) {
			ItemStack card = activeDebitCard();
			holder = card.isEmpty() ? null : DebitCardItem.holder(card);
			if (holder == null || !Vaults.canWithdraw(holder.id(), fromCard)) {
				return false;
			}
		}

		if (fromTray > 0 && !deductExact(sp, fromTray)) {
			return false;
		}
		if (fromCard > 0 && holder != null) {
			Vaults.charge(holder, fromCard, sp);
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
		if (index < TOTAL_CAGE_SLOTS) {
			if (!moveItemStackTo(cur, TOTAL_CAGE_SLOTS, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (cur.getItem() instanceof DebitCardItem) {
			if (!moveItemStackTo(cur, CARD_SLOT, CARD_SLOT + 1, false)) {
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
		clearContainer(player, cardContainer);
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, Casinos.CHIP_CAGE);
	}
}
