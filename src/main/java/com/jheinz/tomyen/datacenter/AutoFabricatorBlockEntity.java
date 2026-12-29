package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * AI Auto-Fabricator: arrange any 3x3 crafting recipe in slots 0..8 and set a stock target.
 * Automatically pulls ingredients from nearby chests / barrels / Storage Core, crafts at speeds scaling with
 * cluster FLOPS, and exports outputs into nearby storage once the output slot fills!
 */
public class AutoFabricatorBlockEntity extends BaseContainerBlockEntity {
	public static final int OUTPUT_SLOT = 9;
	public static final int SIZE = 10;

	public static final int[] STOCK_PRESETS = {16, 64, 256, 1024, 0}; // 0 = Unlimited

	public static final int DATA_FLOPS_LOW = 0;
	public static final int DATA_FLOPS_HIGH = 1;
	public static final int DATA_TIER = 2;
	public static final int DATA_STOCK_PRESET = 3;
	public static final int DATA_CURRENT_STOCK = 4;
	public static final int DATA_AUTO_EXPORT = 5;
	public static final int DATA_STATUS = 6; // 0=offline, 1=idle/no recipe, 2=stocked, 3=missing mats, 4=crafting, 5=tech locked
	public static final int DATA_COUNT = 7;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int stockPresetIdx = 1; // default 64
	private boolean autoExport = true;
	private int craftCooldown;

