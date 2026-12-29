package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Indexes nearby chests and barrels for unified browsing, withdrawal and auto-sorting. */
public class StorageCoreBlockEntity extends BlockEntity implements MenuProvider {
	private boolean online;
	private boolean hallucinating;
	private int radius = 16;

	public StorageCoreBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.STORAGE_CORE_ENTITY, pos, state);
	}

	public boolean isOnline() {
		return online;
	}

	public boolean isHallucinating() {
		return hallucinating;
	}

	public List<Container> linkedContainers() {
		List<Container> list = new ArrayList<>();
		if (!(level instanceof ServerLevel serverLevel)) {
			return list;
		}
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -6; dy <= 6; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					BlockPos p = worldPosition.offset(dx, dy, dz);
					if (!serverLevel.isLoaded(p)) {
						continue;
					}
					BlockEntity be = serverLevel.getBlockEntity(p);
					if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
						list.add((Container) be);
					}
				}
			}
		}
		return list;
	}

	/** Deposits one stack into the first linked chest that has a matching item or open slot. */
	public boolean depositStack(ItemStack stack) {
		List<Container> containers = linkedContainers();
		// First pass: merge into chests that already hold this item.
		for (Container c : containers) {
			boolean containsSame = false;
			for (int i = 0; i < c.getContainerSize(); i++) {
				if (ItemStack.isSameItemSameComponents(c.getItem(i), stack)) {
					containsSame = true;
					break;
				}
			}
			if (containsSame && insertInto(c, stack)) {
				return true;
			}
		}
		// Second pass: any empty slot.
		for (Container c : containers) {
			if (insertInto(c, stack)) {
				return true;
			}
		}
		return false;
	}

	private static boolean insertInto(Container c, ItemStack stack) {
		for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
			ItemStack slot = c.getItem(i);
			if (slot.isEmpty()) {
				c.setItem(i, stack.copy());
				stack.setCount(0);
				c.setChanged();
				return true;
			} else if (ItemStack.isSameItemSameComponents(slot, stack) && slot.getCount() < slot.getMaxStackSize()) {
				int move = Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount());
				slot.grow(move);
				stack.shrink(move);
				c.setChanged();
				if (stack.isEmpty()) {
					return true;
				}
			}
		}
		return stack.isEmpty();
	}

	/** Auto-deposits player inventory items (excluding hotbar) into matching linked chests. */
	public int depositMatching(ServerPlayer player) {
		int moved = 0;
		Inventory inv = player.getInventory();
		for (int i = 9; i < 36; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty()) {
				int before = stack.getCount();
				if (depositStack(stack)) {
					moved += before;
					inv.setItem(i, ItemStack.EMPTY);
				} else if (stack.getCount() < before) {
					moved += (before - stack.getCount());
				}
			}
		}
		return moved;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, StorageCoreBlockEntity core) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 40.0);
		core.online = cluster != null && cluster.stats().isOnline();
		core.hallucinating = core.online && cluster.stats().isHallucinating();
		core.radius = core.online ? 14 + cluster.stats().modelTier() * 4 : 14;
		if (state.getValue(StorageCoreBlock.ONLINE) != core.online) {
			level.setBlock(pos, state.setValue(StorageCoreBlock.ONLINE, core.online), Block.UPDATE_ALL);
		}
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.tomyen.storage_core");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StorageCoreMenu(containerId, inventory, this);
	}
}
