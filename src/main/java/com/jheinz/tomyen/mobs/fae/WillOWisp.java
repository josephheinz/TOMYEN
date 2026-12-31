package com.jheinz.tomyen.mobs.fae;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fae.Fae;
import com.jheinz.tomyen.fae.Feywild;

/**
 * A Will-o'-Wisp: an ethereal pale-cyan floating spirit with orbiting mint and violet pixel wisps.
 * Appears at night in swamps, dark woods, flower forests, and the Feywild, beckoning approaching players
 * 24–36 blocks from where they met before revealing either a sparkling Fae Treasure (50%) or a mischievous
 * Fae Trick (50%).
 */
public class WillOWisp extends PathfinderMob {
	private static final double CROWD_RADIUS = 32.0;
	private static final int CYAN_MOTE = 0x7CF7E8;
	private static final int VIOLET_MOTE = 0xA86BFF;

	private static final EntityDataAccessor<Boolean> DATA_LURING = SynchedEntityData.defineId(WillOWisp.class, EntityDataSerializers.BOOLEAN);

	private boolean resolved;
	private int beckonCooldown;

	public WillOWisp(EntityType<? extends WillOWisp> type, Level level) {
		super(type, level);
		moveControl = new FlyingMoveControl<>(this, 20, true);
		xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.FLYING_SPEED, 0.5)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	public static boolean checkWillOWispSpawnRules(EntityType<WillOWisp> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
			RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason) || reason == EntitySpawnReason.SPAWN_ITEM_USE) {
			return true;
		}
		boolean rightTime = Feywild.is(level.getLevel()) || level.getLevel().isDarkOutside();
		return rightTime
				&& level.getBlockState(pos).isAir()
				&& level.getEntitiesOfClass(WillOWisp.class, new AABB(pos).inflate(CROWD_RADIUS)).isEmpty();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_LURING, false);
	}

	public boolean isLuring() {
		return entityData.get(DATA_LURING);
	}

	private void setLuring(boolean luring) {
		entityData.set(DATA_LURING, luring);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LurePlayerGoal());
		goalSelector.addGoal(4, new WaterAvoidingRandomFlyingGoal(this, 0.8));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
		navigation.setCanOpenDoors(false);
		navigation.setCanFloat(true);
		return navigation;
	}

	@Override
	public void travel(Vec3 input) {
		if (isAlive()) {
			travelFlying(input, getSpeed());
		} else {
			super.travel(input);
		}
	}

	@Override
	protected void checkFallDamage(double fallY, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && isAlive()) {
			float chance = isLuring() ? 0.55f : 0.25f;
			if (random.nextFloat() < chance) {
				level().addParticle(Fae.SPARKLE, getRandomX(0.5), getY(0.45), getRandomZ(0.5), 0.0, 0.02, 0.0);
			}
			if (random.nextInt(4) == 0) {
				int color = random.nextBoolean() ? CYAN_MOTE : VIOLET_MOTE;
				level().addParticle(new DustParticleOptions(color, 0.65f),
						getRandomX(0.6), getY(0.2 + random.nextDouble() * 0.6), getRandomZ(0.6), 0.0, 0.02, 0.0);
			}
		} else if (level() instanceof ServerLevel level && isAlive()) {
			if (beckonCooldown > 0) {
				beckonCooldown--;
			}
			// Fade softly at daybreak outside the Feywild if not actively luring a player.
			if (!Feywild.is(level) && !isPersistenceRequired() && !isLuring() && level.isBrightOutside() && random.nextInt(160) == 0) {
				level.sendParticles(Fae.SPARKLE, getX(), getY(0.5), getZ(), 14, 0.3, 0.3, 0.3, 0.04);
				discard();
			}
		}
	}

	/** Resolves the lure: 50% sparkling Fae Treasure, 50% mischievous Fae Trick/Trap. */
	private void triggerOutcome(ServerLevel level, @Nullable Player luredPlayer) {
		if (resolved || !isAlive()) {
			return;
		}
		resolved = true;
		setLuring(false);

		if (random.nextBoolean()) {
			// --- Fae Treasure (50%) ---
			level.playSound(null, getX(), getY(), getZ(), Fae.RING_CHIME, SoundSource.NEUTRAL, 1.1f, 1.2f);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.2f, 1.35f);
			level.sendParticles(Fae.SPARKLE, getX(), getY(0.5), getZ(), 36, 0.55, 0.55, 0.55, 0.08);
			level.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 18, 0.35, 0.4, 0.35, 0.09);
			level.sendParticles(ParticleTypes.GLOW, getX(), getY(0.5), getZ(), 16, 0.45, 0.45, 0.45, 0.05);

			spawnAtLocation(level, new ItemStack(Fae.FAE_DUST, 2 + random.nextInt(3)));
			spawnAtLocation(level, new ItemStack(Items.EMERALD, 1 + random.nextInt(2)));
			spawnAtLocation(level, new ItemStack(Items.GOLD_NUGGET, 4 + random.nextInt(5)));

			if (luredPlayer instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("entity.tomyen.will_o_wisp.treasure"));
			}
		} else {
			// --- Fae Trick / Trap (50%) ---
			level.playSound(null, getX(), getY(), getZ(), Fae.FAIRY_GIGGLE, SoundSource.NEUTRAL, 1.2f, 0.9f + random.nextFloat() * 0.25f);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 0.9f, 1.2f);
			level.sendParticles(ParticleTypes.WITCH, getX(), getY(0.5), getZ(), 34, 0.7, 0.6, 0.7, 0.08);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 16, 0.5, 0.5, 0.5, 0.04);
			level.sendParticles(new DustParticleOptions(VIOLET_MOTE, 1.3f), getX(), getY(0.5), getZ(), 24, 0.75, 0.6, 0.75, 0.03);

			for (Player target : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(7.0),
					p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
				target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0), this);
				target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 80, 0), this);
				if (target instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("entity.tomyen.will_o_wisp.trick"));
				}
			}

			// Summon 2 mischievous bats or silverfish!
			boolean useSilverfish = random.nextBoolean();
			for (int i = 0; i < 2; i++) {
				Mob prankster = (useSilverfish ? EntityTypes.SILVERFISH : EntityTypes.BAT)
						.create(level, EntitySpawnReason.MOB_SUMMONED);
				if (prankster == null) {
					continue;
				}
				double angle = random.nextDouble() * Mth.TWO_PI;
				double sx = getX() + Math.cos(angle) * 1.4;
				double sz = getZ() + Math.sin(angle) * 1.4;
				double sy = useSilverfish ? Math.max(level.getMinY() + 1, getY()) : getY() + 0.4;
				prankster.snapTo(sx, sy, sz, random.nextFloat() * 360.0f, 0.0f);
				prankster.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(sx, sy, sz)),
						EntitySpawnReason.MOB_SUMMONED, null);
				if (luredPlayer != null && !luredPlayer.isCreative() && !luredPlayer.isSpectator()) {
					prankster.setTarget(luredPlayer);
				}
				level.addFreshEntity(prankster);
				level.sendParticles(Fae.SPARKLE, sx, sy + 0.3, sz, 8, 0.25, 0.25, 0.25, 0.04);
			}
		}

		discard();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Resolved", resolved);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		resolved = input.getBooleanOr("Resolved", false);
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return Fae.FAIRY_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Fae.FAIRY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Fae.FAIRY_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.55f;
	}

	@Override
	public float getVoicePitch() {
		return 0.72f + random.nextFloat() * 0.16f;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
	}

	/**
	 * Gently hovers 5–9 blocks ahead of an approaching player, leading them 24–36 blocks away from where
	 * they met. Upon arriving or getting cornered, triggers the 50/50 treasure-or-trick outcome.
	 */
	private class LurePlayerGoal extends Goal {
		private static final double NOTICE_RANGE = 14.0;
		private static final double ABANDON_RANGE = 22.0;

		private @Nullable Player follower;
		private Vec3 startPos = Vec3.ZERO;
		private Vec3 destination = Vec3.ZERO;
		private Vec3 lureDir = new Vec3(1.0, 0.0, 0.0);
		private double targetDistance;
		private int lureTicks;
		private int corneredTicks;
		private Vec3 lastCheckPos = Vec3.ZERO;

		LurePlayerGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		private boolean isValidFollower(@Nullable Player player) {
			return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator();
		}

		@Override
		public boolean canUse() {
			if (resolved) {
				return false;
			}
			Player nearest = level().getNearestPlayer(WillOWisp.this, NOTICE_RANGE);
			if (!isValidFollower(nearest)) {
				return false;
			}
			follower = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return !resolved
					&& isValidFollower(follower)
					&& distanceToSqr(follower) < ABANDON_RANGE * ABANDON_RANGE
					&& lureTicks < 900;
		}

		@Override
		public void start() {
			lureTicks = 0;
			corneredTicks = 0;
			startPos = position();
			lastCheckPos = startPos;
			targetDistance = 24.0 + random.nextDouble() * 12.0; // 24–36 blocks

			// Lead generally away from the player with a slight mysterious twist.
			Vec3 away = position().subtract(follower.position()).multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() < 1.0e-4) {
				float angle = random.nextFloat() * Mth.TWO_PI;
				away = new Vec3(Mth.cos(angle), 0.0, Mth.sin(angle));
			} else {
				away = away.normalize();
			}
			float twist = (random.nextFloat() - 0.5f) * 0.9f;
			double dx = away.x * Mth.cos(twist) - away.z * Mth.sin(twist);
			double dz = away.x * Mth.sin(twist) + away.z * Mth.cos(twist);
			lureDir = new Vec3(dx, 0.0, dz).normalize();
			destination = computeHoverPoint(startPos.x + lureDir.x * targetDistance, startPos.z + lureDir.z * targetDistance);
			setLuring(true);
		}

		@Override
		public void stop() {
			follower = null;
			setLuring(false);
			getNavigation().stop();
		}

		private Vec3 computeHoverPoint(double x, double z) {
			int surfaceY = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			double hoverY = Math.max(level().getMinY() + 2, surfaceY) + 1.8;
			return new Vec3(x, hoverY, z);
		}

		@Override
		public void tick() {
			if (!(level() instanceof ServerLevel serverLevel) || follower == null) {
				return;
			}
			lureTicks++;
			getLookControl().setLookAt(follower, 30.0f, 30.0f);

			double distFromStart = Math.hypot(getX() - startPos.x, getZ() - startPos.z);
			double distToDest = Math.hypot(destination.x - getX(), destination.z - getZ());
			double distToPlayer = Math.hypot(follower.getX() - getX(), follower.getZ() - getZ());

			// Reached destination (24–36 blocks away from meeting point) with the player nearby!
			if ((distFromStart >= targetDistance - 2.0 || distToDest < 3.5) && distToPlayer < 10.5) {
				triggerOutcome(serverLevel, follower);
				return;
			}

			// Detect being cornered (player hugs the wisp or it cannot advance while player is close).
			if (distToPlayer < 2.7) {
				corneredTicks += 2;
			} else if (lureTicks % 20 == 0) {
				double moved = position().distanceTo(lastCheckPos);
				lastCheckPos = position();
				if (moved < 0.75 && distToPlayer < 6.5) {
					corneredTicks += 14;
				} else {
					corneredTicks = Math.max(0, corneredTicks - 6);
				}
			}

			if (corneredTicks >= 36 && lureTicks >= 30) {
				triggerOutcome(serverLevel, follower);
				return;
			}

			// Gently hover 5–9 blocks ahead of the player along the lure direction.
			if (distToPlayer < 9.0) {
				if (lureTicks % 6 == 1) {
					double playerProgress = (follower.getX() - startPos.x) * lureDir.x + (follower.getZ() - startPos.z) * lureDir.z;
					double desiredProgress = Mth.clamp(playerProgress + 7.2, 6.0, targetDistance);
					Vec3 waypoint = computeHoverPoint(
							startPos.x + lureDir.x * desiredProgress,
							startPos.z + lureDir.z * desiredProgress);
					getNavigation().moveTo(waypoint.x, waypoint.y, waypoint.z, 1.25);
				}
			} else {
				// Wait and beckon if player falls behind (> 9 blocks).
				getNavigation().stop();
				if (beckonCooldown == 0) {
					beckonCooldown = 45;
					serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
							SoundSource.NEUTRAL, 0.7f, 1.4f + random.nextFloat() * 0.2f);
					serverLevel.sendParticles(Fae.SPARKLE, getX(), getY(0.5), getZ(), 10, 0.3, 0.3, 0.3, 0.03);
				}
			}
		}
	}
}
