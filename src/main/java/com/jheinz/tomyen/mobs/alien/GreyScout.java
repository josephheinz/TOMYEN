package com.jheinz.tomyen.mobs.alien;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.energy.EnergyBeam;
import com.jheinz.tomyen.energy.EnergyWeaponItem;
import com.jheinz.tomyen.energy.EnergyWeapons;

/**
 * Grey Scout (~32 HP, 0.6 x 2.25): tall, lanky retro-scifi Grey alien in a dark-violet and chrome scout suit,
 * wielding a glowing cyan-tipped Alien Stun Wand.
 *
 * <p>Blinks 5-9 blocks with violet portal particles and an ethereal chime to dodge incoming attacks or flank players,
 * then zaps them with {@link StunBoltProjectile} (or a close-range wand zap) inflicting Slowness II, Weakness, and
 * Mining Fatigue.
 */
public class GreyScout extends Monster {
	private static final int BLINK_MIN_DIST = 5;
	private static final int BLINK_MAX_DIST = 9;
	private static final int VIOLET_PARTICLE = 0xC45AFF;
	private static final float ZAP_DAMAGE = 4.5f;
	private static final float MELEE_ZAP_DAMAGE = 5.0f;
	private static final double ZAP_RANGE = 15.0;
	private static final double CROWD_RADIUS = 36.0;

	private static final EntityDataAccessor<Boolean> DATA_ZAPPING =
			SynchedEntityData.defineId(GreyScout.class, EntityDataSerializers.BOOLEAN);

	private int blinkCooldown = 40;
	private int zapCooldown = 25;
	private float zapRaise;
	private float zapRaiseO;

	public GreyScout(EntityType<? extends GreyScout> type, Level level) {
		super(type, level);
		xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 32.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 2.0)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	public static boolean checkGreyScoutSpawnRules(EntityType<GreyScout> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason == EntitySpawnReason.NATURAL) {
			if (!level.canSeeSky(pos) || random.nextInt(3) != 0) {
				return false;
			}
			AABB area = new AABB(pos).inflate(CROWD_RADIUS);
			if (!level.getEntitiesOfClass(GreyScout.class, area).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ZAPPING, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new ScoutBlinkAndZapGoal());
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public boolean isZapping() {
		return entityData.get(DATA_ZAPPING);
	}

	public float zapRaise(float partialTicks) {
		return Mth.lerp(partialTicks, zapRaiseO, zapRaise);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			zapRaiseO = zapRaise;
			zapRaise = Mth.approach(zapRaise, isZapping() ? 1.0f : 0.0f, 0.16f);
			// Ambient violet teleport sparkles near its feet/suit
			if (random.nextInt(6) == 0) {
				double px = getX() + (random.nextDouble() - 0.5) * 0.7;
				double py = getY() + 0.15 + random.nextDouble() * 0.65;
				double pz = getZ() + (random.nextDouble() - 0.5) * 0.7;
				level().addParticle(new DustParticleOptions(VIOLET_PARTICLE, 0.7f), px, py, pz, 0.0, 0.02, 0.0);
			}
			if (isZapping() && random.nextInt(2) == 0) {
				Vec3 forward = Vec3.directionFromRotation(0.0f, yBodyRot).scale(0.65);
				level().addParticle(ParticleTypes.ELECTRIC_SPARK,
						getX() + forward.x, getY() + 1.35, getZ() + forward.z, 0.0, 0.0, 0.0);
			}
			return;
		}
		if (blinkCooldown > 0) {
			blinkCooldown--;
		}
		if (zapCooldown > 0) {
			zapCooldown--;
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && isAlive() && blinkCooldown <= 15) {
			LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : getTarget();
			if (tryBlinkAround(level, attacker, true)) {
				blinkCooldown = 55 + random.nextInt(30);
			}
		}
		return hurt;
	}

	/**
	 * Blinks 5-9 blocks to a safe dry ground tile flanking or retreating from {@code target}.
	 */
	private boolean tryBlinkAround(ServerLevel level, LivingEntity target, boolean dodge) {
		Vec3 origin = position();
		for (int attempt = 0; attempt < 16; attempt++) {
			double angle;
			if (target != null) {
				Vec3 fromTarget = origin.subtract(target.position());
				double baseAngle = Math.atan2(fromTarget.z, fromTarget.x);
				// Dodge pushes further back/sideways; flank picks a ~70-130 degree side angle around target
				double offset = dodge
						? (random.nextDouble() - 0.5) * Math.PI * 1.1
						: (random.nextBoolean() ? 1.0 : -1.0) * (0.9 + random.nextDouble() * 0.9);
				angle = baseAngle + offset;
			} else {
				angle = random.nextDouble() * Mth.TWO_PI;
			}
			double dist = BLINK_MIN_DIST + random.nextDouble() * (BLINK_MAX_DIST - BLINK_MIN_DIST);
			double tx = origin.x + Math.cos(angle) * dist;
			double tz = origin.z + Math.sin(angle) * dist;
			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
			if (Math.abs(surfaceY - origin.y) > 5.0) {
				continue;
			}
			BlockPos destPos = BlockPos.containing(tx, surfaceY, tz);
			if (!level.getFluidState(destPos).isEmpty() || !level.getFluidState(destPos.below()).isEmpty()) {
				continue;
			}
			if (!level.getBlockState(destPos.below()).isSolidRender()) {
				continue;
			}
			if (!level.noCollision(this, getDimensions(getPose()).makeBoundingBox(tx, surfaceY, tz))) {
				continue;
			}

			// Departure burst
			emitBlinkEffects(level, origin.x, origin.y + 1.0, origin.z);
			teleportTo(tx, surfaceY, tz);
			getNavigation().stop();
			if (target != null) {
				getLookControl().setLookAt(target, 180.0f, 30.0f);
			}
			// Arrival burst
			emitBlinkEffects(level, tx, surfaceY + 1.0, tz);
			return true;
		}
		return false;
	}

