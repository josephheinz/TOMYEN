package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.datacenter.GearReforge.GearCategory;
import com.jheinz.tomyen.datacenter.GearReforge.ReforgeRarity;
import com.jheinz.tomyen.datacenter.GearReforge.ReforgeType;

/**
 * BlockEntity for the Neural Reforge Anvil: runs fast Compute Reforges, Reforge Stone applications,
 * Deep Calibration (pushing quality to 100% PERFECT), and Compute-Channeled Rarity Ascension (up to DIVINE),
 * syncing its slotted gear to clients for the floating holographic BER inside the calibration ring!
 */
public class ReforgeAnvilBlockEntity extends BaseContainerBlockEntity {
	public static final int SLOT_GEAR = 0;
	public static final int SLOT_STONE = 1;
	public static final int SIZE = 2;

	public static final int JOB_NONE = 0;
	public static final int JOB_REFORGE = 1;
	public static final int JOB_STONE = 2;
	public static final int JOB_CALIBRATE = 3;
	public static final int JOB_ASCEND = 4;

	public static final int DATA_FLOPS_LO = 0;
	public static final int DATA_FLOPS_HI = 1;
	public static final int DATA_AI_TIER = 2;
	public static final int DATA_JOB_TYPE = 3;
	public static final int DATA_ACCUM_0 = 4;
	public static final int DATA_ACCUM_1 = 5;
	public static final int DATA_ACCUM_2 = 6;
	public static final int DATA_REQ_0 = 7;
	public static final int DATA_REQ_1 = 8;
	public static final int DATA_REQ_2 = 9;
	public static final int DATA_FLAGS = 10;
	public static final int DATA_COUNT = 11;

	public static final int FLAG_ONLINE = 1;
	public static final int FLAG_WORKING = 2;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int activeJob = JOB_NONE;
	private long accumulatedFlopSec;
	private long requiredFlopSec;

