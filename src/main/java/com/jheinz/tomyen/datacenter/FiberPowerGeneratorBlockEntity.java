package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.industry.Industry;
import com.jheinz.tomyen.powerarmor.PowerArmors;
import com.jheinz.tomyen.uranium.Uranium;

/**
 * Watt-hour electrical substation for TOMYEN Data Centers.
 *
 * <p>Burns bulk or uranium fuels on demand into an internal Watt-second capacitor buffer ({@code 1 Wh = 3,600 W·s},
 * anchored at {@code 1 Uranium Fuel Rod = 1,000 Wh}), or supplies continuous fuel-free power from a slotted
 * {@link Aliens#ALIEN_REACTOR} ({@code 2,000 W}) or {@link PowerArmors#FUSION_CORE} ({@code 10,000 W}).
 * Connected {@link ClusterTerminalBlockEntity} clusters draw exact card-specific Watt loads once per second across
 * Fiber Cables with zero idle waste.
 */
public class FiberPowerGeneratorBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
	public static final int SLOT_FUEL = 0;
	public static final int SLOT_EMPTY_OUT = 1;
	public static final int SLOT_CORE = 2;
	public static final int SIZE = 3;

	public static final long WATT_SEC_PER_WH = 3_600L;
	/** Peak Wattage supplied from the fuel/capacitor stage of one generator. */
	public static final int BASE_MAX_WATTS = 2_500;
	/** Internal capacitor capacity in Watt-hours (holds up to 5 Uranium Fuel Rods cleanly). */
	public static final long MAX_BUFFER_WH = 5_000L;
	public static final long MAX_BUFFER_WS = MAX_BUFFER_WH * WATT_SEC_PER_WH;

	public static final int ALIEN_REACTOR_WATTS = 2_000;
	public static final int FUSION_CORE_WATTS = 10_000;

	public static final int DATA_BUFFER_WH_LO = 0;
	public static final int DATA_BUFFER_WH_HI = 1;
	public static final int DATA_DRAW_W_LO = 2;
	public static final int DATA_DRAW_W_HI = 3;
	public static final int DATA_CAP_W_LO = 4;
	public static final int DATA_CAP_W_HI = 5;
	public static final int DATA_PASSIVE_W = 6;
	public static final int DATA_TOTAL_WH_LO = 7;
	public static final int DATA_TOTAL_WH_HI = 8;
	public static final int DATA_FLAGS = 9;
	public static final int DATA_COUNT = 10;

	public static final int FLAG_ACTIVE = 1;
	public static final int FLAG_HAS_CORE = 2;
	public static final int FLAG_CLUSTER_LINKED = 4;
	public static final int FLAG_NO_FUEL = 8;

	private static final int[] SLOTS_TOP_SIDES = {SLOT_FUEL};
	private static final int[] SLOTS_BOTTOM = {SLOT_EMPTY_OUT};

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	/** Stored internal energy in Watt-seconds (1 Wh = 3,600 W·s). */
	private long storedWattSec;
	private int lastDrawWatts;
	private long lastClusterTick = -100L;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			int bufferWh = (int) Math.min(Integer.MAX_VALUE, storedWattSec / WATT_SEC_PER_WH);
			int totalWh = (int) Math.min(Integer.MAX_VALUE, totalAvailableWattSec() / WATT_SEC_PER_WH);
			int capW = ratedCapacityWatts();
			int passiveW = passiveCoreWatts();
			boolean linked = level != null && (level.getGameTime() - lastClusterTick) <= 60L;
			boolean active = isGeneratingVisual();
			boolean noFuel = passiveW == 0 && storedWattSec == 0L && fuelWattHours(items.get(SLOT_FUEL)) == 0L;
			int flags = (active ? FLAG_ACTIVE : 0)
					| (passiveW > 0 ? FLAG_HAS_CORE : 0)
					| (linked ? FLAG_CLUSTER_LINKED : 0)
					| (noFuel ? FLAG_NO_FUEL : 0);

			return switch (index) {
				case DATA_BUFFER_WH_LO -> bufferWh & 0x7FFF;
				case DATA_BUFFER_WH_HI -> (bufferWh >>> 15) & 0x7FFF;
				case DATA_DRAW_W_LO -> lastDrawWatts & 0x7FFF;
				case DATA_DRAW_W_HI -> (lastDrawWatts >>> 15) & 0x7FFF;
				case DATA_CAP_W_LO -> capW & 0x7FFF;
				case DATA_CAP_W_HI -> (capW >>> 15) & 0x7FFF;
				case DATA_PASSIVE_W -> passiveW & 0x7FFF;
				case DATA_TOTAL_WH_LO -> totalWh & 0x7FFF;
				case DATA_TOTAL_WH_HI -> (totalWh >>> 15) & 0x7FFF;
				case DATA_FLAGS -> flags;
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

	public FiberPowerGeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.FIBER_POWER_GENERATOR_ENTITY, pos, state);
	}

	/** Energy value of a fuel item in Watt-hours (Wh), anchored at 1 Uranium Fuel Rod = 1,000 Wh. */
	public static long fuelWattHours(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0L;
		}
		Item item = stack.getItem();
		if (item == Uranium.URANIUM_FUEL_ROD) {
			return 1_000L;
		}
		if (item == EnergyWeapons.URANIUM_POWER_CELL) {
			return 2_500L;
		}
		if (item == Industry.ROCKET_FUEL_CANISTER) {
			return 600L;
		}
		if (item == Industry.KEROSENE_CANISTER) {
			return 300L;
		}
		if (item == Items.LAVA_BUCKET) {
			return 250L;
		}
		if (item == Items.COAL_BLOCK) {
			return 180L;
		}
		if (item == Items.REDSTONE_BLOCK) {
			return 100L;
		}
		if (item == Items.BLAZE_ROD) {
			return 60L;
		}
		if (item == Items.COAL || item == Items.CHARCOAL) {
			return 20L;
		}
		if (item == Items.REDSTONE) {
			return 12L;
		}
		return 0L;
	}

	/** Continuous fuel-free Wattage provided by a permanent reactor core in {@link #SLOT_CORE}. */
	public static int coreWatts(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		if (stack.is(PowerArmors.FUSION_CORE)) {
			return FUSION_CORE_WATTS;
		}
		if (stack.is(Aliens.ALIEN_REACTOR)) {
			return ALIEN_REACTOR_WATTS;
		}
		return 0;
	}

	public static boolean isValidCore(ItemStack stack) {
		return coreWatts(stack) > 0;
	}

	public int passiveCoreWatts() {
		return coreWatts(items.get(SLOT_CORE));
	}

	public boolean hasFuelOrBuffer() {
		return storedWattSec > 0L || fuelWattHours(items.get(SLOT_FUEL)) > 0L;
	}

	/** Rated peak capacity (fuel stage + installed passive core). */
	public int ratedCapacityWatts() {
		return BASE_MAX_WATTS + passiveCoreWatts();
	}

	/** Live peak Wattage this generator can actually supply right now (0 if unpowered & empty). */
	public int availableOutputWatts() {
		int passive = passiveCoreWatts();
		int fuelCap = hasFuelOrBuffer() ? BASE_MAX_WATTS : 0;
		return passive + fuelCap;
	}

	/** Available peak Wattage from the fuel/capacitor stage alone. */
	public int availableFuelWatts() {
		return hasFuelOrBuffer() ? BASE_MAX_WATTS : 0;
	}

	public long storedWattSec() {
		return storedWattSec;
	}

	/** Total stored energy including the internal buffer plus all queued fuel items in {@link #SLOT_FUEL}. */
	public long totalAvailableWattSec() {
		ItemStack fuel = items.get(SLOT_FUEL);
		long perItemWh = fuelWattHours(fuel);
		long queuedWs = perItemWh > 0L ? perItemWh * fuel.getCount() * WATT_SEC_PER_WH : 0L;
		return storedWattSec + queuedWs;
	}

	public boolean isGeneratingVisual() {
		return lastDrawWatts > 0 || passiveCoreWatts() > 0;
	}

	/**
	 * Called once per second by a connected {@link ClusterTerminalBlockEntity} to draw {@code requestedWatts}
	 * (1 second of power = {@code requestedWatts} Watt-seconds). Passive core power is used first (fuel-free),
	 * and any remaining load is pulled from the internal capacitor buffer (auto-burning fuel only as needed).
	 */
	public int supplyClusterSecond(ServerLevel level, int requestedWatts) {
		this.lastClusterTick = level.getGameTime();
		if (requestedWatts <= 0) {
			this.lastDrawWatts = 0;
			syncBlockState(level);
			return 0;
		}

		int passive = passiveCoreWatts();
		int passiveDelivered = Math.min(requestedWatts, passive);
		int fuelNeeded = Math.min(BASE_MAX_WATTS, requestedWatts - passiveDelivered);
		int fuelDelivered = 0;

		if (fuelNeeded > 0) {
			if (storedWattSec < fuelNeeded) {
				consumeFuelIntoBuffer(level);
			}
			if (storedWattSec > 0L) {
				fuelDelivered = (int) Math.min(fuelNeeded, storedWattSec);
				storedWattSec -= fuelDelivered;
				setChanged();
			}
		}

		int delivered = passiveDelivered + fuelDelivered;
		this.lastDrawWatts = delivered;
		syncBlockState(level);
		return delivered;
	}

	/** Consumes one fuel item from {@link #SLOT_FUEL} into the Watt-second capacitor buffer without overflow waste. */
	private void consumeFuelIntoBuffer(ServerLevel level) {
		ItemStack fuel = items.get(SLOT_FUEL);
		long wh = fuelWattHours(fuel);
		if (wh <= 0L) {
			return;
		}
		long addWs = wh * WATT_SEC_PER_WH;
		if (storedWattSec > 0L && storedWattSec + addWs > MAX_BUFFER_WS) {
			return;
		}

		ItemStack returned = ItemStack.EMPTY;
		if (fuel.is(Items.LAVA_BUCKET)) {
			returned = new ItemStack(Items.BUCKET);
		} else if (fuel.is(Industry.KEROSENE_CANISTER) || fuel.is(Industry.ROCKET_FUEL_CANISTER)) {
			returned = new ItemStack(Industry.EMPTY_CANISTER);
		}

		fuel.shrink(1);
		if (fuel.isEmpty()) {
			items.set(SLOT_FUEL, ItemStack.EMPTY);
		}
		storedWattSec = Math.min(MAX_BUFFER_WS, storedWattSec + addWs);

		if (!returned.isEmpty()) {
			storeOrDropEmptyContainer(level, returned);
		}
		setChanged();
	}

	private void storeOrDropEmptyContainer(ServerLevel level, ItemStack container) {
		ItemStack out = items.get(SLOT_EMPTY_OUT);
		if (out.isEmpty()) {
			items.set(SLOT_EMPTY_OUT, container);
		} else if (ItemStack.isSameItemSameComponents(out, container)
				&& out.getCount() + container.getCount() <= out.getMaxStackSize()) {
			out.grow(container.getCount());
		} else {
			Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
					worldPosition.getZ() + 0.5, container);
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FiberPowerGeneratorBlockEntity gen) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20L != 0L) {
			return;
		}
		// If no Cluster Terminal polled us recently, clear live draw so we don't appear loaded when disconnected.
		if (serverLevel.getGameTime() - gen.lastClusterTick > 60L && gen.lastDrawWatts != 0) {
			gen.lastDrawWatts = 0;
		}
		gen.syncBlockState(serverLevel);
	}

	private void syncBlockState(ServerLevel level) {
		BlockState state = getBlockState();
		if (!state.is(DataCenters.FIBER_POWER_GENERATOR)) {
			return;
		}
		boolean active = isGeneratingVisual();
		if (state.getValue(FiberPowerGeneratorBlock.ACTIVE) != active) {
			level.setBlock(worldPosition, state.setValue(FiberPowerGeneratorBlock.ACTIVE, active), Block.UPDATE_ALL);
		}
	}

	// --- WorldlyContainer (Hopper automation: top/sides -> Fuel, bottom -> Empty containers, Core protected) ---

	@Override
	public int[] getSlotsForFace(Direction side) {
		return side == Direction.DOWN ? SLOTS_BOTTOM : SLOTS_TOP_SIDES;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
		return slot == SLOT_FUEL && fuelWattHours(stack) > 0L;
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot == SLOT_EMPTY_OUT;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return switch (slot) {
			case SLOT_FUEL -> fuelWattHours(stack) > 0L;
			case SLOT_CORE -> isValidCore(stack);
			default -> false;
		};
	}

	// --- Persistence & Container boilerplate ---

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		storedWattSec = Math.max(0L, Math.min(MAX_BUFFER_WS, input.getLongOr("stored_ws", 0L)));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putLong("stored_ws", storedWattSec);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.fiber_power_generator");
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
		return new FiberPowerGeneratorMenu(containerId, inventory, this, data);
	}
}
