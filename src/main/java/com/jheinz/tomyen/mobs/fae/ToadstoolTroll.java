package com.jheinz.tomyen.mobs.fae;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fae.Fae;

/**
 * A Toadstool Troll: a towering hunched Feywild brute of mossy stone and gnarled fae-wood limbs crowned with
 * glowing red-and-magenta Fae Mushrooms. Strikes with slow, crushing high-knockback slams and periodically
 * stomps the earth to release a 4-block Fungal Spore Cloud that inflicts Nausea and Slowness.
 */
public class ToadstoolTroll extends Monster {
	public static final byte ACTION_IDLE = 0;
	public static final byte ACTION_MELEE_SLAM = 1;
	public static final byte ACTION_SPORE_STOMP = 2;

	public static final int MELEE_TICKS = 22;
	public static final int MELEE_HIT_TICK = 13;
	public static final int STOMP_TICKS = 30;
	public static final int STOMP_HIT_TICK = 18;
	public static final double SPORE_RADIUS = 4.0;

	private static final double CROWD_RADIUS = 56.0;
	private static final int GOLD_DUST = 0xF5D060;
	private static final int MAGENTA_SPORE = 0xE6458C;

	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(ToadstoolTroll.class, EntityDataSerializers.BYTE);

	// Client-side animation timer.
	private byte clientAction = ACTION_IDLE;
	private int clientActionTicks;

