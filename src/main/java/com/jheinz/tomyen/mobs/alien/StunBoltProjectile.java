package com.jheinz.tomyen.mobs.alien;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.alien.Alien;
import com.jheinz.tomyen.alien.Ufo;
import com.jheinz.tomyen.energy.EnergyWeaponItem;
import com.jheinz.tomyen.energy.EnergyWeapons;

/**
 * Glowing cyan stun-energy bolt fired by a {@link GreyScout} or a player's {@link AlienStunWandItem}.
 * Flies straight without gravity and inflicts Slowness II, brief Weakness, and brief Mining Fatigue on impact.
 */
public class StunBoltProjectile extends ThrowableProjectile {
	public static final float SPEED = 1.25f;
	private static final int LIFETIME = 45;
	private static final int SLOWNESS_TICKS = 80;
	private static final int WEAKNESS_TICKS = 60;
	private static final int FATIGUE_TICKS = 60;
	public static final int CYAN_COLOR = 0x46F4FF;

	private float damage = 4.0f;

	public StunBoltProjectile(EntityType<? extends StunBoltProjectile> type, Level level) {
		super(type, level);
	}

	public StunBoltProjectile(Level level, LivingEntity owner, Vec3 start, float damage) {
		super(AlienMobs.STUN_BOLT, level);
		this.damage = damage;
		setOwner(owner);
		setPos(start.x, start.y, start.z);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected float getAirDrag() {
		return 1.0f;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			level().addParticle(new DustParticleOptions(CYAN_COLOR, 0.85f), getX(), getY() + 0.15, getZ(), 0.0, 0.0, 0.0);
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.15, getZ(), 0.0, 0.0, 0.0);
			}
		} else if (tickCount > LIFETIME) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity target) {
		if (!super.canHitEntity(target)) {
			return false;
		}
		Entity owner = getOwner();
		if (owner instanceof GreyScout && (target instanceof GreyScout || target instanceof Alien || target instanceof ProbeDrone || target instanceof Ufo)) {
			return false;
		}
		return target != owner;
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity hit = result.getEntity();
		Entity owner = getOwner();
		if (hit instanceof LivingEntity living) {
			var source = owner instanceof LivingEntity livingOwner
					? EnergyWeaponItem.damage(level, EnergyWeapons.ALIEN_RAY, livingOwner)
					: damageSources().magic();
			living.hurtServer(level, source, damage);
			applyStunEffects(living, owner);
		}
	}

	public static void applyStunEffects(LivingEntity victim, Entity source) {
		victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, 1), source);
		victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS, 0), source);
		victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, FATIGUE_TICKS, 0), source);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel level) {
			Vec3 at = result.getLocation();
			level.sendParticles(new DustParticleOptions(CYAN_COLOR, 1.1f), at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.05);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.12);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.8f, 1.75f);
			discard();
		}
	}
}
