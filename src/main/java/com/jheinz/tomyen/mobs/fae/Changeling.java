package com.jheinz.tomyen.mobs.fae;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fae.Fae;
import com.jheinz.tomyen.fae.Feywild;

/**
 * A Changeling: disguises itself as a slightly uncanny Villager and ambles near players until they step
 * within 5 blocks or strike it. Then it sheds its illusion in a burst of sparkles and giggles into a gangly
 * mossy-bark and twilight-violet fae trickster, snatches 1 small non-tool/non-armor item (stored safely in
 * NBT), and sprints away toward the nearest Fae Ring. Slaying it always returns the stolen item intact.
 */
public class Changeling extends Monster {
	private static final double CROWD_RADIUS = 48.0;
	private static final double REVEAL_RANGE = 5.0;
	private static final int VIOLET_GLINT = 0x9B59E6;

	private static final EntityDataAccessor<Boolean> DATA_REVEALED = SynchedEntityData.defineId(Changeling.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_HAS_LOOT = SynchedEntityData.defineId(Changeling.class, EntityDataSerializers.BOOLEAN);

	private ItemStack stolenItem = ItemStack.EMPTY;
	private int stealCooldown;

	public Changeling(EntityType<? extends Changeling> type, Level level) {
		super(type, level);
		xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	public static boolean checkChangelingSpawnRules(EntityType<Changeling> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (!checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		boolean rightPlace = Feywild.is(level.getLevel()) || level.getLevel().isDarkOutside();
		return rightPlace
				&& random.nextInt(4) == 0
				&& level.getEntitiesOfClass(Changeling.class, new AABB(pos).inflate(CROWD_RADIUS)).isEmpty();
	}

	@Override
	public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_REVEALED, false);
		builder.define(DATA_HAS_LOOT, false);
	}

	public boolean isRevealed() {
		return entityData.get(DATA_REVEALED);
	}

	public void setRevealed(boolean revealed) {
		entityData.set(DATA_REVEALED, revealed);
	}

	public boolean hasStolenLoot() {
		return entityData.get(DATA_HAS_LOOT);
	}

	private void syncLootFlag() {
		entityData.set(DATA_HAS_LOOT, !stolenItem.isEmpty());
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new FleeToRingOrAwayGoal());
		goalSelector.addGoal(2, new DisguisedAmbleGoal());
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, false) {
			@Override
			public boolean canUse() {
				return isRevealed() && !hasStolenLoot() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return isRevealed() && !hasStolenLoot() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.75));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return stolenItem.isEmpty() && super.removeWhenFarAway(distanceSq);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel serverLevel) || !isAlive()) {
			return;
		}
		if (stealCooldown > 0) {
			stealCooldown--;
		}
		if (!isRevealed()) {
			Player close = serverLevel.getNearestPlayer(this, REVEAL_RANGE);
			if (canRob(close)) {
				revealAndSnatch(serverLevel, close);
			}
		} else if (stolenItem.isEmpty() && stealCooldown == 0) {
			Player close = serverLevel.getNearestPlayer(this, 2.6);
			if (canRob(close)) {
				snatchOneItem(serverLevel, close);
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && isAlive() && isRevealed()) {
			boolean movingFast = getDeltaMovement().horizontalDistanceSqr() > 0.015;
			if (movingFast || random.nextInt(hasStolenLoot() ? 3 : 7) == 0) {
				level().addParticle(Fae.SPARKLE, getRandomX(0.5), getY(0.2 + random.nextDouble() * 1.4), getRandomZ(0.5),
						0.0, 0.02, 0.0);
			}
			if (hasStolenLoot() && random.nextInt(4) == 0) {
				level().addParticle(new DustParticleOptions(VIOLET_GLINT, 0.7f),
						getRandomX(0.45), getY(0.9), getRandomZ(0.45), 0.0, 0.03, 0.0);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && !isRevealed()) {
			Player attacker = source.getEntity() instanceof Player p ? p : level.getNearestPlayer(this, REVEAL_RANGE + 1.5);
			revealAndSnatch(level, canRob(attacker) ? attacker : null);
		}
		return hurt;
	}

	private boolean canRob(@Nullable Player player) {
		return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private void revealAndSnatch(ServerLevel level, @Nullable Player victim) {
		setRevealed(true);
		level.playSound(null, getX(), getY(), getZ(), Fae.FAIRY_GIGGLE, SoundSource.HOSTILE, 1.15f, 0.85f + random.nextFloat() * 0.2f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 0.9f, 1.3f);
		level.sendParticles(Fae.SPARKLE, getX(), getY(1.0), getZ(), 28, 0.45, 0.75, 0.45, 0.08);
		level.sendParticles(new DustParticleOptions(VIOLET_GLINT, 1.2f), getX(), getY(1.0), getZ(), 18, 0.45, 0.7, 0.45, 0.04);
		if (victim != null && stolenItem.isEmpty() && distanceToSqr(victim) <= (REVEAL_RANGE + 1.2) * (REVEAL_RANGE + 1.2)) {
			snatchOneItem(level, victim);
		}
	}

	/**
	 * Snatches exactly 1 small non-tool, non-armor item (preferring emeralds, gold, food, or stackable resources)
	 * and stores it safely in NBT.
	 */
	private void snatchOneItem(ServerLevel level, Player player) {
		Inventory inventory = player.getInventory();
		List<Integer> preferred = new ArrayList<>();
		List<Integer> fallback = new ArrayList<>();
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (slot == inventory.getSelectedSlot()) {
				continue;
			}
			ItemStack stack = inventory.getItem(slot);
			if (!isEligibleToSnatch(stack)) {
				continue;
			}
			if (isPreferredLoot(stack)) {
				preferred.add(slot);
			} else {
				fallback.add(slot);
			}
		}
		List<Integer> pool = !preferred.isEmpty() ? preferred : fallback;
		if (pool.isEmpty()) {
			stealCooldown = 200;
			return;
		}
		int chosenSlot = pool.get(random.nextInt(pool.size()));
		ItemStack slotStack = inventory.getItem(chosenSlot);
		ItemStack taken = slotStack.split(1);
		if (slotStack.isEmpty()) {
			inventory.setItem(chosenSlot, ItemStack.EMPTY);
		}
		inventory.setChanged();

		stolenItem = taken.copy();
		syncLootFlag();
		setPersistenceRequired();
		stealCooldown = 600;
		level.playSound(null, getX(), getY(), getZ(), Fae.FAIRY_GIGGLE, SoundSource.HOSTILE, 1.0f, 1.15f + random.nextFloat() * 0.15f);
		level.sendParticles(Fae.SPARKLE, getX(), getY(1.1), getZ(), 14, 0.35, 0.4, 0.35, 0.06);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("entity.tomyen.changeling.stole", stolenItem.getHoverName()));
		}
	}

	private static boolean isEligibleToSnatch(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (stack.getMaxStackSize() <= 1) {
			return false;
		}
		if (stack.isDamageableItem()) {
			return false;
		}
		if (stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON)) {
			return false;
		}
		return true;
	}

	private static boolean isPreferredLoot(ItemStack stack) {
		return stack.is(Items.EMERALD)
				|| stack.is(Items.GOLD_INGOT)
				|| stack.is(Items.GOLD_NUGGET)
				|| stack.is(Items.AMETHYST_SHARD)
				|| stack.is(Fae.FAE_DUST)
				|| stack.is(Fae.FAE_SILVER_INGOT)
				|| stack.is(Fae.RAW_FAE_SILVER)
				|| stack.has(DataComponents.FOOD);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		if (!stolenItem.isEmpty()) {
			spawnAtLocation(level, stolenItem.copy());
			stolenItem = ItemStack.EMPTY;
			syncLootFlag();
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Revealed", isRevealed());
		output.putInt("StealCooldown", stealCooldown);
		if (!stolenItem.isEmpty()) {
			output.store("StolenItem", ItemStack.CODEC, stolenItem);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setRevealed(input.getBooleanOr("Revealed", false));
		stealCooldown = input.getIntOr("StealCooldown", 0);
		stolenItem = input.read("StolenItem", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		syncLootFlag();
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return isRevealed() ? Fae.FAIRY_GIGGLE : SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return isRevealed() ? Fae.FAIRY_HURT : SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Fae.FAIRY_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return isRevealed() ? 0.85f + random.nextFloat() * 0.25f : 0.92f + random.nextFloat() * 0.14f;
	}

	/** While disguised, ambles casually near a player to bait them closer. */
	private class DisguisedAmbleGoal extends Goal {
		private @Nullable Player mark;
		private int repathTicks;

		DisguisedAmbleGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (isRevealed()) {
				return false;
			}
			Player nearest = level().getNearestPlayer(Changeling.this, 14.0);
			if (!canRob(nearest)) {
				return false;
			}
			mark = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return !isRevealed() && canRob(mark) && distanceToSqr(mark) < 16.0 * 16.0;
		}

		@Override
		public void start() {
			repathTicks = 0;
		}

		@Override
		public void stop() {
			mark = null;
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (mark == null) {
				return;
			}
			getLookControl().setLookAt(mark, 20.0f, 20.0f);
			if (--repathTicks <= 0) {
				repathTicks = 20;
				double distSq = distanceToSqr(mark);
				if (distSq > 3.5 * 3.5) {
					getNavigation().moveTo(mark, 0.72);
				}
			}
		}
	}

	/**
	 * Once revealed (especially with stolen loot), sprints away toward the nearest Fae Ring / Fae Grass
	 * or directly away from the player, trailing sparkles.
	 */
	private class FleeToRingOrAwayGoal extends Goal {
		private static final double SAFE_DIST = 18.0;
		private @Nullable Player chaser;
		private int repathTicks;

		FleeToRingOrAwayGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (!isRevealed()) {
				return false;
			}
			Player nearest = level().getNearestPlayer(Changeling.this, hasStolenLoot() ? SAFE_DIST : 12.0);
			if (nearest == null || !nearest.isAlive() || nearest.isSpectator()) {
				return false;
			}
			chaser = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return isRevealed() && chaser != null && chaser.isAlive()
					&& distanceToSqr(chaser) < (SAFE_DIST + 4.0) * (SAFE_DIST + 4.0);
		}

		@Override
		public void start() {
			repathTicks = 0;
		}

		@Override
		public void stop() {
			chaser = null;
		}

		@Override
		public void tick() {
			if (chaser == null) {
				return;
			}
			if (--repathTicks > 0 && getNavigation().isInProgress()) {
				return;
			}
			repathTicks = 15;
			Vec3 ringSpot = findNearestFaeRingAwayFrom(chaser.position());
			if (ringSpot != null) {
				getNavigation().moveTo(ringSpot.x, ringSpot.y, ringSpot.z, 1.5);
				return;
			}
			Vec3 escape = DefaultRandomPos.getPosAway(Changeling.this, 16, 6, chaser.position());
			if (escape != null) {
				getNavigation().moveTo(escape.x, escape.y, escape.z, 1.55);
			}
		}

		private @Nullable Vec3 findNearestFaeRingAwayFrom(Vec3 threat) {
			BlockPos origin = blockPosition();
			BlockPos best = null;
			double bestDistSq = Double.MAX_VALUE;
			double currentThreatDistSq = position().distanceToSqr(threat);
			BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
			// Coarse scan of nearby ground for Fae Grass / Fae Ring mushrooms that increase distance from threat.
			for (int dx = -24; dx <= 24; dx += 3) {
				for (int dz = -24; dz <= 24; dz += 3) {
					for (int dy = -3; dy <= 3; dy++) {
						cursor.setWithOffset(origin, dx, dy, dz);
						BlockState state = level().getBlockState(cursor);
						if (state.is(Fae.FAE_GRASS_BLOCK) || state.is(Fae.FAE_MUSHROOM)) {
							double dSelf = cursor.distSqr(origin);
							if (dSelf < 9.0) {
								continue;
							}
							double dThreat = Vec3.atCenterOf(cursor).distanceToSqr(threat);
							if (dThreat > currentThreatDistSq + 16.0 && dSelf < bestDistSq) {
								bestDistSq = dSelf;
								best = cursor.immutable();
							}
						}
					}
				}
			}
			return best == null ? null : Vec3.atBottomCenterOf(best.above());
		}
	}
}
