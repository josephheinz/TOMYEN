package com.jheinz.tomyen.casino;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Stores up to {@value #MAX_CHIPS} physical Casino Chips placed on any block in sea-pickle-style 3D barrels
 * (exact order & denominations preserved, zero auto-conversion!).
 */
public class ChipStackBlockEntity extends BlockEntity {
	public static final int MAX_CHIPS = 128; // 4 barrels x 32 chips tall!

	/** Ordered list of chip denomination indices (0=$1 .. 6=$5,000), bottom-to-top. */
	private int[] chips = new int[0];

	public ChipStackBlockEntity(BlockPos pos, BlockState state) {
		super(Casinos.CHIP_STACK_ENTITY, pos, state);
	}

	public int count() {
		return chips.length;
	}

	public int[] chipsCopy() {
		return chips.clone();
	}

	public int topDenom() {
		return chips.length > 0 ? chips[chips.length - 1] : 0;
	}

	/** Number of active sea-pickle barrels (1..4) currently displayed for {@code chips.length}. */
	public int barrelCount() {
		int n = chips.length;
		if (n <= 16) return 1;
		if (n <= 32) return 2;
		if (n <= 48) return 3;
		return 4;
	}

	/** Tallest barrel height in chip count (used to size the dynamic block VoxelShape!). */
	public int maxBarrelHeight() {
		int n = chips.length;
		if (n <= 0) return 1;
		if (n <= 16) return n;
		if (n <= 64) return 16;
		return (n + 3) / 4; // 17..32 chips per barrel across all 4 barrels
	}

	/** Adds up to {@code amount} chips of {@code denomIdx}. Returns how many were actually added. */
	public int addChips(int denomIdx, int amount) {
		int room = MAX_CHIPS - chips.length;
		int add = Math.min(room, Math.max(0, amount));
		if (add <= 0) return 0;
		int[] next = new int[chips.length + add];
		System.arraycopy(chips, 0, next, 0, chips.length);
		for (int i = chips.length; i < next.length; i++) {
			next[i] = denomIdx;
		}
		chips = next;
		sync();
		return add;
	}

	/** Pops the top chip (LIFO) and returns its denomination index, or {@code -1} if empty. */
	public int popTopChip() {
		if (chips.length == 0) return -1;
		int top = chips[chips.length - 1];
		int[] next = new int[chips.length - 1];
		System.arraycopy(chips, 0, next, 0, next.length);
		chips = next;
		if (chips.length == 0 && level instanceof ServerLevel sl) {
			sl.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		} else {
			sync();
		}
		return top;
	}

	/** Gives ALL stored chips in their exact denominations to {@code player} and removes the block. */
	public void giveAllTo(ServerPlayer player) {
		int[] totals = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		for (int d : chips) {
			if (d >= 0 && d < totals.length) totals[d]++;
		}
		chips = new int[0];
		for (int d = totals.length - 1; d >= 0; d--) {
			int rem = totals[d];
			while (rem > 0) {
				int batch = Math.min(64, rem);
				CasinoChipItem.giveOrDrop(player, new ItemStack(DiegeticTableBlockEntity.denomItem(d), batch));
				rem -= batch;
			}
		}
		if (level instanceof ServerLevel sl) {
			sl.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	/** Drops ALL stored chips in their exact denominations into the world when broken. */
	public void dropAll(ServerLevel level, BlockPos pos) {
		int[] totals = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		for (int d : chips) {
			if (d >= 0 && d < totals.length) totals[d]++;
		}
		chips = new int[0];
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 0.25;
		double z = pos.getZ() + 0.5;
		for (int d = totals.length - 1; d >= 0; d--) {
			int rem = totals[d];
			while (rem > 0) {
				int batch = Math.min(64, rem);
				Containers.dropItemStack(level, x, y, z, new ItemStack(DiegeticTableBlockEntity.denomItem(d), batch));
				rem -= batch;
			}
		}
	}

	public void sync() {
		setChanged();
		if (level instanceof ServerLevel sl) {
			sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putIntArray("chips", chips);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		int[] loaded = input.getIntArray("chips").orElse(new int[0]);
		int len = Math.min(MAX_CHIPS, loaded.length);
		chips = new int[len];
		System.arraycopy(loaded, 0, chips, 0, len);
	}
}