	private int cachedFlops;
	private int cachedAiTier;
	private boolean cachedOnline;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			int flags = (cachedOnline ? FLAG_ONLINE : 0)
					| (activeJob != JOB_NONE ? FLAG_WORKING : 0);
			return switch (index) {
				case DATA_FLOPS_LO -> cachedFlops & 0x7FFF;
				case DATA_FLOPS_HI -> (cachedFlops >>> 15) & 0x7FFF;
				case DATA_AI_TIER -> cachedAiTier;
				case DATA_JOB_TYPE -> activeJob;
				case DATA_ACCUM_0 -> (int) (accumulatedFlopSec & 0x7FFFL);
				case DATA_ACCUM_1 -> (int) ((accumulatedFlopSec >>> 15) & 0x7FFFL);
				case DATA_ACCUM_2 -> (int) ((accumulatedFlopSec >>> 30) & 0x7FFFL);
				case DATA_REQ_0 -> (int) (requiredFlopSec & 0x7FFFL);
				case DATA_REQ_1 -> (int) ((requiredFlopSec >>> 15) & 0x7FFFL);
				case DATA_REQ_2 -> (int) ((requiredFlopSec >>> 30) & 0x7FFFL);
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

	public ReforgeAnvilBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.REFORGE_ANVIL_ENTITY, pos, state);
	}

	public ItemStack displayGear() {
		return items.get(SLOT_GEAR);
	}

	public boolean isActiveVisual() {
		BlockState state = getBlockState();
		return state.hasProperty(ReforgeAnvilBlock.ACTIVE) && state.getValue(ReforgeAnvilBlock.ACTIVE);
	}

	public void triggerReforgeOrStone(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		ItemStack gear = items.get(SLOT_GEAR);
		GearCategory cat = GearReforge.categoryOf(gear);
		if (cat == null) {
			fail(player, "Place a weapon, gun, armor, tool, or accessory in the Gear slot!");
			return;
		}
		if (!ensureOnline(player)) return;

		ItemStack stone = items.get(SLOT_STONE);
		ReforgeType stoneType = ReforgeType.forStone(stone);
		if (stoneType != null) {
			if (!stoneType.supports(cat)) {
				fail(player, stoneType.displayName() + " stone cannot be applied to " + GearReforge.categoryLabel(gear) + "!");
				return;
			}
			long cost = stoneType.stoneComputeCost();
			startOrFinishJob(serverLevel, player, JOB_STONE, cost);
			return;
		}

		GearReforge current = GearReforge.of(gear);
		ReforgeRarity rarity = current != null ? current.rarity() : ReforgeRarity.baseFor(gear);
		long cost = GearReforge.standardReforgeCost(rarity);
		startOrFinishJob(serverLevel, player, JOB_REFORGE, cost);
	}

	public void triggerCalibrate(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		ItemStack gear = items.get(SLOT_GEAR);
		GearReforge current = GearReforge.of(gear);
		if (current == null) {
			fail(player, "Reforge this item first before calibrating!");
			return;
		}
		if (current.quality() >= 100) {
			fail(player, "This item is already at 100% PERFECT calibration!");
			return;
		}
		if (!ensureOnline(player)) return;

		long cost = GearReforge.calibrateCost(current.rarity(), current.quality());
		startOrFinishJob(serverLevel, player, JOB_CALIBRATE, cost);
	}

	public void triggerAscend(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		ItemStack gear = items.get(SLOT_GEAR);
		if (GearReforge.categoryOf(gear) == null) {
			fail(player, "Place reforgable gear in the Gear slot!");
			return;
		}
		GearReforge current = GearReforge.of(gear);
		if (current == null) {
			fail(player, "Reforge this item once before ascending its rarity!");
			return;
		}
		ReforgeRarity next = current.rarity().next();
		if (next == null) {
			fail(player, "Already at maximum DIVINE rarity!");
			return;
		}
		if (!ensureOnline(player)) return;

		long cost = current.rarity().ascendFlopSec();
		startOrFinishJob(serverLevel, player, JOB_ASCEND, cost);
	}

	public void cancelJob(@Nullable ServerPlayer player) {
		if (activeJob == JOB_NONE) return;
		activeJob = JOB_NONE;
		accumulatedFlopSec = 0L;
		requiredFlopSec = 0L;
		syncVisuals();
		if (player != null) {
			player.sendOverlayMessage(Component.literal("Calibration job cancelled.").withStyle(ChatFormatting.YELLOW));
		}
	}

	private boolean ensureOnline(ServerPlayer player) {
		if (player.hasInfiniteMaterials()) {
			return true;
		}
		refreshClusterCache();
		if (!cachedOnline || cachedFlops <= 0) {
			fail(player, "Requires an online Data Center Cluster within 32 blocks!");
			return false;
		}
		return true;
	}

	private void startOrFinishJob(ServerLevel serverLevel, ServerPlayer player, int jobType, long costFlopSec) {
		refreshClusterCache();
		// Instant completion in Creative or whenever the cluster can pay the cost within 2 seconds of FLOPS!
		if (player.hasInfiniteMaterials() || (cachedOnline && cachedFlops > 0 && costFlopSec <= (long) cachedFlops * 2L)) {
			activeJob = jobType;
			requiredFlopSec = costFlopSec;
			accumulatedFlopSec = costFlopSec;
			completeActiveJob(serverLevel, player);
			return;
		}
		this.activeJob = jobType;
		this.requiredFlopSec = costFlopSec;
		this.accumulatedFlopSec = 0L;
		syncVisuals();
		long eta = Math.max(1L, (long) Math.ceil((double) costFlopSec / Math.max(1, cachedFlops)));
		player.sendOverlayMessage(Component.literal("Channeling cluster compute... ETA "
				+ TransmutationCosts.formatDuration(eta)).withStyle(ChatFormatting.AQUA));
		serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6f, 1.4f);
	}

	private void completeActiveJob(ServerLevel serverLevel, @Nullable ServerPlayer actor) {
		ItemStack gear = items.get(SLOT_GEAR);
		GearCategory cat = GearReforge.categoryOf(gear);
		int job = activeJob;
		activeJob = JOB_NONE;
		accumulatedFlopSec = 0L;
		requiredFlopSec = 0L;

		if (cat == null) {
			syncVisuals();
			return;
		}

		GearReforge current = GearReforge.of(gear);
		ReforgeRarity rarity = current != null ? current.rarity() : ReforgeRarity.baseFor(gear);
		boolean ascended = current != null && current.ascended();
		var rng = serverLevel.getRandom();
		GearReforge next = null;
		Component banner = null;

		switch (job) {
			case JOB_REFORGE -> {
				next = GearReforge.rollRandom(cat, rarity, ascended, cachedAiTier, cachedFlops,
						current != null ? current.type() : null, rng);
				banner = Component.literal("Reforged -> ")
						.append(Component.literal(next.type().displayName()).withStyle(next.rarity().color(), ChatFormatting.BOLD))
						.append(Component.literal(" (" + next.quality() + "%)").withStyle(ChatFormatting.AQUA));
			}
			case JOB_STONE -> {
				ItemStack stone = items.get(SLOT_STONE);
				ReforgeType stoneType = ReforgeType.forStone(stone);
				if (stoneType == null || !stoneType.supports(cat)) {
					syncVisuals();
					return;
				}
				if (actor == null || !actor.hasInfiniteMaterials()) {
					stone.shrink(1);
					if (stone.isEmpty()) items.set(SLOT_STONE, ItemStack.EMPTY);
				}
				int floor = Math.min(88, 45 + cachedAiTier * 8);
				int quality = Mth.clamp(floor + rng.nextInt(Math.max(1, 101 - floor)), 45, 100);
				// Applying Quantum Apex Matrix also guarantees at least MYTHIC rarity!
				ReforgeRarity stoneRarity = (stoneType == ReforgeType.QUANTUM && rarity.ordinal() < ReforgeRarity.MYTHIC.ordinal())
						? ReforgeRarity.MYTHIC : rarity;
				next = new GearReforge(stoneType, stoneRarity, quality, ascended || stoneRarity != rarity);
				banner = Component.literal("Applied Stone -> ")
						.append(Component.literal(stoneType.displayName()).withStyle(stoneRarity.color(), ChatFormatting.BOLD))
						.append(Component.literal(" (" + quality + "%)").withStyle(ChatFormatting.GOLD));
			}
			case JOB_CALIBRATE -> {
				if (current != null && current.quality() < 100) {
					int boost = 12 + rng.nextInt(11) + cachedAiTier * 2;
					int newQual = Math.min(100, current.quality() + boost);
					next = new GearReforge(current.type(), current.rarity(), newQual, current.ascended());
					banner = Component.literal("Calibrated -> ")
							.append(Component.literal(newQual >= 100 ? "✦ 100% PERFECT ✦" : newQual + "%")
									.withStyle(newQual >= 100 ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD));
				}
			}
			case JOB_ASCEND -> {
				if (current != null && current.rarity().next() != null) {
					ReforgeRarity up = current.rarity().next();
					next = new GearReforge(current.type(), up, current.quality(), true);
					banner = Component.literal("✦ ASCENDED TO ")
							.append(Component.literal(up.label()).withStyle(up.color(), ChatFormatting.BOLD))
							.append(Component.literal(" ✦"));
				}
			}
			default -> {
			}
		}

		if (next != null) {
			GearReforge.apply(gear, next);
			double cx = worldPosition.getX() + 0.5;
			double cy = worldPosition.getY() + 1.1;
			double cz = worldPosition.getZ() + 0.5;
			serverLevel.sendParticles(new DustParticleOptions(0x42F0FF, 1.2f), cx, cy, cz, 22, 0.35, 0.25, 0.35, 0.05);
			serverLevel.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 14, 0.28, 0.25, 0.28, 0.06);
			serverLevel.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.65f, 1.35f);
			serverLevel.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f,
					job == JOB_ASCEND ? 1.5f : 1.2f);
			if (actor != null && banner != null) {
				actor.sendOverlayMessage(banner);
			}
		}
		syncVisuals();
	}

	private void refreshClusterCache() {
		if (!(level instanceof ServerLevel serverLevel)) return;
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, worldPosition, 32.0);
		boolean online = cluster != null && cluster.stats().isOnline();
		cachedOnline = online;
		cachedFlops = online ? cluster.stats().flops() : 0;
		cachedAiTier = online
				? Math.max(cluster.stats().modelTier(), TechTreeState.get(serverLevel).highestAiTier())
				: TechTreeState.get(serverLevel).highestAiTier();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ReforgeAnvilBlockEntity anvil) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20L != 0L) {
			return;
		}
		anvil.refreshClusterCache();
		ItemStack gear = anvil.items.get(SLOT_GEAR);
		boolean hasGear = GearReforge.categoryOf(gear) != null;

		if (anvil.activeJob != JOB_NONE && (!hasGear || (anvil.activeJob == JOB_STONE && ReforgeType.forStone(anvil.items.get(SLOT_STONE)) == null))) {
			anvil.cancelJob(null);
			return;
		}

		if (anvil.activeJob != JOB_NONE && anvil.cachedOnline && anvil.cachedFlops > 0) {
			anvil.accumulatedFlopSec += anvil.cachedFlops;
			double cx = pos.getX() + 0.5, cy = pos.getY() + 1.05, cz = pos.getZ() + 0.5;
			serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.1, cz, 5, 0.28, 0.16, 0.28, 0.04);
			if (anvil.accumulatedFlopSec >= anvil.requiredFlopSec) {
				anvil.completeActiveJob(serverLevel, null);
				return;
			}
			anvil.setChanged();
		}

		boolean visualActive = anvil.cachedOnline && (hasGear || anvil.activeJob != JOB_NONE);
		if (state.getValue(ReforgeAnvilBlock.ACTIVE) != visualActive) {
			serverLevel.setBlock(pos, state.setValue(ReforgeAnvilBlock.ACTIVE, visualActive), Block.UPDATE_ALL);
		}
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		if (slot == SLOT_GEAR && activeJob != JOB_NONE) {
			activeJob = JOB_NONE;
			accumulatedFlopSec = 0L;
			requiredFlopSec = 0L;
		}
		syncVisuals();
	}

	private void syncVisuals() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			BlockState state = getBlockState();
			boolean visualActive = cachedOnline && (!items.get(SLOT_GEAR).isEmpty() || activeJob != JOB_NONE);
			if (state.is(DataCenters.REFORGE_ANVIL) && state.getValue(ReforgeAnvilBlock.ACTIVE) != visualActive) {
				level.setBlock(worldPosition, state.setValue(ReforgeAnvilBlock.ACTIVE, visualActive), Block.UPDATE_ALL);
			}
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void fail(ServerPlayer player, String message) {
		player.sendOverlayMessage(Component.literal(message).withStyle(ChatFormatting.RED));
		if (level != null) {
			level.playSound(null, worldPosition, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7f, 1.3f);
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
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		activeJob = input.getIntOr("active_job", JOB_NONE);
		accumulatedFlopSec = Math.max(0L, input.getLongOr("accum_flop_sec", 0L));
		requiredFlopSec = Math.max(0L, input.getLongOr("req_flop_sec", 0L));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("active_job", activeJob);
		output.putLong("accum_flop_sec", accumulatedFlopSec);
		output.putLong("req_flop_sec", requiredFlopSec);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.reforge_anvil");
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
		return new ReforgeAnvilMenu(containerId, inventory, this, this, data);
	}
}