	private int cachedFlops;
	private int cachedTier;
	private int cachedStock;
	private int cachedStatus;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_FLOPS_LOW -> cachedFlops & 0x7FFF;
				case DATA_FLOPS_HIGH -> (cachedFlops >>> 15) & 0x7FFF;
				case DATA_TIER -> cachedTier;
				case DATA_STOCK_PRESET -> stockPresetIdx;
				case DATA_CURRENT_STOCK -> Math.min(32767, cachedStock);
				case DATA_AUTO_EXPORT -> autoExport ? 1 : 0;
				case DATA_STATUS -> cachedStatus;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public AutoFabricatorBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.AUTO_FABRICATOR_ENTITY, pos, state);
	}

	public void cycleStockPreset() {
		stockPresetIdx = (stockPresetIdx + 1) % STOCK_PRESETS.length;
		setChanged();
	}

	public void toggleAutoExport() {
		autoExport = !autoExport;
		setChanged();
	}

	public int targetStock() {
		return STOCK_PRESETS[Math.floorMod(stockPresetIdx, STOCK_PRESETS.length)];
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AutoFabricatorBlockEntity fab) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 5 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 48.0);
		boolean online = cluster != null && cluster.stats().isOnline() && cluster.stats().modelTier() >= 1;
		fab.cachedFlops = online ? cluster.stats().flops() : 0;
		fab.cachedTier = online ? cluster.stats().modelTier() : 0;

		if (!online) {
			fab.cachedStatus = 0;
			updateActive(level, pos, state, false);
			return;
		}

		// Build 3x3 pattern input from template slots 0..8
		List<ItemStack> grid = new ArrayList<>(9);
		boolean hasAny = false;
		for (int i = 0; i < 9; i++) {
			ItemStack s = fab.items.get(i);
			if (!s.isEmpty()) {
				hasAny = true;
				grid.add(s.copyWithCount(1));
			} else {
				grid.add(ItemStack.EMPTY);
			}
		}
		if (!hasAny) {
			fab.cachedStatus = 1;
			fab.cachedStock = 0;
			updateActive(level, pos, state, false);
			return;
		}

		CraftingInput input = CraftingInput.of(3, 3, grid);
		Optional<RecipeHolder<CraftingRecipe>> match = serverLevel.recipeAccess()
				.getRecipeFor(RecipeType.CRAFTING, input, serverLevel);
		if (match.isEmpty()) {
			fab.cachedStatus = 1;
			fab.cachedStock = 0;
			updateActive(level, pos, state, false);
			return;
		}

		ItemStack resultTemplate = match.get().value().assemble(input);
		if (resultTemplate.isEmpty()) {
			fab.cachedStatus = 1;
			updateActive(level, pos, state, false);
			return;
		}

		// Respect Computing Tech Tree gating!
		TechTree.Node req = TechTree.requiredNode(resultTemplate.getItem());
		if (req != null && !TechTreeState.get(serverLevel.getServer().overworld()).isUnlocked(req.id())) {
			fab.cachedStatus = 5;
			updateActive(level, pos, state, false);
			return;
		}

		int scanRadius = Math.min(24, 12 + fab.cachedTier * 2);
		List<Container> storages = findNearbyContainers(serverLevel, pos, scanRadius);
		StorageCoreBlockEntity core = findNearbyStorageCore(serverLevel, pos, scanRadius);

		// Count current stock of target item across output slot + nearby storage
		int currentStock = countItem(fab.items.get(OUTPUT_SLOT), resultTemplate);
		for (Container c : storages) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				currentStock += countItem(c.getItem(i), resultTemplate);
			}
		}
		fab.cachedStock = currentStock;

		int target = fab.targetStock();
		if (target > 0 && currentStock >= target) {
			fab.cachedStatus = 2;
			updateActive(level, pos, state, false);
			return;
		}

		// Speed scales with FLOPS: cooldown shrinks and batch size scales!
		int flops = fab.cachedFlops;
		int intervalSteps = flops >= 5000 ? 1 : flops >= 1000 ? 2 : flops >= 250 ? 4 : 6; // * 5 ticks each
		int batchMax = flops >= 250_000 ? 32 : flops >= 50_000 ? 16 : flops >= 10_000 ? 8 : flops >= 2_500 ? 4 : flops >= 500 ? 2 : 1;

		fab.craftCooldown++;
		if (fab.craftCooldown < intervalSteps) {
			fab.cachedStatus = 4;
			updateActive(level, pos, state, true);
			return;
		}
		fab.craftCooldown = 0;

		// Count required items per recipe craft (from the 3x3 pattern)
		Map<Item, Integer> needed = new HashMap<>();
		for (ItemStack slot : grid) {
			if (!slot.isEmpty()) {
				needed.merge(slot.getItem(), 1, Integer::sum);
			}
		}

		int craftedOps = 0;
		for (int op = 0; op < batchMax; op++) {
			if (target > 0 && fab.cachedStock >= target) {
				break;
			}
			// Ensure we have somewhere to put the crafted output
			if (!canAcceptOutput(fab, resultTemplate, core, storages)) {
				break;
			}
			// Check all ingredients exist in nearby storage
			if (!hasAllIngredients(storages, needed)) {
				break;
			}
			// Consume ingredients from nearby storage
			consumeIngredients(storages, needed);

			// Deposit result (prefer output slot first, else auto-export to Storage Core / chests)
			ItemStack produced = resultTemplate.copy();
			int producedCount = produced.getCount();
			ItemStack out = fab.items.get(OUTPUT_SLOT);
			if (out.isEmpty()) {
				fab.items.set(OUTPUT_SLOT, produced);
			} else if (ItemStack.isSameItemSameComponents(out, produced)
					&& out.getCount() + produced.getCount() <= out.getMaxStackSize()) {
				out.grow(produced.getCount());
			} else if (fab.autoExport) {
				depositToStorage(produced, core, storages);
			}
			fab.cachedStock += producedCount;
			craftedOps++;
		}

		// If autoExport is on and output slot has surplus, also push to storage when full
		if (fab.autoExport && !fab.items.get(OUTPUT_SLOT).isEmpty()) {
			ItemStack out = fab.items.get(OUTPUT_SLOT);
			if (out.getCount() >= out.getMaxStackSize() / 2) {
				ItemStack toMove = out.copy();
				if (depositToStorage(toMove, core, storages)) {
					fab.items.set(OUTPUT_SLOT, toMove.isEmpty() ? ItemStack.EMPTY : toMove);
				}
			}
		}

		if (craftedOps > 0) {
			fab.cachedStatus = 4;
			fab.setChanged();
			updateActive(level, pos, state, true);
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
					4, 0.2, 0.1, 0.2, 0.05);
			if (serverLevel.getGameTime() % 20 == 0) {
				serverLevel.playSound(null, pos, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 0.25f, 1.6f);
			}
		} else {
			fab.cachedStatus = 3;
			updateActive(level, pos, state, false);
		}
	}

	private static void updateActive(Level level, BlockPos pos, BlockState state, boolean active) {
		if (state.getValue(AutoFabricatorBlock.ACTIVE) != active) {
			level.setBlock(pos, state.setValue(AutoFabricatorBlock.ACTIVE, active), Block.UPDATE_ALL);
		}
	}

	private static int countItem(ItemStack stack, ItemStack target) {
		return !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, target) ? stack.getCount() : 0;
	}

	private static boolean canAcceptOutput(AutoFabricatorBlockEntity fab, ItemStack result,
			StorageCoreBlockEntity core, List<Container> storages) {
		ItemStack out = fab.items.get(OUTPUT_SLOT);
		if (out.isEmpty()) return true;
		if (ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize()) {
			return true;
		}
		if (!fab.autoExport) return false;
		if (core != null) return true;
		for (Container c : storages) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (s.isEmpty() || (ItemStack.isSameItemSameComponents(s, result)
						&& s.getCount() + result.getCount() <= s.getMaxStackSize())) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean depositToStorage(ItemStack stack, StorageCoreBlockEntity core, List<Container> storages) {
		if (core != null && core.depositStack(stack)) {
			return true;
		}
		for (Container c : storages) {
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
				}
			}
		}
		return stack.isEmpty();
	}

	private static boolean hasAllIngredients(List<Container> storages, Map<Item, Integer> needed) {
		for (Map.Entry<Item, Integer> req : needed.entrySet()) {
			int found = 0;
			for (Container c : storages) {
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && s.is(req.getKey())) {
						found += s.getCount();
						if (found >= req.getValue()) break;
					}
				}
				if (found >= req.getValue()) break;
			}
			if (found < req.getValue()) {
				return false;
			}
		}
		return true;
	}

	private static void consumeIngredients(List<Container> storages, Map<Item, Integer> needed) {
		for (Map.Entry<Item, Integer> req : needed.entrySet()) {
			int remaining = req.getValue();
			for (Container c : storages) {
				for (int i = 0; i < c.getContainerSize() && remaining > 0; i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && s.is(req.getKey())) {
						int take = Math.min(remaining, s.getCount());
						s.shrink(take);
						remaining -= take;
						c.setChanged();
					}
				}
				if (remaining <= 0) break;
			}
		}
	}

	private static List<Container> findNearbyContainers(ServerLevel level, BlockPos origin, int radius) {
		List<Container> list = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -4; dy <= 4; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					if (!level.isLoaded(p)) continue;
					BlockEntity be = level.getBlockEntity(p);
					if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
						list.add((Container) be);
					}
				}
			}
		}
		return list;
	}

	private static StorageCoreBlockEntity findNearbyStorageCore(ServerLevel level, BlockPos origin, int radius) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -4; dy <= 4; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					if (level.isLoaded(p) && level.getBlockEntity(p) instanceof StorageCoreBlockEntity core) {
						return core;
					}
				}
			}
		}
		return null;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		stockPresetIdx = input.getIntOr("stock_preset", 1);
		autoExport = input.getIntOr("auto_export", 1) != 0;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("stock_preset", stockPresetIdx);
		output.putInt("auto_export", autoExport ? 1 : 0);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.auto_fabricator");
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
		return new AutoFabricatorMenu(containerId, inventory, this, this, data);
	}
}
