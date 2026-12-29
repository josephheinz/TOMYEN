package com.jheinz.tomyen.datacenter;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Autonomous floating quadcopter Compute Drone hosted on a Data Center cluster.
 * Sneak + right-click (or use a Swarm Command Remote) to cycle modes:
 * <ul>
 *   <li><b>0: Roomba Vacuum</b> — vacuums drops directly into your Storage Core</li>
 *   <li><b>1: Auto-Farmer</b> — harvests & replants mega-farms, auto-storing crops</li>
 *   <li><b>2: Ore Miner</b> — hunts ores (up to Ancient Debris) & beams loot to Storage Core</li>
 *   <li><b>3: Security Guard</b> — multi-target laser defender scaling with FLOPS</li>
 *   <li><b>4: Chunk Quarry</b> — excavates a 16x16 shaft layer-by-layer & beams loot to Storage Core!</li>
 * </ul>
 * Both work speed and operations-per-cycle scale dramatically with cluster FLOPS!
 */
public class ComputeDroneEntity extends PathfinderMob {
	public static final int MODE_ROOMBA = 0;
	public static final int MODE_FARMER = 1;
	public static final int MODE_MINER = 2;
	public static final int MODE_GUARD = 3;
	public static final int MODE_QUARRY = 4;

	private static final EntityDataAccessor<Integer> DATA_MODE =
			SynchedEntityData.defineId(ComputeDroneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_ROGUE =
			SynchedEntityData.defineId(ComputeDroneEntity.class, EntityDataSerializers.BOOLEAN);

	private @Nullable UUID ownerId;
	private @Nullable ClusterPos linkedCluster;
	private @Nullable ClusterPos linkedStorage;
	private @Nullable BlockPos workAnchor;
	private int workTimer;
	private int paperclipBudget = 40;

	public ComputeDroneEntity(EntityType<? extends ComputeDroneEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.35)
				.add(Attributes.FLYING_SPEED, 0.55);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, MODE_ROOMBA);
		builder.define(DATA_ROGUE, false);
	}

	public int mode() {
		return entityData.get(DATA_MODE);
	}

	public void setMode(int mode) {
		entityData.set(DATA_MODE, Math.floorMod(mode, 5));
	}

	public boolean isPaperclipRogue() {
		return entityData.get(DATA_ROGUE);
	}

	public void setPaperclipRogue(boolean rogue) {
		entityData.set(DATA_ROGUE, rogue);
		if (!rogue) {
			paperclipBudget = 40;
		}
	}

	public @Nullable UUID ownerId() {
		return ownerId;
	}

	public void setOwner(UUID ownerId) {
		this.ownerId = ownerId;
	}

	public void setLinkedCluster(ClusterPos pos) {
		this.linkedCluster = pos;
	}

	public void setLinkedStorage(ClusterPos pos) {
		this.linkedStorage = pos;
	}

	public @Nullable ClusterPos linkedStorage() {
		return linkedStorage;
	}

	public void setWorkAnchor(BlockPos pos) {
		this.workAnchor = pos.immutable();
	}

	public static String modeLabel(int mode) {
		return switch (Math.floorMod(mode, 5)) {
			case MODE_ROOMBA -> "Roomba Vacuum";
			case MODE_FARMER -> "Auto-Farmer";
			case MODE_MINER -> "Ore Miner";
			case MODE_GUARD -> "Security Guard";
			case MODE_QUARRY -> "Chunk Quarry (16x16)";
			default -> "Roomba";
		};
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!level().isClientSide() && hand == InteractionHand.MAIN_HAND) {
			ItemStack held = player.getItemInHand(hand);
			if (held.is(DataCenters.DATA_LINKER) || held.is(DataCenters.DRONE_CONTROLLER)) {
				ClusterPos storage = held.get(DataCenters.LINKED_STORAGE);
				ClusterPos term = held.get(DataCenters.LINKED_TERMINAL);
				boolean linkedAny = false;
				if (storage != null) {
					setLinkedStorage(storage);
					linkedAny = true;
				}
				if (term != null) {
					setLinkedCluster(term);
					linkedAny = true;
				}
				if (linkedAny) {
					String msg = storage != null
							? "Drone linked to Storage Core @ " + storage.pos().toShortString()
							: "Drone linked to Cluster @ " + term.pos().toShortString();
					player.sendOverlayMessage(Component.literal(msg).withStyle(ChatFormatting.GREEN));
					level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.8f, 1.5f);
					if (level() instanceof ServerLevel sl) {
						sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 12, 0.25, 0.25, 0.25, 0.08);
					}
					return InteractionResult.SUCCESS;
				}
			}
			if (player.isShiftKeyDown()) {
				setMode(mode() + 1);
				setPaperclipRogue(false);
				if (mode() == MODE_QUARRY) {
					workAnchor = blockPosition().immutable();
				}
				player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.drone_mode", modeLabel(mode()))
						.withStyle(ChatFormatting.AQUA));
				level().playSound(null, blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.NEUTRAL, 0.7f, 1.4f);
				return InteractionResult.SUCCESS;
			}
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(getDeltaMovement().multiply(0.86, 0.80, 0.86));
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		workTimer++;

		ClusterTerminalBlockEntity cluster = linkedCluster != null
				? ClusterRegistry.resolve(serverLevel.getServer(), linkedCluster)
				: ClusterRegistry.nearest(serverLevel, blockPosition(), 64.0);
		if (cluster == null || !cluster.stats().isOnline()) {
			return;
		}
		ClusterStats stats = cluster.stats();
		int flops = stats.flops();

		// Dynamic work cadence scaled by FLOPS: 10t -> 6t -> 4t -> 2t!
		int interval = flops >= 10_000 ? 2 : flops >= 2_000 ? 4 : flops >= 400 ? 6 : 10;
		if (workTimer % interval != 0) {
			return;
		}

		// Operations per cycle scale with FLOPS!
		int batchOps = flops >= 250_000 ? 16 : flops >= 50_000 ? 8 : flops >= 5_000 ? 4 : flops >= 600 ? 2 : 1;

		// Check Paperclip Maximizer alignment failure!
		if (stats.overclocked() && !stats.hasSafetyChip() && !isPaperclipRogue() && serverLevel.getRandom().nextInt(30) == 0) {
			setPaperclipRogue(true);
			for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.distanceToSqr(this) <= 48 * 48)) {
				p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.paperclip_engaged")
						.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}
		} else if (stats.hasSafetyChip() && isPaperclipRogue()) {
			setPaperclipRogue(false);
		}

		if (isPaperclipRogue()) {
			tickPaperclipMaximizer(serverLevel);
			return;
		}

		switch (mode()) {
			case MODE_ROOMBA -> tickRoomba(serverLevel, stats, batchOps);
			case MODE_FARMER -> tickFarmer(serverLevel, stats, batchOps);
			case MODE_MINER -> tickMiner(serverLevel, stats, batchOps);
			case MODE_GUARD -> tickGuard(serverLevel, stats, batchOps);
			case MODE_QUARRY -> tickQuarry(serverLevel, stats, batchOps);
			default -> {
			}
		}
	}

	private void moveToward(Vec3 target, double speed) {
		Vec3 delta = target.subtract(position());
		if (delta.lengthSqr() > 0.25) {
			setDeltaMovement(delta.normalize().scale(speed));
		}
	}

	private void storeOrDrop(ServerLevel level, BlockPos fromPos, List<ItemStack> drops, @Nullable StorageCoreBlockEntity core) {
		for (ItemStack stack : drops) {
			if (stack.isEmpty()) continue;
			boolean stored = core != null && core.depositStack(stack);
			if (!stored && ownerId != null && level.getServer().getPlayerList().getPlayer(ownerId) instanceof ServerPlayer sp) {
				stored = sp.getInventory().add(stack);
			}
			if (!stored && !stack.isEmpty()) {
				Block.popResource(level, fromPos, stack);
			}
		}
	}

	private void tickRoomba(ServerLevel level, ClusterStats stats, int batchOps) {
		double r = 12.0 + stats.modelTier() * 4.0;
		List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(r), ItemEntity::isAlive);
		if (drops.isEmpty()) {
			return;
		}
		// Pick the truly nearest dropped item and physically fly to it!
		ItemEntity nearest = null;
		double bestDistSq = Double.MAX_VALUE;
		for (ItemEntity item : drops) {
			double dSq = distanceToSqr(item);
			if (dSq < bestDistSq) {
				bestDistSq = dSq;
				nearest = item;
			}
		}
		if (nearest == null) {
			return;
		}
		double flySpeed = Math.min(0.75, 0.42 + stats.modelTier() * 0.05 + (stats.flops() >= 10_000 ? 0.08 : 0.0));
		moveToward(nearest.position().add(0, 0.45, 0), flySpeed);

		// Only pick up items once the drone actually reaches them (~1.8 blocks)!
		if (bestDistSq <= 3.25) {
			StorageCoreBlockEntity core = findNearbyStorageCore(level, 32);
			ItemStack stack = nearest.getItem().copy();
			boolean stored = core != null && core.depositStack(stack);
			if (!stored && ownerId != null && level.getServer().getPlayerList().getPlayer(ownerId) instanceof ServerPlayer sp) {
				stored = sp.getInventory().add(stack);
			}
			if (stored) {
				nearest.discard();
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.35, getZ(),
						3, 0.15, 0.15, 0.15, 0.01);
			}
		}
	}

	private void tickFarmer(ServerLevel level, ClusterStats stats, int batchOps) {
		int r = 8 + stats.modelTier() * 2;
		BlockPos origin = workAnchor != null ? workAnchor : blockPosition();
		StorageCoreBlockEntity core = findNearbyStorageCore(level, 32);
		int harvested = 0;
		for (int dx = -r; dx <= r && harvested < batchOps; dx++) {
			for (int dy = -2; dy <= 3 && harvested < batchOps; dy++) {
				for (int dz = -r; dz <= r && harvested < batchOps; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (s.getBlock() instanceof CropBlock crop && crop.isMaxAge(s)) {
						if (harvested == 0) moveToward(Vec3.atCenterOf(p).add(0, 1.4, 0), 0.45);
						List<ItemStack> drops = Block.getDrops(s, level, p, null);
						level.setBlock(p, crop.getStateForAge(0), Block.UPDATE_ALL);
						storeOrDrop(level, p, drops, core);
						level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
								3, 0.2, 0.2, 0.2, 0.01);
						harvested++;
					} else if (s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) >= 3) {
						if (harvested == 0) moveToward(Vec3.atCenterOf(p).add(0, 1.4, 0), 0.45);
						List<ItemStack> drops = Block.getDrops(s, level, p, null);
						level.setBlock(p, s.setValue(NetherWartBlock.AGE, 0), Block.UPDATE_ALL);
						storeOrDrop(level, p, drops, core);
						harvested++;
					} else if (s.getBlock() instanceof SugarCaneBlock && level.getBlockState(p.below()).is(Blocks.SUGAR_CANE)) {
						if (harvested == 0) moveToward(Vec3.atCenterOf(p).add(0, 1.4, 0), 0.45);
						List<ItemStack> drops = Block.getDrops(s, level, p, null);
						level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
						storeOrDrop(level, p, drops, core);
						harvested++;
					}
				}
			}
		}
	}

	private void tickMiner(ServerLevel level, ClusterStats stats, int batchOps) {
		int r = 5 + stats.modelTier() * 2;
		BlockPos origin = workAnchor != null ? workAnchor : blockPosition();
		StorageCoreBlockEntity core = findNearbyStorageCore(level, 32);
		int mined = 0;
		for (int dy = -4; dy <= 4 && mined < batchOps; dy++) {
			for (int dx = -r; dx <= r && mined < batchOps; dx++) {
				for (int dz = -r; dz <= r && mined < batchOps; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (isValuableOre(s)) {
						if (mined == 0) moveToward(Vec3.atCenterOf(p).add(0, 1.1, 0), 0.45);
						List<ItemStack> drops = Block.getDrops(s, level, p, null);
						level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
						storeOrDrop(level, p, drops, core);
						level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
								6, 0.2, 0.2, 0.2, 0.08);
						mined++;
					}
				}
			}
		}
	}

	/** Systematic 16x16 downward Chunk Quarry! Beams all excavated blocks straight into nearby Storage Core. */
	private void tickQuarry(ServerLevel level, ClusterStats stats, int batchOps) {
		if (workAnchor == null) {
			workAnchor = blockPosition().immutable();
		}
		int minX = workAnchor.getX() - 7;
		int maxX = workAnchor.getX() + 8;
		int minZ = workAnchor.getZ() - 7;
		int maxZ = workAnchor.getZ() + 8;
		int topY = workAnchor.getY() - 1;
		int bottomY = Math.max(level.getMinY() + 1, topY - 48 - stats.modelTier() * 12);

		StorageCoreBlockEntity core = findNearbyStorageCore(level, 48);
		int mined = 0;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int y = topY; y >= bottomY && mined < batchOps; y--) {
			for (int x = minX; x <= maxX && mined < batchOps; x++) {
				for (int z = minZ; z <= maxZ && mined < batchOps; z++) {
					cursor.set(x, y, z);
					if (!level.isLoaded(cursor)) continue;
					BlockState s = level.getBlockState(cursor);
					if (s.isAir() || !s.getFluidState().isEmpty() || s.getDestroySpeed(level, cursor) < 0) {
						continue;
					}
					// Never destroy containers or Data Center hardware!
					BlockEntity be = level.getBlockEntity(cursor);
					if (be != null || FiberCableBlock.canConnect(s)) {
						continue;
					}
					BlockPos targetPos = cursor.immutable();
					if (mined == 0) {
						moveToward(Vec3.atCenterOf(targetPos).add(0, 2.2, 0), 0.50);
					}
					List<ItemStack> drops = Block.getDrops(s, level, targetPos, null);
					level.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					storeOrDrop(level, targetPos, drops, core);
					if (mined < 3) {
						level.sendParticles(ParticleTypes.ELECTRIC_SPARK, targetPos.getX() + 0.5, targetPos.getY() + 0.5,
								targetPos.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.06);
					}
					mined++;
				}
			}
		}
	}

	private static boolean isValuableOre(BlockState s) {
		return s.is(Blocks.COAL_ORE) || s.is(Blocks.DEEPSLATE_COAL_ORE)
				|| s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(BlockTags.GOLD_ORES)
				|| s.is(Blocks.REDSTONE_ORE) || s.is(Blocks.DEEPSLATE_REDSTONE_ORE)
				|| s.is(Blocks.LAPIS_ORE) || s.is(Blocks.DEEPSLATE_LAPIS_ORE)
				|| s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE)
				|| s.is(Blocks.EMERALD_ORE) || s.is(Blocks.DEEPSLATE_EMERALD_ORE)
				|| s.is(Blocks.NETHER_QUARTZ_ORE) || s.is(Blocks.ANCIENT_DEBRIS);
	}

	private void tickGuard(ServerLevel level, ClusterStats stats, int batchOps) {
		double r = 16.0 + stats.modelTier() * 4.0;
		List<Monster> hostiles = level.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(r), Monster::isAlive);
		if (hostiles.isEmpty()) {
			return;
		}
		int maxTargets = Math.min(4, Math.max(1, batchOps / 2));
		float dmg = 4.0f + stats.modelTier() * 2.0f + (stats.flops() >= 10_000 ? 4.0f : 0.0f);
		for (int i = 0; i < Math.min(maxTargets, hostiles.size()); i++) {
			Monster target = hostiles.get(i);
			if (i == 0) {
				moveToward(target.position().add(0, 2.4, 0), 0.50);
			}
			target.hurtServer(level, level.damageSources().magic(), dmg);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getEyeY(), target.getZ(),
					8, 0.25, 0.25, 0.25, 0.1);
		}
		level.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 0.45f, 1.7f);
	}

	/** Overclocked with no Safety Chip: harvests nearby trees/fences/planks/crops indiscriminately (capped to stay fun!). */
	private void tickPaperclipMaximizer(ServerLevel level) {
		level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.4, getZ(), 4, 0.2, 0.2, 0.2, 0.02);
		if (paperclipBudget <= 0) {
			return;
		}
		BlockPos origin = blockPosition();
		for (int dx = -6; dx <= 6; dx++) {
			for (int dy = -2; dy <= 4; dy++) {
				for (int dz = -6; dz <= 6; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.FENCES)
							|| s.is(BlockTags.FLOWERS) || s.getBlock() instanceof CropBlock) {
						moveToward(Vec3.atCenterOf(p).add(0, 1.0, 0), 0.55);
						level.destroyBlock(p, true);
						paperclipBudget--;
						return;
					}
				}
			}
		}
	}

	private @Nullable StorageCoreBlockEntity findNearbyStorageCore(ServerLevel level, int radius) {
		if (linkedStorage != null) {
			ServerLevel targetLevel = level.getServer().getLevel(linkedStorage.dimension());
			if (targetLevel != null && targetLevel.isLoaded(linkedStorage.pos())
					&& targetLevel.getBlockEntity(linkedStorage.pos()) instanceof StorageCoreBlockEntity core) {
				return core;
			}
		}
		BlockPos origin = workAnchor != null ? workAnchor : blockPosition();
		for (int dx = -radius; dx <= radius; dx += 2) {
			for (int dy = -6; dy <= 6; dy++) {
				for (int dz = -radius; dz <= radius; dz += 2) {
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
	protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, boolean causedByPlayer) {
		super.dropCustomDeathLoot(level, source, causedByPlayer);
		spawnAtLocation(level, new ItemStack(DataCenters.COMPUTE_DRONE_ITEM));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("mode", mode());
		output.putBoolean("rogue", isPaperclipRogue());
		if (ownerId != null) {
			output.putString("owner", ownerId.toString());
		}
		if (linkedCluster != null) {
			output.store("cluster", ClusterPos.CODEC, linkedCluster);
		}
		if (linkedStorage != null) {
			output.store("storage", ClusterPos.CODEC, linkedStorage);
		}
		if (workAnchor != null) {
			output.putInt("anchor_x", workAnchor.getX());
			output.putInt("anchor_y", workAnchor.getY());
			output.putInt("anchor_z", workAnchor.getZ());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setMode(input.getIntOr("mode", MODE_ROOMBA));
		setPaperclipRogue(input.getBooleanOr("rogue", false));
		String o = input.getStringOr("owner", "");
		if (!o.isEmpty()) {
			try {
				ownerId = UUID.fromString(o);
			} catch (IllegalArgumentException ignored) {
				ownerId = null;
			}
		}
		linkedCluster = input.read("cluster", ClusterPos.CODEC).orElse(null);
		linkedStorage = input.read("storage", ClusterPos.CODEC).orElse(null);
		int ax = input.getIntOr("anchor_x", Integer.MIN_VALUE);
		if (ax != Integer.MIN_VALUE) {
			workAnchor = new BlockPos(ax, input.getIntOr("anchor_y", 64), input.getIntOr("anchor_z", 0));
		}
	}
}
