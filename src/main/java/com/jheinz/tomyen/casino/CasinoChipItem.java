package com.jheinz.tomyen.casino;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.jheinz.tomyen.datacenter.DataCenters;

/**
 * Physical Casino Chip with an exact 1:1 value in Emeralds ($1, $5, $25, $100, $500, $1,000, or $5,000).
 * <ul>
 *   <li>Use on Casino Tables to bet or stack onto the chip rail.</li>
 *   <li>Use on ANY block surface to place sea-pickle-style 3D chip stacks (Shift+R-Click places the whole stack!).</li>
 * </ul>
 */
public class CasinoChipItem extends Item {
	private final int value;
	private final int colorRgb;

	public CasinoChipItem(int value, int colorRgb, Properties properties) {
		super(properties);
		this.value = value;
		this.colorRgb = colorRgb;
	}

	public int value() {
		return value;
	}

	public int colorRgb() {
		return colorRgb;
	}

	public static int valueOf(ItemStack stack) {
		return stack.getItem() instanceof CasinoChipItem chip ? chip.value() : 0;
	}

	public static boolean isChip(ItemStack stack) {
		return stack.getItem() instanceof CasinoChipItem;
	}

	/** Places sea-pickle-style 3D chip stacks on any solid block surface (or adds to an existing ChipStackBlock!). */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos clicked = context.getClickedPos();
		BlockState clickedState = level.getBlockState(clicked);

		// Never override Casino Table, Cashier Cage, or AI Kiosk clicks
		if (clickedState.getBlock() instanceof AbstractCasinoTableBlock
				|| clickedState.getBlock() instanceof CasinoTablePartBlock
				|| clickedState.is(Casinos.CHIP_CAGE)
				|| clickedState.is(DataCenters.AI_KIOSK)) {
			return InteractionResult.PASS;
		}

