package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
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

import com.jheinz.tomyen.industry.Industry;

/**
 * Holds 4 compute blade bays (slots 0..3), 1 utility slot (slot 4: RAM Module or Safety Chip) and 1 power fuel
 * slot (slot 5). Also powers itself from redstone for easy lab setups, or burns fuel / Industry canisters for
 * sustained heavy load.
 */
public class ServerRackBlockEntity extends BaseContainerBlockEntity {
	public static final int BLADE_SLOTS = 4;
	public static final int CHIP_SLOT = 4;
	public static final int FUEL_SLOT = 5;
	public static final int SIZE = 6;

	public static final int DATA_BURN = 0;
	public static final int DATA_BURN_TOTAL = 1;
	public static final int DATA_FLOPS = 2;
	public static final int DATA_HEAT = 3;
	public static final int DATA_COUNT = 4;

	private static final Component TITLE = Component.translatable("container.tomyen.server_rack");

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int burnTicks;
	private int burnTotal;
	private int reportedStatus;
	private int reportedHeat = 22;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_BURN -> burnTicks;
				case DATA_BURN_TOTAL -> burnTotal;
				case DATA_FLOPS -> baseFlops();
				case DATA_HEAT -> reportedHeat;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			switch (index) {
				case DATA_BURN -> burnTicks = value;
				case DATA_BURN_TOTAL -> burnTotal = value;
				case DATA_HEAT -> reportedHeat = value;
				default -> {
				}
			}
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public ServerRackBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.SERVER_RACK_ENTITY, pos, state);
	}

	public static boolean isBlade(ItemStack stack) {
		return stack.is(DataCenters.CPU_NODE)
				|| stack.is(DataCenters.GPU_256KB)
				|| stack.is(DataCenters.GPU_16MB)
				|| stack.is(DataCenters.GPU_1GB)
				|| stack.is(DataCenters.GPU_8GB)
				|| stack.is(DataCenters.GPU_BLADE)
				|| stack.is(DataCenters.TPU_BLADE)
				|| stack.is(DataCenters.FRONTIER_CORE);
	}

	public static boolean isChip(ItemStack stack) {
		return stack.is(DataCenters.RAM_MODULE) || stack.is(DataCenters.SAFETY_CHIP);
	}

	public static int fuelPower(ItemStack stack) {
		if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
			return 1200;
		}
		if (stack.is(Items.REDSTONE)) {
			return 600;
		}
		if (stack.is(Items.REDSTONE_BLOCK)) {
			return 5400;
		}
		if (stack.is(Items.COAL_BLOCK)) {
			return 10800;
		}
		if (stack.is(Items.BLAZE_ROD)) {
			return 3200;
		}
		if (stack.is(Items.LAVA_BUCKET)) {
			return 20000;
		}
		if (stack.is(Industry.KEROSENE_CANISTER)) {
			return 8000;
		}
		if (stack.is(Industry.ROCKET_FUEL_CANISTER)) {
			return 16000;
		}
		return 0;
	}

	public boolean insertBladeQuick(ItemStack handStack) {
		for (int i = 0; i < BLADE_SLOTS; i++) {
			if (items.get(i).isEmpty()) {
				items.set(i, handStack.split(1));
				setChanged();
				syncVisualState();
				return true;
			}
		}
		return false;
	}

	public int bladeCount() {
		int count = 0;
		for (int i = 0; i < BLADE_SLOTS; i++) {
			if (!items.get(i).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	public boolean hasSafetyChip() {
		return items.get(CHIP_SLOT).is(DataCenters.SAFETY_CHIP);
	}

	public boolean hasRamBoost() {
		return items.get(CHIP_SLOT).is(DataCenters.RAM_MODULE);
	}

	public boolean hasFrontierCore() {
		for (int i = 0; i < BLADE_SLOTS; i++) {
			if (items.get(i).is(DataCenters.FRONTIER_CORE)) {
				return true;
			}
		}
		return false;
	}

	public int baseFlops() {
		return baseFlops(0);
	}

	/**
	 * Computes this rack's FLOPS output. Once an AI model (Tier 1+) is trained, Legacy Hardware AI Optimization
	 * boosts older cards (CPU Node, 256 KB, 16 MB, 1 GB, 8 GB GPUs) without adding extra heat!
	 */
	public int baseFlops(int aiTier) {
		double legacyMult = TechTree.legacyHardwareMultiplier(aiTier);
		double flops = 0.0;
		for (int i = 0; i < BLADE_SLOTS; i++) {
			ItemStack s = items.get(i);
			if (s.is(DataCenters.GPU_256KB)) {
				flops += 4.0 * legacyMult;
			} else if (s.is(DataCenters.CPU_NODE)) {
				flops += 6.0 * legacyMult;
			} else if (s.is(DataCenters.GPU_16MB)) {
				flops += 12.0 * legacyMult;
			} else if (s.is(DataCenters.GPU_1GB)) {
				flops += 24.0 * legacyMult;
			} else if (s.is(DataCenters.GPU_8GB)) {
				flops += 48.0 * legacyMult;
			} else if (s.is(DataCenters.GPU_BLADE)) {
				flops += 95.0;
			} else if (s.is(DataCenters.TPU_BLADE)) {
				flops += 220.0;
			} else if (s.is(DataCenters.FRONTIER_CORE)) {
				flops += 520.0;
			}
		}
		if (hasRamBoost()) {
			flops *= 1.25;
		}
		return (int) Math.round(flops);
	}

	public int heatOutput() {
		int heat = 0;
		for (int i = 0; i < BLADE_SLOTS; i++) {
			ItemStack s = items.get(i);
			if (s.is(DataCenters.GPU_256KB)) {
				heat += 2;
			} else if (s.is(DataCenters.CPU_NODE)) {
				heat += 4;
			} else if (s.is(DataCenters.GPU_16MB)) {
				heat += 6;
			} else if (s.is(DataCenters.GPU_1GB)) {
				heat += 12;
			} else if (s.is(DataCenters.GPU_8GB)) {
				heat += 20;
			} else if (s.is(DataCenters.GPU_BLADE)) {
				heat += 32;
			} else if (s.is(DataCenters.TPU_BLADE)) {
				heat += 52;
			} else if (s.is(DataCenters.FRONTIER_CORE)) {
				heat += 88;
			}
		}
		return heat;
	}

	public boolean isPowered() {
		return burnTicks > 0 || (level != null && level.hasNeighborSignal(worldPosition));
	}

	public void applyClusterTelemetry(int clusterHeat, int status) {
		this.reportedHeat = clusterHeat;
		this.reportedStatus = status;
		syncVisualState();
	}

	/** Blows a capacitor on one installed GPU/TPU blade during a thermal meltdown — vents literal Magic Smoke! */
	public boolean popMagicSmoke(ServerLevel serverLevel) {
		for (int i = BLADE_SLOTS - 1; i >= 0; i--) {
			ItemStack s = items.get(i);
			if (isBlade(s) && !s.is(DataCenters.FRONTIER_CORE)) {
				items.set(i, new ItemStack(DataCenters.FRIED_GPU));
				setChanged();
				syncVisualState();
				Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
						worldPosition.getZ() + 0.5, new ItemStack(DataCenters.MAGIC_SMOKE));
				serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5,
						worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, 24, 0.35, 0.35, 0.35, 0.06);
				serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5,
						worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 18, 0.4, 0.4, 0.4, 0.2);
				serverLevel.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.55f, 1.8f);
				return true;
			}
		}
		return false;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ServerRackBlockEntity rack) {
		boolean hasBlades = rack.bladeCount() > 0;
		boolean redstonePower = level.hasNeighborSignal(pos);
		if (hasBlades && !redstonePower && rack.burnTicks == 0) {
			ItemStack fuel = rack.items.get(FUEL_SLOT);
			int power = fuelPower(fuel);
			if (power > 0) {
				rack.burnTicks = rack.burnTotal = power;
				if (fuel.is(Items.LAVA_BUCKET)) {
					rack.items.set(FUEL_SLOT, new ItemStack(Items.BUCKET));
				} else if (fuel.is(Industry.KEROSENE_CANISTER) || fuel.is(Industry.ROCKET_FUEL_CANISTER)) {
					fuel.shrink(1);
					if (fuel.isEmpty()) {
						rack.items.set(FUEL_SLOT, new ItemStack(Industry.EMPTY_CANISTER));
					} else {
						Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
								new ItemStack(Industry.EMPTY_CANISTER));
					}
				} else {
					fuel.shrink(1);
				}
				rack.setChanged();
			}
		}
		if (rack.burnTicks > 0 && hasBlades) {
			rack.burnTicks--;
		}
		if (level.getGameTime() % 20 == 0) {
			if (!rack.isPowered() || !hasBlades) {
				rack.reportedStatus = 0;
			} else if (rack.reportedStatus == 0) {
				rack.reportedStatus = 1;
			}
			rack.syncVisualState();
		}
	}

	private void syncVisualState() {
		if (level == null || level.isClientSide()) {
			return;
		}
		BlockState state = getBlockState();
		if (!state.is(DataCenters.SERVER_RACK)) {
			return;
		}
		int filled = Math.min(4, bladeCount());
		int status = isPowered() && filled > 0 ? Math.max(1, reportedStatus) : 0;
		if (state.getValue(ServerRackBlock.FILLED) != filled || state.getValue(ServerRackBlock.STATUS) != status) {
			level.setBlock(worldPosition, state.setValue(ServerRackBlock.FILLED, filled)
					.setValue(ServerRackBlock.STATUS, status), Block.UPDATE_ALL);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		burnTicks = input.getIntOr("burn", 0);
		burnTotal = input.getIntOr("burn_total", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("burn", burnTicks);
		output.putInt("burn_total", burnTotal);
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
		return SIZE;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new ServerRackMenu(containerId, inventory, this, data);
	}
}
