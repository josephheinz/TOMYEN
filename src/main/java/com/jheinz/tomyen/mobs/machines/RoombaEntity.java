package com.jheinz.tomyen.mobs.machines;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Roomba Swarm: cute-but-menacing tiny octagonal charcoal vacuum bot with a hazard-yellow bumper, glowing cyan/green
 * LED indicators, and spinning bottom brushes. Zippy neutral nuisance swarm that zooms straight toward dropped
 * {@link ItemEntity} stacks and vacuums them into its persistent internal inventory; killing it pops ALL eaten items
 * right back out onto the ground plus occasional Tech Scrap/copper.
 */
public class RoombaEntity extends PathfinderMob {
	private static final int MAX_STACKS = 24;
	private static final double VACUUM_RANGE = 14.0;
	private static final double CROWD_RADIUS = 48.0;
	private static final int CROWD_LIMIT = 8;

	private static final EntityDataAccessor<Integer> DATA_STORED_COUNT = SynchedEntityData.defineId(RoombaEntity.class,
			EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_VACUUMING = SynchedEntityData.defineId(RoombaEntity.class,
			EntityDataSerializers.BOOLEAN);

	private final List<ItemStack> vacuumed = new ArrayList<>();

	public RoombaEntity(EntityType<? extends RoombaEntity> type, Level level) {
		super(type, level);
		xpReward = 3;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 12.0)
				.add(Attributes.ARMOR, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.FOLLOW_RANGE, 18.0)
				.add(Attributes.STEP_HEIGHT, 0.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STORED_COUNT, 0);
		builder.define(DATA_VACUUMING, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new VacuumItemsGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.02f));

		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
	}

	public static boolean checkRoombaSpawnRules(EntityType<RoombaEntity> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (!Monster.isDarkEnoughToSpawn(level, pos, random) && reason == EntitySpawnReason.NATURAL) {
			return false;
		}
		if (!checkMobSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		return level.getEntitiesOfClass(RoombaEntity.class, new AABB(pos).inflate(CROWD_RADIUS)).size() < CROWD_LIMIT;
	}

	public int storedCount() {
		return entityData.get(DATA_STORED_COUNT);
	}

	public boolean isVacuuming() {
		return entityData.get(DATA_VACUUMING);
	}

	public List<ItemStack> vacuumedItems() {
		return List.copyOf(vacuumed);
	}

	/** Tries to absorb the given stack into the Roomba's internal bin; returns true if any items were absorbed. */
	public boolean absorb(ItemStack incoming) {
		if (incoming.isEmpty()) {
			return false;
		}
		boolean absorbedAny = false;
		// Merge into existing matching stacks first.
		for (ItemStack existing : vacuumed) {
			if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, incoming)) {
				int space = existing.getMaxStackSize() - existing.getCount();
				if (space > 0) {
					int moved = Math.min(space, incoming.getCount());
					existing.grow(moved);
					incoming.shrink(moved);
					absorbedAny = true;
					if (incoming.isEmpty()) {
						break;
					}
				}
			}
		}
		// Add as a new slot if room remains.
		if (!incoming.isEmpty() && vacuumed.size() < MAX_STACKS) {
			vacuumed.add(incoming.copy());
			incoming.setCount(0);
			absorbedAny = true;
		}
		if (absorbedAny) {
			syncStoredCount();
		}
		return absorbedAny;
	}

	private void syncStoredCount() {
		int total = 0;
		for (ItemStack stack : vacuumed) {
			if (!stack.isEmpty()) {
				total += stack.getCount();
			}
		}
		entityData.set(DATA_STORED_COUNT, total);
	}

	public boolean hasRoom() {
		return vacuumed.size() < MAX_STACKS;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		// Never despawn while holding vacuumed player items!
		return vacuumed.isEmpty() && super.removeWhenFarAway(distanceSq);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		List<ItemStack> nonEmpty = vacuumed.stream().filter(s -> !s.isEmpty()).toList();
		if (!nonEmpty.isEmpty()) {
			output.store("Vacuumed", ItemStack.CODEC.listOf(), nonEmpty);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		vacuumed.clear();
		input.read("Vacuumed", ItemStack.CODEC.listOf()).ifPresent(list -> {
			for (ItemStack stack : list) {
				if (!stack.isEmpty()) {
					vacuumed.add(stack.copy());
				}
			}
		});
		syncStoredCount();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && isAlive()) {
			if (isVacuuming() && random.nextInt(3) == 0) {
				level().addParticle(ParticleTypes.CLOUD, getRandomX(0.45), getY() + 0.08, getRandomZ(0.45), 0.0, 0.02, 0.0);
			}
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (ItemStack stack : vacuumed) {
			if (!stack.isEmpty()) {
				ItemEntity popped = spawnAtLocation(level, stack.copy(), 0.2f);
				if (popped != null) {
					popped.setDeltaMovement((random.nextDouble() - 0.5) * 0.3, 0.28 + random.nextDouble() * 0.12,
							(random.nextDouble() - 0.5) * 0.3);
				}
			}
		}
		if (!vacuumed.isEmpty()) {
			level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 10, 0.3, 0.2, 0.3, 0.05);
			vacuumed.clear();
			syncStoredCount();
		}
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.COPPER_BULB_TURN_ON;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 180;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.COPPER_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.COPPER_BREAK;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (tickCount % 6 == 0) {
			playSound(SoundEvents.BREEZE_SLIDE, 0.15f, 1.7f + random.nextFloat() * 0.2f);
		}
	}

	@Override
	public float getVoicePitch() {
		return 1.7f + random.nextFloat() * 0.2f;
	}

	/** Zips straight toward dropped item stacks and vacuums them up! */
	private static final class VacuumItemsGoal extends Goal {
		private final RoombaEntity roomba;
		private @Nullable ItemEntity targetItem;
		private int repathCooldown;

		VacuumItemsGoal(RoombaEntity roomba) {
			this.roomba = roomba;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (!roomba.hasRoom()) {
				return false;
			}
			targetItem = findNearestItem();
			return targetItem != null;
		}

		@Override
		public boolean canContinueToUse() {
			return roomba.hasRoom() && targetItem != null && targetItem.isAlive() && !targetItem.getItem().isEmpty()
					&& roomba.distanceToSqr(targetItem) < (VACUUM_RANGE + 3.0) * (VACUUM_RANGE + 3.0);
		}

		@Override
		public void start() {
			repathCooldown = 0;
			roomba.entityData.set(DATA_VACUUMING, true);
		}

		@Override
		public void stop() {
			targetItem = null;
			roomba.entityData.set(DATA_VACUUMING, false);
		}

		@Override
		public void tick() {
			if (targetItem == null || !targetItem.isAlive() || targetItem.getItem().isEmpty()) {
				return;
			}
			roomba.getLookControl().setLookAt(targetItem, 30.0f, 30.0f);
			if (--repathCooldown <= 0) {
				roomba.getNavigation().moveTo(targetItem, 1.35);
				repathCooldown = 5;
			}
			if (roomba.distanceToSqr(targetItem) <= 1.35 * 1.35) {
				ItemStack stack = targetItem.getItem().copy();
				if (roomba.absorb(stack)) {
					roomba.playSound(SoundEvents.ITEM_PICKUP, 0.7f, 1.6f + roomba.random.nextFloat() * 0.3f);
					roomba.playSound(SoundEvents.BREEZE_INHALE, 0.35f, 1.8f);
					if (roomba.level() instanceof ServerLevel serverLevel) {
						serverLevel.sendParticles(ParticleTypes.CLOUD, targetItem.getX(), targetItem.getY() + 0.1, targetItem.getZ(),
								5, 0.15, 0.1, 0.15, 0.03);
					}
					if (stack.isEmpty()) {
						targetItem.discard();
					} else {
						targetItem.setItem(stack);
					}
				}
				targetItem = findNearestItem();
			}
		}

		private @Nullable ItemEntity findNearestItem() {
			List<ItemEntity> items = roomba.level().getEntitiesOfClass(ItemEntity.class,
					roomba.getBoundingBox().inflate(VACUUM_RANGE, 3.0, VACUUM_RANGE),
					e -> e.isAlive() && !e.getItem().isEmpty() && e.getAge() >= 10);
			return items.stream().min(Comparator.comparingDouble(roomba::distanceToSqr)).orElse(null);
		}
	}
}