	private void emitBlinkEffects(ServerLevel level, double x, double y, double z) {
		level.sendParticles(ParticleTypes.PORTAL, x, y, z, 24, 0.35, 0.85, 0.35, 0.2);
		level.sendParticles(new DustParticleOptions(VIOLET_PARTICLE, 1.1f), x, y, z, 16, 0.35, 0.75, 0.35, 0.04);
		level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.85f, 1.35f + random.nextFloat() * 0.2f);
		level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.9f, 1.45f);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Aliens.ALIEN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Aliens.ALIEN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Aliens.ALIEN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * 0.82f;
	}

	/**
	 * Skirmish AI: keeps medium range, flanks with short blinks, fires cyan {@link StunBoltProjectile}s,
	 * and delivers a close-range stun wand zap before blinking out if cornered.
	 */
	private class ScoutBlinkAndZapGoal extends Goal {
		private int aimTicks;
		private int strafeDir = 1;
		private int strafeSwapTicks;

		ScoutBlinkAndZapGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			aimTicks = 0;
			strafeDir = random.nextBoolean() ? 1 : -1;
			strafeSwapTicks = 30;
		}

		@Override
		public void stop() {
			entityData.set(DATA_ZAPPING, false);
			aimTicks = 0;
			getNavigation().stop();
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null || !(level() instanceof ServerLevel serverLevel)) {
				return;
			}
			getLookControl().setLookAt(target, 30.0f, 30.0f);
			double distSq = distanceToSqr(target);
			boolean sees = hasLineOfSight(target);

			if (--strafeSwapTicks <= 0) {
				strafeDir = -strafeDir;
				strafeSwapTicks = 25 + random.nextInt(30);
			}

			// Close-range zap + instant blink retreat if cornered
			if (distSq < 3.2 * 3.2 && sees) {
				if (zapCooldown <= 0) {
					Vec3 from = getEyePosition().add(0.0, -0.35, 0.0);
					Vec3 to = target.getEyePosition().add(0.0, -0.3, 0.0);
					target.hurtServer(serverLevel, EnergyWeaponItem.damage(serverLevel, EnergyWeapons.ALIEN_RAY, GreyScout.this), MELEE_ZAP_DAMAGE);
					StunBoltProjectile.applyStunEffects(target, GreyScout.this);
					EnergyBeam.send(serverLevel, GreyScout.this, from, to, StunBoltProjectile.CYAN_COLOR, 0.14f, 220);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 12, 0.25, 0.25, 0.25, 0.12);
					playSound(EnergyWeapons.RAY_ZAP, 1.0f, 1.6f);
					zapCooldown = 45;
				}
				if (blinkCooldown <= 0 && tryBlinkAround(serverLevel, target, true)) {
					blinkCooldown = 65 + random.nextInt(35);
				}
				entityData.set(DATA_ZAPPING, false);
				aimTicks = 0;
				return;
			}

			// Periodic flanking blink when engaging at mid/far range
			if (blinkCooldown <= 0 && distSq > 5.0 * 5.0 && distSq < 22.0 * 22.0 && random.nextInt(30) == 0) {
				if (tryBlinkAround(serverLevel, target, false)) {
					blinkCooldown = 80 + random.nextInt(45);
					aimTicks = 0;
				}
			}

			// Movement: close in if too far, strafe smoothly at preferred zap range (6-13 blocks)
			if (distSq > ZAP_RANGE * ZAP_RANGE || !sees) {
				if (getNavigation().isDone() || tickCount % 15 == 0) {
					getNavigation().moveTo(target, 1.1);
				}
				entityData.set(DATA_ZAPPING, false);
				aimTicks = 0;
				return;
			}

			if (distSq < 6.0 * 6.0) {
				getMoveControl().strafe(-0.6f, strafeDir * 0.45f);
			} else if (distSq > 12.0 * 12.0) {
				getNavigation().moveTo(target, 1.0);
			} else {
				getNavigation().stop();
				getMoveControl().strafe(0.0f, strafeDir * 0.55f);
			}

			// Windup & fire cyan StunBoltProjectile
			if (zapCooldown <= 0) {
				entityData.set(DATA_ZAPPING, true);
				if (++aimTicks >= 12) {
					Vec3 wandStart = getEyePosition().add(getLookAngle().scale(0.65)).add(0.0, -0.35, 0.0);
					Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
					Vec3 dir = targetCenter.subtract(wandStart);
					StunBoltProjectile bolt = new StunBoltProjectile(serverLevel, GreyScout.this, wandStart, ZAP_DAMAGE);
					bolt.shoot(dir.x, dir.y, dir.z, StunBoltProjectile.SPEED, 1.8f);
					serverLevel.addFreshEntity(bolt);
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, wandStart.x, wandStart.y, wandStart.z, 6, 0.12, 0.12, 0.12, 0.08);
					playSound(EnergyWeapons.RAY_ZAP, 1.0f, 1.55f + random.nextFloat() * 0.15f);
					zapCooldown = 48 + random.nextInt(28);
					aimTicks = 0;
					entityData.set(DATA_ZAPPING, false);
				}
			} else {
				entityData.set(DATA_ZAPPING, false);
			}
		}
	}
}
