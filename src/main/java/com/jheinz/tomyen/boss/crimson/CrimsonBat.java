package com.jheinz.tomyen.boss.crimson;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModEffects;

/**
 * Glowing crimson-eyed vampire bat minion summoned by The Crimson Sovereign's Sanguine Nova.
 * Swoops aggressively at players, inflicts brief Bleeding, and dissolves into crimson smoke
 * after 30 seconds or when its Sovereign falls.
 */
public class CrimsonBat extends Monster {
	private static final int MAX_LIFETIME_TICKS = 600;
	private static final DustParticleOptions CRIMSON_TRAIL = new DustParticleOptions(0xC81A30, 0.7f);

	private @Nullable UUID ownerUuid;
	private int attackCooldown;
	private int strafeDir = 1;

	public CrimsonBat(EntityType<? extends CrimsonBat> type, Level level) {
		super(type, level);
		xpReward = 2;
		setNoGravity(true);
		strafeDir = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 3.5)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	public void setOwner(CrimsonSovereign owner) {
		this.ownerUuid = owner.getUUID();
	}

	@Override
	protected void registerGoals() {
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		if (source.getEntity() instanceof CrimsonSovereign) {
			return false;
		}
		if (CrimsonSovereign.isSilverSource(source, false) || CrimsonSovereign.isHerbalSource(source)) {
			damage *= 1.35f;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void tick() {
		super.tick();
		resetFallDistance();
		if (level().isClientSide()) {
			if (tickCount % 3 == 0 && isAlive()) {
				level().addParticle(CRIMSON_TRAIL, getX(), getY() + 0.25, getZ(), 0.0, 0.01, 0.0);
			}
			return;
		}
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		if (tickCount > MAX_LIFETIME_TICKS) {
			vanish(serverLevel);
			return;
		}
		if (ownerUuid != null && tickCount % 20 == 0) {
			Entity owner = serverLevel.getEntity(ownerUuid);
			if (owner != null && !owner.isAlive()) {
				vanish(serverLevel);
				return;
			}
		}

		if (attackCooldown > 0) {
			attackCooldown--;
		}

		LivingEntity target = getTarget();
		if (target != null && target.isAlive() && !(target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
			Vec3 aim = target.getEyePosition().add(0.0, attackCooldown > 0 ? 1.4 : -0.15, 0.0);
			Vec3 toTarget = aim.subtract(position());
			double dist = toTarget.length();
			Vec3 dir = dist > 1.0E-4 ? toTarget.scale(1.0 / dist) : Vec3.ZERO;

			// Slight agile weaving while swooping
			Vec3 side = new Vec3(-dir.z * strafeDir, 0.0, dir.x * strafeDir);
			float bob = Mth.sin(tickCount * 0.28f) * 0.06f;
			double speed = attackCooldown > 0 ? 0.26 : 0.34;
			Vec3 desired = dir.scale(speed).add(side.scale(0.10)).add(0.0, bob, 0.0);
			setDeltaMovement(getDeltaMovement().scale(0.65).add(desired.scale(0.35)));

			float yaw = (float) (Mth.atan2(desired.z, desired.x) * Mth.RAD_TO_DEG) - 90.0f;
			setYRot(yaw);
			yBodyRot = yaw;
			yHeadRot = yaw;

			if (attackCooldown == 0 && dist < 1.35) {
				if (doHurtTarget(serverLevel, target)) {
					target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 40, 0), this);
					playSound(SoundEvents.BAT_HURT, 0.9f, 0.65f + random.nextFloat() * 0.2f);
					attackCooldown = 26;
					strafeDir = -strafeDir;
					// Bounce upward slightly after bite
					setDeltaMovement(getDeltaMovement().add(-dir.x * 0.25, 0.28, -dir.z * 0.25));
				}
			}
		} else {
			// Gentle idle flutter
			float a = tickCount * 0.12f;
			setDeltaMovement(Mth.cos(a) * 0.08, Mth.sin(tickCount * 0.2f) * 0.04, Mth.sin(a) * 0.08);
		}
	}

	private void vanish(ServerLevel level) {
		level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.25, getZ(), 8, 0.2, 0.2, 0.2, 0.02);
		level.sendParticles(CRIMSON_TRAIL, getX(), getY() + 0.25, getZ(), 6, 0.25, 0.25, 0.25, 0.02);
		discard();
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BAT_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.BAT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BAT_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5f;
	}

	@Override
	public float getVoicePitch() {
		return 0.65f + random.nextFloat() * 0.2f;
	}
}
