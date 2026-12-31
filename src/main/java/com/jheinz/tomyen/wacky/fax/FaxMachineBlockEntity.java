package com.jheinz.tomyen.wacky.fax;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.wacky.WackyMachines;

/**
 * Handles Fax Number registration, 50-tick (~2.5s) warbling modem transmission, cross-dimensional delivery,
 * safe {@link FaxNetwork} queueing for unloaded chunks, and the classic ~30% Paper Jam quirk on stacks of 2+!
 */
public class FaxMachineBlockEntity extends BlockEntity {
	private static final int TRANSMIT_TICKS = 50;
	private static final float PAPER_JAM_CHANCE = 0.30f;

	private static final float[] DIAL_PITCHES = {0.92f, 1.24f, 1.06f};
	private static final float[] MODEM_WARBLE_PITCHES = {1.85f, 0.72f, 1.96f, 1.42f, 0.66f, 2.0f, 1.28f, 1.76f};

	private String faxNumber = "";
	private String targetNumber = "";
	private ItemStack inFlight = ItemStack.EMPTY;
	private int transmitTicks;
	private int receiveFlashTicks;
	private int queuePollTimer;
	private @Nullable UUID senderUuid;

	public FaxMachineBlockEntity(BlockPos pos, BlockState state) {
		super(WackyMachines.FAX_MACHINE_ENTITY, pos, state);
	}

	public String faxNumber() {
		return faxNumber;
	}

	public String targetNumber() {
		return targetNumber;
	}

	public void setTargetNumber(String target) {
		this.targetNumber = target == null ? "" : target;
		setChanged();
	}

	public boolean isTransmitting() {
		return !inFlight.isEmpty();
	}

	public String ensureRegistered(ServerLevel level) {
		FaxNetwork net = FaxNetwork.get(level);
		String assigned = net.registerOrEnsure(level, worldPosition, faxNumber);
		if (!assigned.equals(faxNumber)) {
			faxNumber = assigned;
			setChanged();
		}
		return faxNumber;
	}

	public void startTransmission(ItemStack stack, @Nullable UUID sender) {
		this.inFlight = stack.copy();
		this.transmitTicks = 0;
		this.senderUuid = sender;
		setChanged();
	}

