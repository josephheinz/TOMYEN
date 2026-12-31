package com.jheinz.tomyen.foundry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.ModBlocks;
import com.jheinz.tomyen.industry.Industry;

/**
 * A high-heat furnace fueled by Lava Buckets (up to 1,600°C white heat) or early-game Crude Oil Buckets (up to
 * 1,000°C — hot enough for Steel, Bloom Steel refining, Crude Silicon, Duralumin, and Soul Steel, while Lava remains
 * required for 1,200–1,500°C white-heat metals). A fuel bucket fills the Foundry with heat (leaving the empty bucket
 * in the fuel slot), and heat is only spent while something is smelting.
 */
public class FoundryBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
	public static final int INPUT_COUNT = 2;
	public static final int FUEL_SLOT = 2;
	public static final int OUTPUT_SLOT = 3;
	/** Ticks of smelting one lava bucket powers: twenty 200-tick smelts. */
	public static final int HEAT_PER_BUCKET = 4000;
	/** Ticks of smelting one crude oil bucket powers: twelve 200-tick smelts. */
	public static final int OIL_HEAT_PER_BUCKET = 2400;
	public static final int AMBIENT_TEMPERATURE = 20;
	public static final int MAX_TEMPERATURE = 1600;
	/** Maximum temperature achievable on Crude Oil Bucket fuel (Steel 800°C, Crude Silicon 900°C, Duralumin 1,000°C). */
	public static final int OIL_MAX_TEMPERATURE = 1000;
	/** Degrees a tick it heats up while burning: from cold to 1400°C in about 17 seconds. */
	public static final int TEMPERATURE_RISE = 4;
	public static final int TEMPERATURE_FALL = 2;
	/** Fish Oil bellows boost: 30 seconds per bottle, stacking up to 2 minutes, granting 2x warm-up & smelt speed. */
	public static final int OIL_BOOST_PER_BOTTLE = 600;
	public static final int MAX_OIL_BOOST = 2400;

	// ContainerData indices, shared with the menu.
	public static final int DATA_HEAT = 0;
	public static final int DATA_HEAT_TOTAL = 1;
	public static final int DATA_PROGRESS = 2;
	public static final int DATA_PROGRESS_TOTAL = 3;
	public static final int DATA_TEMPERATURE = 4;
	/** The current recipe's minimum temperature, or 0. */
	public static final int DATA_REQUIRED_TEMPERATURE = 5;
	/** The current recipe's maximum temperature, or 0. */
	public static final int DATA_MAX_TEMPERATURE = 6;
	/** Temperature cap of the currently burning fuel (1000 for Crude Oil, 1600 for Lava). */
	public static final int DATA_FUEL_CAP = 7;
	public static final int DATA_COUNT = 8;

	private static final int[] TOP_SLOTS = {0, 1};
	private static final int[] SIDE_SLOTS = {FUEL_SLOT};
	private static final int[] BOTTOM_SLOTS = {OUTPUT_SLOT, FUEL_SLOT};
	private static final Component TITLE = Component.translatable("container.tomyen.foundry");

	private NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
	private int heat;
	private int heatTotal;
	private int progress;
	private int progressTotal;
	private int temperature = AMBIENT_TEMPERATURE;
	private int requiredTemperature;
	private int maxTemperature;
	private int fuelMaxTemp = MAX_TEMPERATURE;
	private int oilBoostTicks;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_HEAT -> heat;
				case DATA_HEAT_TOTAL -> heatTotal;
				case DATA_PROGRESS -> progress;
				case DATA_PROGRESS_TOTAL -> progressTotal;
				case DATA_TEMPERATURE -> temperature;
				case DATA_REQUIRED_TEMPERATURE -> requiredTemperature;
				case DATA_MAX_TEMPERATURE -> maxTemperature;
				case DATA_FUEL_CAP -> fuelMaxTemp;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			switch (index) {
				case DATA_HEAT -> heat = value;
				case DATA_HEAT_TOTAL -> heatTotal = value;
				case DATA_PROGRESS -> progress = value;
				case DATA_PROGRESS_TOTAL -> progressTotal = value;
				case DATA_TEMPERATURE -> temperature = value;
				case DATA_REQUIRED_TEMPERATURE -> requiredTemperature = value;
				case DATA_MAX_TEMPERATURE -> maxTemperature = value;
				case DATA_FUEL_CAP -> fuelMaxTemp = value;
				default -> {
				}
			}
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public FoundryBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.FOUNDRY_ENTITY, pos, state);
	}

	public static boolean isFuel(ItemStack stack) {
		return fuelHeat(stack) > 0;
	}

	public static int fuelHeat(ItemStack stack) {
		if (stack.is(Items.LAVA_BUCKET)) {
			return HEAT_PER_BUCKET;
		}
		if (stack.is(Industry.CRUDE_OIL_BUCKET)) {
			return OIL_HEAT_PER_BUCKET;
		}
		return 0;
	}

	public static int fuelMaxTemperature(ItemStack stack) {
		if (stack.is(Items.LAVA_BUCKET)) {
			return MAX_TEMPERATURE;
		}
		if (stack.is(Industry.CRUDE_OIL_BUCKET)) {
			return OIL_MAX_TEMPERATURE;
		}
		return 0;
	}

	public void applyOilBoost(ServerLevel server, Player player, ItemStack oilStack) {
		if (oilBoostTicks >= MAX_OIL_BOOST) {
			if (player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.foundry.oil_boosted",
						(oilBoostTicks + 19) / 20).withStyle(ChatFormatting.GOLD));
			}
			return;
		}
		oilBoostTicks = Math.min(MAX_OIL_BOOST, oilBoostTicks + OIL_BOOST_PER_BOTTLE);
		if (!player.hasInfiniteMaterials()) {
			oilStack.shrink(1);
			player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), Prediction.SERVER_ONLY);
		}
		double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.7, z = worldPosition.getZ() + 0.5;
		server.sendParticles(ParticleTypes.DRIPPING_HONEY, x, y, z, 10, 0.3, 0.2, 0.3, 0.02);
		server.sendParticles(ParticleTypes.FLAME, x, y + 0.1, z, 10, 0.25, 0.2, 0.25, 0.03);
		server.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.55f, 1.25f);
		server.playSound(null, worldPosition, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.7f, 1.1f);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.foundry.oil_boosted",
					(oilBoostTicks + 19) / 20).withStyle(ChatFormatting.GOLD));
		}
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FoundryBlockEntity foundry) {
		FoundryRecipe recipe = FoundryRecipes.find(foundry);
		boolean canSmelt = recipe != null && foundry.hasRoomFor(recipe.result(foundry));
		boolean changed = false;

		ItemStack fuelStack = foundry.items.get(FUEL_SLOT);
		int availableHeat = fuelHeat(fuelStack);
		int availableCap = fuelMaxTemperature(fuelStack);
		// Refuel when empty (if the fuel can actually reach the recipe's required temperature),
		// OR let a hotter Lava Bucket override cooler Crude Oil when the current recipe requires higher heat.
		boolean needsRefuel = foundry.heat == 0;
		boolean lavaUpgrade = foundry.heat > 0 && recipe != null
				&& recipe.minTemperature() > foundry.fuelMaxTemp
				&& availableCap >= recipe.minTemperature();
		if (canSmelt && availableHeat > 0 && (needsRefuel || lavaUpgrade) && availableCap >= recipe.minTemperature()) {
			foundry.heat = foundry.heatTotal = availableHeat;
			foundry.fuelMaxTemp = availableCap;
			foundry.items.set(FUEL_SLOT, new ItemStack(Items.BUCKET));
			changed = true;
		}

		// A quench won't start in a Foundry hotter than it allows: the Foundry sits unlit until it has cooled down to it.
		boolean tooHot = canSmelt && recipe.hasMaxTemperature() && foundry.temperature > recipe.maxTemperature();
		// Don't waste Crude Oil fuel on a white-heat recipe whose minimum temperature exceeds the current fuel's cap.
		boolean fuelTooCool = canSmelt && foundry.heat > 0 && recipe.minTemperature() > foundry.fuelMaxTemp;
		boolean smelting = canSmelt && foundry.heat > 0 && !tooHot && !fuelTooCool;
		boolean boosted = smelting && foundry.oilBoostTicks > 0;
		if (boosted) {
			foundry.oilBoostTicks--;
			changed = true;
		}
		foundry.requiredTemperature = recipe == null ? 0 : recipe.minTemperature();
		foundry.maxTemperature = recipe == null ? 0 : recipe.maxTemperature();
		int recipeCeiling = recipe != null && recipe.hasMaxTemperature() ? recipe.maxTemperature() : MAX_TEMPERATURE;
		int ceiling = Math.min(recipeCeiling, foundry.fuelMaxTemp > 0 ? foundry.fuelMaxTemp : MAX_TEMPERATURE);
		int rise = boosted ? TEMPERATURE_RISE * 2 : TEMPERATURE_RISE;
		int temperature = smelting ? Math.min(ceiling, foundry.temperature + rise)
				: Math.max(AMBIENT_TEMPERATURE, foundry.temperature - TEMPERATURE_FALL);
		if (temperature != foundry.temperature) {
			foundry.temperature = temperature;
			changed = true;
		}
		if (smelting && foundry.temperature < recipe.minTemperature()) {
			// Still warming up: the burn goes into the heat.
			foundry.heat--;
			foundry.progressTotal = recipe.cookTicks();
			changed = true;
		} else if (smelting) {
			foundry.heat--;
			foundry.progressTotal = recipe.cookTicks();
			foundry.progress += boosted ? 2 : 1;
			if (foundry.progress >= foundry.progressTotal) {
				foundry.progress = 0;
				ItemStack result = recipe.result(foundry);
				recipe.consume(foundry);
				ItemStack output = foundry.items.get(OUTPUT_SLOT);
				if (output.isEmpty()) {
					foundry.items.set(OUTPUT_SLOT, result);
				} else {
					output.grow(recipe.resultCount());
				}
			}
			changed = true;
		} else if (foundry.progress > 0) {
			// Without a smeltable input the work is lost; without heat it cools back slowly.
			foundry.progress = canSmelt ? Math.max(0, foundry.progress - 2) : 0;
			changed = true;
		}

		if (state.getValue(FoundryBlock.LIT) != smelting) {
			level.setBlock(pos, state.setValue(FoundryBlock.LIT, smelting), Block.UPDATE_ALL);
		}
		if (changed) {
			setChanged(level, pos, state);
		}
	}

	private boolean hasRoomFor(ItemStack result) {
		ItemStack output = items.get(OUTPUT_SLOT);
		return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
				&& output.getCount() + result.getCount() <= output.getMaxStackSize();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		heat = input.getIntOr("heat", 0);
		heatTotal = input.getIntOr("heat_total", 0);
		progress = input.getIntOr("progress", 0);
		progressTotal = input.getIntOr("progress_total", 0);
		temperature = input.getIntOr("temperature", AMBIENT_TEMPERATURE);
		fuelMaxTemp = input.getIntOr("fuel_max_temp", MAX_TEMPERATURE);
		oilBoostTicks = input.getIntOr("oil_boost", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("heat", heat);
		output.putInt("heat_total", heatTotal);
		output.putInt("progress", progress);
		output.putInt("progress_total", progressTotal);
		output.putInt("temperature", temperature);
		output.putInt("fuel_max_temp", fuelMaxTemp);
		output.putInt("oil_boost", oilBoostTicks);
		ContainerHelper.saveAllItems(output, items);
	}

	@Override
	protected Component getDefaultName() {
		return TITLE;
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
		return items.size();
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new FoundryMenu(containerId, inventory, this, data);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return switch (slot) {
			case FUEL_SLOT -> isFuel(stack);
			case OUTPUT_SLOT -> false;
			default -> true;
		};
	}

	@Override
	public int[] getSlotsForFace(Direction direction) {
		return direction == Direction.DOWN ? BOTTOM_SLOTS : direction == Direction.UP ? TOP_SLOTS : SIDE_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
		// Only empty buckets come back out of the fuel slot.
		return direction == Direction.DOWN && (slot == OUTPUT_SLOT || stack.is(Items.BUCKET));
	}
}
