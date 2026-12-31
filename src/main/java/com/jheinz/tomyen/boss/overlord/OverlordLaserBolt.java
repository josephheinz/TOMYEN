package com.jheinz.tomyen.boss.overlord;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.skullcrane.Skullcrane;

/**
 * High-velocity crimson energy bolt fired in a 3-shot burst from the Skullcrane Overlord's cybernetic right optic eye.
 * Flies straight without gravity, leaves a searing crimson plasma trail, and never breaks blocks or starts fires.
 */
public class OverlordLaserBolt extends ThrowableProjectile {
	public static final float SPEED = 1.65f;
	private static final int LIFETIME = 45;
	private static final float BASE_DAMAGE = 9.0f;
	private static final DustParticleOptions TRAIL_CRIMSON = new DustParticleOptions(0xFF1A28, 1.15f);
	private static final DustParticleOptions TRAIL_CORE = new DustParticleOptions(0xFF9C96, 0.75f);

	private float damage = BASE_DAMAGE;

	public OverlordLaserBolt(EntityType<? extends OverlordLaserBolt> type, Level level) {
		super(type, level);
	}

	public OverlordLaserBolt(Level level, LivingEntity owner, Vec3 origin, float damage) {
		super(OverlordBoss.OVERLORD_LASER_BOLT, level);
		this.damage = damage;
		setOwner(owner);
		setPos(origin.x, origin.y, origin.z);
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
			Vec3 vel = getDeltaMovement();
			level().addParticle(TRAIL_CRIMSON, getX(), getY() + 0.15, getZ(), 0.0, 0.0, 0.0);
			level().addParticle(TRAIL_CORE, getX() - vel.x * 0.4, getY() + 0.15 - vel.y * 0.4, getZ() - vel.z * 0.4,
					0.0, 0.0, 0.0);
			if (random.nextInt(3) == 0) {
				level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.15, getZ(), 0.0, 0.0, 0.0);
			}
		} else if (tickCount > LIFETIME) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity target) {
		return super.canHitEntity(target)
				&& target != getOwner()
				&& !(target instanceof SkullcraneOverlord)
				&& !(target instanceof Skullcrane);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity target = result.getEntity();
		Entity owner = getOwner();
		DamageSource source = damageSources().thrown(this, owner);
		if (target.hurtServer(level, source, damage)) {
			Vec3 impulse = getDeltaMovement().horizontal().normalize().scale(0.35);
			target.push(impulse.x, 0.18, impulse.z);
			target.needsSync = true;
		}
		level.sendParticles(TRAIL_CRIMSON, getX(), getY() + 0.15, getZ(), 14, 0.2, 0.2, 0.2, 0.05);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.15, getZ(), 8, 0.18, 0.18, 0.18, 0.08);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 0.85f, 1.55f);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel level) {
			Vec3 at = result.getLocation();
			level.sendParticles(TRAIL_CRIMSON, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.04);
			level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 5, 0.1, 0.1, 0.1, 0.02);
			if (result.getType() == HitResult.Type.BLOCK) {
				level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.55f, 1.7f);
			}
			discard();
		}
	}
}