	public void triggerReceivePrint(ServerLevel level, BlockState state, ItemStack delivered, String fromNumber) {
		ejectPrintedFront(level, worldPosition, state, delivered);
		receiveFlashTicks = 25;
		if (state.getBlock() instanceof FaxMachineBlock && !state.getValue(FaxMachineBlock.TRANSMITTING)) {
			level.setBlock(worldPosition, state.setValue(FaxMachineBlock.TRANSMITTING, true), Block.UPDATE_ALL);
		}
		level.playSound(null, worldPosition, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1.0f, 1.05f);
		level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.45f);
		level.sendParticles(ParticleTypes.POOF,
				worldPosition.getX() + 0.5, worldPosition.getY() + 0.45, worldPosition.getZ() + 0.5,
				8, 0.2, 0.15, 0.2, 0.03);
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(10.0))) {
			p.sendOverlayMessage(Component.literal("Incoming Fax" + (fromNumber.isBlank() ? "" : " from " + fromNumber)
					+ ": " + delivered.getCount() + "x ").append(delivered.getHoverName())
					.withStyle(ChatFormatting.GREEN));
		}
		setChanged();
	}

	public int drainIncomingQueue(ServerLevel level, BlockState state) {
		if (faxNumber.isBlank()) {
			return 0;
		}
		List<ItemStack> queued = FaxNetwork.get(level).drainQueue(faxNumber);
		if (queued.isEmpty()) {
			return 0;
		}
		for (ItemStack item : queued) {
			triggerReceivePrint(level, state, item, "");
		}
		return queued.size();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FaxMachineBlockEntity fax) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (fax.faxNumber.isBlank()) {
			fax.ensureRegistered(serverLevel);
		}

		// Periodically drain any faxes that arrived while this chunk was unloaded!
		if (++fax.queuePollTimer >= 20) {
			fax.queuePollTimer = 0;
			fax.drainIncomingQueue(serverLevel, state);
		}

		// Receive print flash countdown
		if (fax.receiveFlashTicks > 0) {
			fax.receiveFlashTicks--;
			if (fax.receiveFlashTicks == 0 && fax.inFlight.isEmpty()
					&& state.getBlock() instanceof FaxMachineBlock && state.getValue(FaxMachineBlock.TRANSMITTING)) {
				serverLevel.setBlock(pos, state.setValue(FaxMachineBlock.TRANSMITTING, false), Block.UPDATE_ALL);
			}
		}

		if (fax.inFlight.isEmpty()) {
			return;
		}

		int t = fax.transmitTicks++;

		// Nostalgic 1990s fax-modem handshake melody over 50 ticks (~2.5s)!
		if (t == 0 || t == 5 || t == 10) {
			float pitch = DIAL_PITCHES[t / 5];
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.7f, pitch);
		} else if (t >= 16 && t <= 44 && (t - 16) % 4 == 0) {
			int idx = (t - 16) / 4;
			float pitch = MODEM_WARBLE_PITCHES[idx % MODEM_WARBLE_PITCHES.length];
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.65f, pitch);
			serverLevel.sendParticles(ParticleTypes.ENCHANT,
					pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
					4, 0.25, 0.2, 0.25, 0.1);
		}

		if (fax.transmitTicks >= TRANSMIT_TICKS) {
			fax.completeTransmission(serverLevel, pos, state);
		}
	}

	private void completeTransmission(ServerLevel level, BlockPos pos, BlockState state) {
		ItemStack payload = inFlight.copy();
		UUID sender = senderUuid;
		inFlight = ItemStack.EMPTY;
		transmitTicks = 0;
		senderUuid = null;
		if (receiveFlashTicks <= 0 && state.getBlock() instanceof FaxMachineBlock && state.getValue(FaxMachineBlock.TRANSMITTING)) {
			level.setBlock(pos, state.setValue(FaxMachineBlock.TRANSMITTING, false), Block.UPDATE_ALL);
		}
		setChanged();

		FaxNetwork net = FaxNetwork.get(level);
		Optional<GlobalPos> destOpt = net.lookup(targetNumber);
		if (destOpt.isEmpty()) {
			// Destination was broken/removed: safely return the stack to the sender so nothing is ever voided!
			ejectPrintedFront(level, pos, state, payload);
			level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.9f, 0.8f);
			notifySender(level, pos, sender, Component.literal("Line disconnected (" + targetNumber + ")! Returning stack.")
					.withStyle(ChatFormatting.RED));
			return;
		}

		// Classic ~30% Paper Jam quirk — ONLY when count >= 2 (NEVER destroys unique single tools/weapons/items!)
		int originalCount = payload.getCount();
		boolean jammed = false;
		if (originalCount >= 2 && level.getRandom().nextFloat() < PAPER_JAM_CHANCE) {
			int printed = Math.max(1, originalCount / 2);
			payload.setCount(printed);
			jammed = true;
			level.playSound(null, pos, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 0.95f, 0.85f);
			level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.9f, 0.7f);
			level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					12, 0.25, 0.2, 0.25, 0.04);
			notifySender(level, pos, sender, Component.literal(
					"PAPER JAM! Only printed " + printed + "/" + originalCount + " of the stack!")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		}

		GlobalPos dest = destOpt.get();
		MinecraftServer server = level.getServer();
		ServerLevel destLevel = server.getLevel(dest.dimension());
		boolean deliveredLive = false;
		if (destLevel != null && destLevel.isLoaded(dest.pos())) {
			BlockState destState = destLevel.getBlockState(dest.pos());
			if (destLevel.getBlockEntity(dest.pos()) instanceof FaxMachineBlockEntity destFax) {
				destFax.triggerReceivePrint(destLevel, destState, payload, faxNumber);
				deliveredLive = true;
			}
		}

		if (!deliveredLive) {
			// Destination chunk is unloaded — queue safely in world SavedData until it loads or is clicked!
			net.enqueue(targetNumber, payload);
		}

		if (!jammed) {
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.85f, 1.6f);
			String status = deliveredLive ? "delivered to " + targetNumber + "!" : "queued for " + targetNumber + " (prints on arrival)!";
			notifySender(level, pos, sender, Component.literal("Fax " + status).withStyle(ChatFormatting.GREEN));
		}
	}

	private static void ejectPrintedFront(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		Direction dir = state.hasProperty(FaxMachineBlock.FACING) ? state.getValue(FaxMachineBlock.FACING) : Direction.NORTH;
		double x = pos.getX() + 0.5 + dir.getStepX() * 0.65;
		double y = pos.getY() + 0.35;
		double z = pos.getZ() + 0.5 + dir.getStepZ() * 0.65;
		ItemEntity drop = new ItemEntity(level, x, y, z, stack);
		drop.setDeltaMovement(dir.getStepX() * 0.14, 0.15, dir.getStepZ() * 0.14);
		level.addFreshEntity(drop);
	}

	private static void notifySender(ServerLevel level, BlockPos pos, @Nullable UUID senderUuid, Component message) {
		if (senderUuid != null) {
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(senderUuid);
			if (player != null) {
				player.sendOverlayMessage(message);
				return;
			}
		}
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(10.0))) {
			player.sendOverlayMessage(message);
		}
	}

	@Override
	public void setChanged() {
		super.setChanged();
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
		faxNumber = input.getStringOr("fax_number", "");
		targetNumber = input.getStringOr("target_number", "");
		inFlight = input.read("in_flight", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		transmitTicks = input.getIntOr("transmit_ticks", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!faxNumber.isBlank()) {
			output.putString("fax_number", faxNumber);
		}
		if (!targetNumber.isBlank()) {
			output.putString("target_number", targetNumber);
		}
		if (!inFlight.isEmpty()) {
			output.store("in_flight", ItemStack.CODEC, inFlight);
			output.putInt("transmit_ticks", transmitTicks);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel serverLevel) {
			if (!inFlight.isEmpty()) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, inFlight);
				inFlight = ItemStack.EMPTY;
			}
			List<ItemStack> queued = FaxNetwork.get(serverLevel).unregister(faxNumber, GlobalPos.of(serverLevel.dimension(), pos.immutable()));
			for (ItemStack item : queued) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item);
			}
		}
	}
}
