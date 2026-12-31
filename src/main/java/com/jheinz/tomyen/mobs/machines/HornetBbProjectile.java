package com.jheinz.tomyen.mobs.machines;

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

/**
 * Rapid low-damage brass BB fired by {@link DroneHornet}'s underslung blaster.
 */
public class HornetBbProjectile extends ThrowableProjectile {
	private static final int LIFETIME = 60;
	private static final float DAMAGE = 2.5f;

	public HornetBbProjectile(EntityType<? extends HornetBbProjectile> type, Level level) {
		super(type, level);
	}

	public HornetBbProjectile(Level level, LivingEntity shooter) {
		super(RogueMachines.HORNET_BB, level);
		setOwner(shooter);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.008;
	}

	@Override
	protected float getAirDrag() {
		return 0.995f;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
			}
		} else if (tickCount > LIFETIME) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity target) {
		return target != getOwner() && !(target instanceof DroneHornet) && super.canHitEntity(target);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (level() instanceof ServerLevel level) {
			Entity target = result.getEntity();
			DamageSource source = damageSources().thrown(this, getOwner());
			target.hurtServer(level, source, DAMAGE);
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 4, 0.08, 0.08, 0.08, 0.06);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.COPPER_HIT, SoundSource.HOSTILE, 0.5f, 1.9f);
			discard();
		}
	}
}