	public ToadstoolTroll(EntityType<? extends ToadstoolTroll> type, Level level) {
		super(type, level);
		xpReward = 20;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 75.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.ATTACK_KNOCKBACK, 2.4)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.STEP_HEIGHT, 1.1);
	}

	public static boolean checkToadstoolTrollSpawnRules(EntityType<ToadstoolTroll> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return checkMobSpawnRules(type, level, reason, pos, random);
		}
		return checkMobSpawnRules(type, level, reason, pos, random)
				&& random.nextInt(5) == 0
				&& level.getEntitiesOfClass(ToadstoolTroll.class, new AABB(pos).inflate(CROWD_RADIUS)).isEmpty();
	}

	@Override
	public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
		return level.getDifficulty() != Difficulty.PEACEFUL;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_IDLE);
	}

	public byte getAction() {
		return entityData.get(DATA_ACTION);
	}

	void setAction(byte action) {
		entityData.set(DATA_ACTION, action);
	}

	/** Client side: normalized 0..1 progress of the current attack animation. */
	public float actionProgress(float partialTicks) {
		byte action = getAction();
		int duration = action == ACTION_MELEE_SLAM ? MELEE_TICKS : action == ACTION_SPORE_STOMP ? STOMP_TICKS : 0;
		return duration == 0 ? 0.0f : Mth.clamp((clientActionTicks + partialTicks) / duration, 0.0f, 1.0f);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new TrollCombatGoal());
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			byte action = getAction();
			if (action != clientAction) {
				clientAction = action;
				clientActionTicks = 0;
			} else if (action != ACTION_IDLE) {
				clientActionTicks++;
			}
			// Drifting golden Fae Dust around its heavy mossy fists & fungal shoulders.
			if (isAlive() && random.nextInt(4) == 0) {
				level().addParticle(new DustParticleOptions(GOLD_DUST, 0.85f),
						getRandomX(0.95), getY(0.15 + random.nextDouble() * 0.75), getRandomZ(0.95),
						0.0, 0.02, 0.0);
			}
			if (isAlive() && random.nextInt(12) == 0) {
				level().addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,
						getRandomX(0.8), getY(0.85), getRandomZ(0.8), 0.0, 0.01, 0.0);
			}
		}
	}

	private boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	/** Slow, heavy melee slam with massive knockback. */
	private void performMeleeSlam(ServerLevel level, LivingEntity target) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.3f, 0.7f);
		if (isValidTarget(target) && distanceToSqr(target) <= 3.8 * 3.8 && doHurtTarget(level, target)) {
			Vec3 away = target.position().subtract(position()).multiply(1.0, 0.0, 1.0);
			away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
			target.setDeltaMovement(target.getDeltaMovement().add(away.x * 0.65, 0.45, away.z * 0.65));
			target.needsSync = true;
			level.sendParticles(new DustParticleOptions(GOLD_DUST, 1.1f),
					target.getX(), target.getY(0.6), target.getZ(), 14, 0.4, 0.4, 0.4, 0.05);
		}
	}

	/** Stomps the earth, erupting a 4-block Fungal Spore Cloud that inflicts Nausea and Slowness. */
	private void performSporeStomp(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 1.2f, 0.65f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.MOSS_BREAK, SoundSource.HOSTILE, 1.4f, 0.7f);
		level.playSound(null, getX(), getY(), getZ(), Fae.RING_CHIME, SoundSource.HOSTILE, 0.8f, 0.55f);

		BlockState ground = level.getBlockState(blockPosition().below());
		if (ground.isAir()) {
			ground = Blocks.MOSS_BLOCK.defaultBlockState();
		}

		int ringCount = 36;
		for (int i = 0; i < ringCount; i++) {
			float angle = i * Mth.TWO_PI / ringCount;
			double cos = Mth.cos(angle);
			double sin = Mth.sin(angle);
			double rx = getX() + cos * (SPORE_RADIUS * 0.55);
			double rz = getZ() + sin * (SPORE_RADIUS * 0.55);
			level.sendParticles(Fae.SPARKLE, rx, getY() + 0.35, rz, 1, 0.25, 0.2, 0.25, 0.04);
			level.sendParticles(new DustParticleOptions(MAGENTA_SPORE, 1.35f),
					getX() + cos * (SPORE_RADIUS * 0.75), getY() + 0.5, getZ() + sin * (SPORE_RADIUS * 0.75),
					1, 0.3, 0.25, 0.3, 0.02);
			if (i % 2 == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
						getX(), getY() + 0.15, getZ(), 0, cos, 0.22, sin, 0.45);
			}
		}
		level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY(0.5), getZ(), 28, 2.2, 0.8, 2.2, 0.05);
		level.sendParticles(new DustParticleOptions(GOLD_DUST, 1.2f), getX(), getY(0.4), getZ(), 20, 2.0, 0.5, 2.0, 0.03);

		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(SPORE_RADIUS, 2.0, SPORE_RADIUS),
				e -> !(e instanceof ToadstoolTroll) && isValidTarget(e))) {
			double dist = Math.hypot(victim.getX() - getX(), victim.getZ() - getZ());
			if (dist > SPORE_RADIUS + 0.5) {
				continue;
			}
			victim.hurtServer(level, source, 6.0f);
			victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), this);
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), this);
			Vec3 away = victim.position().subtract(position()).multiply(1.0, 0.0, 1.0);
			away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
			victim.setDeltaMovement(victim.getDeltaMovement().add(away.x * 0.45, 0.28, away.z * 0.45));
			victim.needsSync = true;
		}
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return SoundEvents.RAVAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.RAVAGER_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.IRON_GOLEM_STEP, 0.9f, 0.65f);
		playSound(SoundEvents.MOSS_STEP, 0.7f, 0.8f);
	}

	@Override
	public float getVoicePitch() {
		return 0.62f + random.nextFloat() * 0.12f;
	}

	/** Heavy lumbering melee + periodic Fungal Spore Cloud stomp AI. */
	private class TrollCombatGoal extends Goal {
		private int actionTimer;
		private int meleeCooldown;
		private int stompCooldown = 80;
		private int repathTicks;

		TrollCombatGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return isValidTarget(getTarget());
		}

		@Override
		public boolean canContinueToUse() {
			return isValidTarget(getTarget()) || getAction() != ACTION_IDLE;
		}

		@Override
		public void start() {
			repathTicks = 0;
		}

		@Override
		public void stop() {
			setAction(ACTION_IDLE);
			actionTimer = 0;
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (!(level() instanceof ServerLevel serverLevel)) {
				return;
			}
			LivingEntity target = getTarget();
			if (meleeCooldown > 0) {
				meleeCooldown--;
			}
			if (stompCooldown > 0) {
				stompCooldown--;
			}

			byte current = getAction();
			if (current != ACTION_IDLE) {
				actionTimer++;
				getNavigation().stop();
				if (target != null) {
					getLookControl().setLookAt(target, 30.0f, 30.0f);
				}
				if (current == ACTION_MELEE_SLAM) {
					if (actionTimer == MELEE_HIT_TICK && target != null) {
						performMeleeSlam(serverLevel, target);
					}
					if (actionTimer >= MELEE_TICKS) {
						setAction(ACTION_IDLE);
						actionTimer = 0;
						meleeCooldown = 28;
					}
				} else if (current == ACTION_SPORE_STOMP) {
					if (actionTimer == STOMP_HIT_TICK) {
						performSporeStomp(serverLevel);
					}
					if (actionTimer >= STOMP_TICKS) {
						setAction(ACTION_IDLE);
						actionTimer = 0;
						stompCooldown = 140 + random.nextInt(50);
						meleeCooldown = 20;
					}
				}
				return;
			}

			if (!isValidTarget(target)) {
				return;
			}

			getLookControl().setLookAt(target, 30.0f, 30.0f);
			double distSq = distanceToSqr(target);

			if (stompCooldown <= 0 && distSq <= 4.8 * 4.8 && onGround()) {
				setAction(ACTION_SPORE_STOMP);
				actionTimer = 0;
				serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9f, 0.65f);
				return;
			}

			if (meleeCooldown <= 0 && distSq <= 3.3 * 3.3) {
				setAction(ACTION_MELEE_SLAM);
				actionTimer = 0;
				return;
			}

			if (--repathTicks <= 0) {
				repathTicks = 12;
				getNavigation().moveTo(target, 1.05);
			}
		}
	}
}
