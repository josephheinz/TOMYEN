package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Stores up to 9 generated AI Slop items, printing faster as connected cluster FLOPS rise. */
public class SlopMillBlockEntity extends BaseContainerBlockEntity {
	public static final int SIZE = 9;
	private static final int PROGRESS_GOAL = 200;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int progress;

	public SlopMillBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.SLOP_MILL_ENTITY, pos, state);
	}

	public int progressPercent() {
		return Math.min(100, (progress * 100) / PROGRESS_GOAL);
	}

	public int collectAll(ServerPlayer player) {
		int count = 0;
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = items.get(i);
			if (!stack.isEmpty()) {
				count += stack.getCount();
				DataCenters.giveOrDrop(player, stack.copy());
				items.set(i, ItemStack.EMPTY);
			}
		}
		if (count > 0) {
			setChanged();
			player.level().playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.2f);
		}
		return count;
	}

	private boolean hasEmptySlot() {
		for (int i = 0; i < SIZE; i++) {
			if (items.get(i).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SlopMillBlockEntity mill) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 10 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 32.0);
		boolean running = cluster != null && cluster.stats().isOnline() && mill.hasEmptySlot();
		if (state.getValue(SlopMillBlock.RUNNING) != running) {
			level.setBlock(pos, state.setValue(SlopMillBlock.RUNNING, running), Block.UPDATE_ALL);
		}
		if (!running) {
			return;
		}
		ClusterStats stats = cluster.stats();
		int speed = Math.max(8, Math.min(60, stats.flops() / 2));
		mill.progress += speed;
		if (mill.progress >= PROGRESS_GOAL) {
			mill.progress = 0;
			ItemStack slop = SlopEconomy.createSlopItem(stats.modelTier(), serverLevel.getRandom());
			for (int i = 0; i < SIZE; i++) {
				if (mill.items.get(i).isEmpty()) {
					mill.items.set(i, slop);
					break;
				}
			}
			mill.setChanged();
			serverLevel.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
					6, 0.25, 0.2, 0.25, 0.02);
			serverLevel.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.5f, 1.4f);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		progress = input.getIntOr("progress", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("progress", progress);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.tomyen.slop_mill");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return net.minecraft.world.inventory.ChestMenu.threeRows(containerId, inventory, this);
	}
}
