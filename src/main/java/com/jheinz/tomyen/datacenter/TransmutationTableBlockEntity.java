package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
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
import net.minecraft.world.phys.AABB;

/**
 * BlockEntity for the AI Transmutation Table: accumulates live FLOP-seconds from an online Data Center cluster within
 * 32 blocks (once AI Alchemy is researched), supports an optional non-consumed Sample Scan item for a 25% compute
 * discount, hallucinates Cursed Bread / Edible Iron Boots if the cluster overheats without a Safety Chip, and syncs
 * its active target item to clients for the floating holographic BER!
 */
public class TransmutationTableBlockEntity extends BaseContainerBlockEntity {
	public static final int SLOT_SAMPLE = 0;
	public static final int SLOT_OUTPUT = 1;
	public static final int SIZE = 2;

	public static final int DATA_FLOPS_LO = 0;
	public static final int DATA_FLOPS_HI = 1;
	public static final int DATA_ACCUM_0 = 2; // bits 0..14
	public static final int DATA_ACCUM_1 = 3; // bits 15..29
	public static final int DATA_ACCUM_2 = 4; // bits 30..44
	public static final int DATA_TARGET_LO = 5;
	public static final int DATA_TARGET_HI = 6;
	public static final int DATA_FLAGS = 7;
	public static final int DATA_HEAT = 8;
	public static final int DATA_COUNT = 9;

	public static final int FLAG_ONLINE = 1;
	public static final int FLAG_ALCHEMY_UNLOCKED = 2;
	public static final int FLAG_AUTO_REPEAT = 4;
	public static final int FLAG_SAMPLE_MATCH = 8;
	public static final int FLAG_OUTPUT_FULL = 16;
	public static final int FLAG_OVERHEAT_RISK = 32;
	public static final int FLAG_WORKING = 64;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private String targetItemId = "";
	private long accumulatedFlopSec;
	private long requiredFlopSec;
	private boolean autoRepeat = true;

	// Live telemetry cached on server tick for ContainerData sync
	private int cachedFlops;
	private int cachedHeat = 22;
	private boolean cachedOnline;
	private boolean cachedAlchemyUnlocked;
	private boolean cachedOverheatRisk;
	private boolean cachedWorking;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			Item target = targetItem();
			int targetRawId = target != null ? BuiltInRegistries.ITEM.getId(target) : 0;
			boolean sampleMatch = hasMatchingSample(target);
			boolean outputFull = target != null && !canAcceptOutput(target);
			int flags = (cachedOnline ? FLAG_ONLINE : 0)
					| (cachedAlchemyUnlocked ? FLAG_ALCHEMY_UNLOCKED : 0)
					| (autoRepeat ? FLAG_AUTO_REPEAT : 0)
					| (sampleMatch ? FLAG_SAMPLE_MATCH : 0)
					| (outputFull ? FLAG_OUTPUT_FULL : 0)
					| (cachedOverheatRisk ? FLAG_OVERHEAT_RISK : 0)
					| (cachedWorking ? FLAG_WORKING : 0);