		// Clicking an existing ChipStackBlock stacks directly into it (1 chip, or Shift+Click = entire stack!)
		if (clickedState.is(Casinos.CHIP_STACK)) {
			if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer sp)) {
				return InteractionResult.SUCCESS;
			}
			return ChipStackBlock.addHeldToStack(sp, (ServerLevel) level, clicked, context.getItemInHand(), this);
		}

		// Otherwise place into the adjacent replaceable space (or into an existing ChipStackBlock sitting there!)
		BlockPos target = clickedState.canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
		BlockState targetState = level.getBlockState(target);
		if (targetState.is(Casinos.CHIP_STACK)) {
			if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer sp)) {
				return InteractionResult.SUCCESS;
			}
			return ChipStackBlock.addHeldToStack(sp, (ServerLevel) level, target, context.getItemInHand(), this);
		}
		if (!targetState.canBeReplaced()) {
			return InteractionResult.PASS;
		}
		// Require a supporting block underneath so chips don't float in mid-air
		if (level.getBlockState(target.below()).isAir()) {
			return InteractionResult.PASS;
		}

		if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;
		sl.setBlock(target, Casinos.CHIP_STACK.defaultBlockState(), Block.UPDATE_ALL);
		if (sl.getBlockEntity(target) instanceof ChipStackBlockEntity be) {
			ItemStack held = context.getItemInHand();
			int want = sp.isShiftKeyDown() ? held.getCount() : 1;
			int added = be.addChips(DiegeticTableBlockEntity.denomIndex(this.value), want);
			if (added > 0 && !sp.isCreative()) {
				held.shrink(added);
			}
			sl.playSound(null, target, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, 1.55f);
		}
		return InteractionResult.SUCCESS;
	}

	/** Breaks {@code totalValue} into optimal $5K / $1K / $500 / $100 / $25 / $5 / $1 chip stacks and gives them to the player. */
	public static void giveChips(ServerPlayer player, int totalValue) {
		int rem = Math.max(0, totalValue);
		Item[] denoms = {Casinos.CHIP_5000, Casinos.CHIP_1000, Casinos.CHIP_500, Casinos.CHIP_100, Casinos.CHIP_25, Casinos.CHIP_5, Casinos.CHIP_1};
		int[] vals = {5000, 1000, 500, 100, 25, 5, 1};
		for (int i = 0; i < denoms.length && rem > 0; i++) {
			int count = rem / vals[i];
			rem %= vals[i];
			while (count > 0) {
				int batch = Math.min(64, count);
				giveOrDrop(player, new ItemStack(denoms[i], batch));
				count -= batch;
			}
		}
	}

	/** Drops {@code totalValue} in chips at a world position (e.g. when a table is broken). */
	public static void dropChips(ServerLevel level, double x, double y, double z, int totalValue) {
		int rem = Math.max(0, totalValue);
		Item[] denoms = {Casinos.CHIP_5000, Casinos.CHIP_1000, Casinos.CHIP_500, Casinos.CHIP_100, Casinos.CHIP_25, Casinos.CHIP_5, Casinos.CHIP_1};
		int[] vals = {5000, 1000, 500, 100, 25, 5, 1};
		for (int i = 0; i < denoms.length && rem > 0; i++) {
			int count = rem / vals[i];
			rem %= vals[i];
			while (count > 0) {
				int batch = Math.min(64, count);
				Containers.dropItemStack(level, x, y, z, new ItemStack(denoms[i], batch));
				count -= batch;
			}
		}
	}

	/** Exact count of {@code item} that fits cleanly into {@code player}'s 36 main inventory slots. */
	public static int inventoryCapacityFor(ServerPlayer player, Item item) {
		Inventory inv = player.getInventory();
		int maxStack = item.getDefaultMaxStackSize();
		int cap = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack st = inv.getItem(i);
			if (st.isEmpty()) {
				cap += maxStack;
			} else if (st.is(item) && st.getCount() < st.getMaxStackSize()) {
				cap += st.getMaxStackSize() - st.getCount();
			}
		}
		return cap;
	}

	/**
	 * Exact dollar value (<= {@code desired}) that fits cleanly into {@code player}'s 36 inventory slots
	 * when paid out as Emerald Blocks (9 each) + remainder Emeralds (1 each), with ZERO overflow or lost items!
	 */
	public static int maxEmeraldCashout(ServerPlayer player, int desired) {
		if (desired <= 0) return 0;
		Inventory inv = player.getInventory();
		int emptySlots = 0;
		int partialBlocks = 0;
		int partialEmeralds = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack st = inv.getItem(i);
			if (st.isEmpty()) {
				emptySlots++;
			} else if (st.is(Items.EMERALD_BLOCK) && st.getCount() < 64) {
				partialBlocks += 64 - st.getCount();
			} else if (st.is(Items.EMERALD) && st.getCount() < 64) {
				partialEmeralds += 64 - st.getCount();
			}
		}

		// Check if the ENTIRE desired amount fits cleanly
		int blocksNeeded = desired / 9;
		int emNeeded = desired % 9;
		int extraBlocks = Math.max(0, blocksNeeded - partialBlocks);
		int slotsForBlocks = (extraBlocks + 63) / 64;
		int slotsForEm = emNeeded > partialEmeralds ? 1 : 0;
		if (slotsForBlocks + slotsForEm <= emptySlots) {
			return desired;
		}

		// Otherwise fill available space cleanly with pure Emerald Blocks + any existing partial Emerald stack!
		int maxBlocks = partialBlocks + emptySlots * 64;
		int maxLoose = Math.min(8, partialEmeralds);
		long cap = (long) maxBlocks * 9L + maxLoose;
		return (int) Math.min(desired, cap);
	}

	/**
	 * Gives {@code count} Emeralds worth of value (1:1 cashout), ALWAYS packing into Emerald Blocks ({@code count / 9})
	 * plus remainder Emeralds ({@code count % 9})!
	 */
	public static void giveEmeralds(ServerPlayer player, int count) {
		int total = Math.max(0, count);
		int blocks = total / 9;
		int rem = total % 9;
		while (blocks > 0) {
			int batch = Math.min(64, blocks);
			giveOrDrop(player, new ItemStack(Items.EMERALD_BLOCK, batch));
			blocks -= batch;
		}
		while (rem > 0) {
			int batch = Math.min(64, rem);
			giveOrDrop(player, new ItemStack(Items.EMERALD, batch));
			rem -= batch;
		}
	}

	/** Cashes out every Casino Chip in the player's inventory into Emerald Blocks + Emeralds 1:1. Returns total value paid. */
	public static int cashOutAll(ServerPlayer player) {
		Inventory inv = player.getInventory();
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.getItem() instanceof CasinoChipItem chip) {
				total += chip.value() * stack.getCount();
				inv.setItem(i, ItemStack.EMPTY);
			}
		}
		if (total > 0) {
			giveEmeralds(player, total);
		}
		return total;
	}

	public static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		}
	}
}