			return switch (index) {
				case DATA_FLOPS_LO -> cachedFlops & 0x7FFF;
				case DATA_FLOPS_HI -> (cachedFlops >>> 15) & 0x7FFF;
				case DATA_ACCUM_0 -> (int) (accumulatedFlopSec & 0x7FFFL);
				case DATA_ACCUM_1 -> (int) ((accumulatedFlopSec >>> 15) & 0x7FFFL);
				case DATA_ACCUM_2 -> (int) ((accumulatedFlopSec >>> 30) & 0x7FFFL);
				case DATA_TARGET_LO -> targetRawId & 0x7FFF;
				case DATA_TARGET_HI -> (targetRawId >>> 15) & 0x7FFF;
				case DATA_FLAGS -> flags;
				case DATA_HEAT -> cachedHeat;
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

	public TransmutationTableBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.TRANSMUTATION_TABLE_ENTITY, pos, state);
	}

	public @Nullable Item targetItem() {
		if (targetItemId == null || targetItemId.isEmpty()) {
			return null;
		}
		Identifier id = Identifier.tryParse(targetItemId);
		if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.getValue(id);
		return TransmutationCosts.isTransmutable(item) ? item : null;
	}

	public ItemStack hologramStack() {
		Item target = targetItem();
		return target != null ? new ItemStack(target) : ItemStack.EMPTY;
	}

	public boolean isWorkingVisual() {
		BlockState state = getBlockState();
		return state.hasProperty(TransmutationTableBlock.WORKING) && state.getValue(TransmutationTableBlock.WORKING);
	}

	public String targetItemId() {
		return targetItemId;
	}

	public long accumulatedFlopSec() {
		return accumulatedFlopSec;
	}

	public long requiredFlopSec() {
		return requiredFlopSec;
	}

	public boolean autoRepeat() {
		return autoRepeat;
	}

	public boolean hasMatchingSample(@Nullable Item target) {
		if (target == null) {
			return false;
		}
		ItemStack sample = items.get(SLOT_SAMPLE);
		return !sample.isEmpty() && sample.is(target);
	}

	private boolean canAcceptOutput(Item target) {
		ItemStack out = items.get(SLOT_OUTPUT);
		return out.isEmpty() || (out.is(target) && out.getCount() < out.getMaxStackSize());
	}

	public void selectTarget(@Nullable ServerPlayer actor, String itemId) {
		Identifier parsed = Identifier.tryParse(itemId);
		if (parsed == null || !BuiltInRegistries.ITEM.containsKey(parsed)) {
			return;
		}
		Item item = BuiltInRegistries.ITEM.getValue(parsed);
		if (!TransmutationCosts.isTransmutable(item)) {
			if (actor != null) {
				actor.sendOverlayMessage(Component.literal("That item cannot be transmuted!").withStyle(ChatFormatting.RED));
			}
			return;
		}
		String canonical = BuiltInRegistries.ITEM.getKey(item).toString();
		if (canonical.equals(this.targetItemId) && this.requiredFlopSec > 0L) {
			return;
		}
		this.targetItemId = canonical;
		this.requiredFlopSec = TransmutationCosts.costFlopSeconds(item);
		this.accumulatedFlopSec = 0L;
		setChangedAndSync();
		if (actor != null) {
			long effective = TransmutationCosts.effectiveCostFlopSeconds(item, hasMatchingSample(item));
			actor.sendOverlayMessage(Component.literal("Transmutation target: ")
					.append(new ItemStack(item).getHoverName())
					.append(" (" + TransmutationCosts.formatFlopHours(effective) + ")")
					.withStyle(ChatFormatting.AQUA));
		}
	}

	public void selectFromSample(@Nullable ServerPlayer actor) {
		ItemStack sample = items.get(SLOT_SAMPLE);
		if (sample.isEmpty()) {
			if (actor != null) {
				actor.sendOverlayMessage(Component.literal("Place a sample item in the Sample slot first!")
						.withStyle(ChatFormatting.YELLOW));
			}
			return;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(sample.getItem());
		selectTarget(actor, id.toString());
	}

	public void toggleAutoRepeat(@Nullable ServerPlayer actor) {
		this.autoRepeat = !this.autoRepeat;
		setChanged();
		if (actor != null) {
			actor.sendOverlayMessage(Component.literal("Auto-Repeat: " + (autoRepeat ? "ON" : "OFF"))
					.withStyle(autoRepeat ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		}
	}

	public void cancelJob(@Nullable ServerPlayer actor) {
		if (targetItemId.isEmpty() && accumulatedFlopSec == 0L) {
			return;
		}
		this.targetItemId = "";
		this.requiredFlopSec = 0L;
		this.accumulatedFlopSec = 0L;
		this.cachedWorking = false;
		if (level instanceof ServerLevel sl) {
			BlockState state = getBlockState();
			if (state.hasProperty(TransmutationTableBlock.WORKING) && state.getValue(TransmutationTableBlock.WORKING)) {
				sl.setBlock(worldPosition, state.setValue(TransmutationTableBlock.WORKING, false), Block.UPDATE_ALL);
			}
		}
		setChangedAndSync();
		if (actor != null) {
			actor.sendOverlayMessage(Component.literal("Transmutation job cancelled.").withStyle(ChatFormatting.YELLOW));
		}
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		// Convenience: dropping a transmutable item into the Sample slot when idle auto-selects it!
		if (slot == SLOT_SAMPLE && !stack.isEmpty() && level != null && !level.isClientSide()
				&& (targetItemId.isEmpty() || accumulatedFlopSec == 0L)
				&& TransmutationCosts.isTransmutable(stack.getItem())) {
			selectTarget(null, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TransmutationTableBlockEntity table) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		// Run compute accumulation once per second (every 20 ticks)
		if (serverLevel.getGameTime() % 20L != 0L) {
			return;
		}

		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 32.0);
		boolean online = cluster != null && cluster.stats().isOnline();
		boolean alchemyUnlocked = TechTreeState.get(serverLevel).isAiAlchemyUnlocked();
		int liveFlops = online ? cluster.stats().flops() : 0;
		int heat = cluster != null ? cluster.stats().heat() : 22;
		boolean overheatRisk = online && cluster.stats().isOverheating() && !cluster.stats().hasSafetyChip();

		table.cachedOnline = online;
		table.cachedAlchemyUnlocked = alchemyUnlocked;
		table.cachedFlops = liveFlops;
		table.cachedHeat = heat;
		table.cachedOverheatRisk = overheatRisk;

		Item target = table.targetItem();
		if (target != null && table.requiredFlopSec <= 0L) {
			table.requiredFlopSec = TransmutationCosts.costFlopSeconds(target);
		}

		boolean sampleMatch = table.hasMatchingSample(target);
		long effectiveReq = target != null ? TransmutationCosts.effectiveCostFlopSeconds(target, sampleMatch) : 0L;
		boolean canOutput = target != null && table.canAcceptOutput(target);
		boolean working = online && alchemyUnlocked && target != null && effectiveReq > 0L && canOutput;
		table.cachedWorking = working;

		if (state.getValue(TransmutationTableBlock.WORKING) != working) {
			serverLevel.setBlock(pos, state.setValue(TransmutationTableBlock.WORKING, working), Block.UPDATE_ALL);
		}

		if (!working) {
			return;
		}

		// Accumulate 1 second of live FLOPS!
		table.accumulatedFlopSec += Math.max(1L, liveFlops);

		// Ambient alchemical particles drifting from the 4 emitter pylons toward the floating hologram
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 1.05;
		double cz = pos.getZ() + 0.5;
		serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.15, cz, 4, 0.32, 0.18, 0.32, 0.04);
		if (serverLevel.getGameTime() % 40L == 0L) {
			serverLevel.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 2, 0.22, 0.12, 0.22, 0.015);
		}

		if (table.accumulatedFlopSec >= effectiveReq) {
			completeTransmutation(serverLevel, pos, table, target, overheatRisk);
		} else {
			table.setChanged();
		}
	}

	private static void completeTransmutation(ServerLevel level, BlockPos pos, TransmutationTableBlockEntity table,
			Item target, boolean overheatRisk) {
		boolean hallucinated = overheatRisk && level.getRandom().nextFloat() < 0.25f;
		Item outputItem;
		if (hallucinated) {
			outputItem = level.getRandom().nextBoolean() ? DataCenters.CURSED_BREAD : DataCenters.EDIBLE_IRON_BOOTS;
		} else {
			outputItem = target;
		}

		ItemStack produced = new ItemStack(outputItem, 1);
		ItemStack existing = table.items.get(SLOT_OUTPUT);
		if (existing.isEmpty()) {
			table.items.set(SLOT_OUTPUT, produced);
		} else if (existing.is(outputItem) && existing.getCount() < existing.getMaxStackSize()) {
			existing.grow(1);
		} else {
			// E.g. hallucination item doesn't stack with already-accumulated target items -> pop cleanly on top!
			ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, produced);
			drop.setDeltaMovement(0.0, 0.18, 0.0);
			level.addFreshEntity(drop);
		}

		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 1.1;
		double cz = pos.getZ() + 0.5;
		if (hallucinated) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 24, 0.35, 0.3, 0.35, 0.14);
			level.sendParticles(ParticleTypes.SMOKE, cx, cy, cz, 14, 0.3, 0.25, 0.3, 0.04);
			level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.9f, 0.6f);
			String funnyName = outputItem == DataCenters.CURSED_BREAD ? "Cursed Bread" : "Edible Iron Boots";
			for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(20.0))) {
				p.sendOverlayMessage(Component.literal(
						"OVERHEAT HALLUCINATION! Transmutation glitched into " + funnyName + "!")
						.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
		} else {
			level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 20, 0.32, 0.3, 0.32, 0.06);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 16, 0.3, 0.25, 0.3, 0.1);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.35f);
		}

		table.accumulatedFlopSec = 0L;
		if (!table.autoRepeat) {
			table.targetItemId = "";
			table.requiredFlopSec = 0L;
			table.cachedWorking = false;
			BlockState state = table.getBlockState();
			if (state.hasProperty(TransmutationTableBlock.WORKING) && state.getValue(TransmutationTableBlock.WORKING)) {
				level.setBlock(pos, state.setValue(TransmutationTableBlock.WORKING, false), Block.UPDATE_ALL);
			}
			table.setChangedAndSync();
		} else {
			table.setChanged();
		}
	}

	private void setChangedAndSync() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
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
		targetItemId = input.getStringOr("target_item", "");
		accumulatedFlopSec = Math.max(0L, input.getLongOr("accumulated_flop_sec", 0L));
		requiredFlopSec = Math.max(0L, input.getLongOr("required_flop_sec", 0L));
		autoRepeat = input.getBooleanOr("auto_repeat", true);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putString("target_item", targetItemId != null ? targetItemId : "");
		output.putLong("accumulated_flop_sec", accumulatedFlopSec);
		output.putLong("required_flop_sec", requiredFlopSec);
		output.putBoolean("auto_repeat", autoRepeat);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.transmutation_table");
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
		return new TransmutationTableMenu(containerId, inventory, this, this, data);
	}
}
