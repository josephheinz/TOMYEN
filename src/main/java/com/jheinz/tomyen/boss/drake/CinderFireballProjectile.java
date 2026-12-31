package com.jheinz.tomyen.boss.drake;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Blazing cinder fireball bolt fired in swept volleys during the {@link AncientCinderDrake}'s Cinder Breath Cone.
 * Strictly non-griefing: never places fire blocks or destroys terrain!
 */
public class CinderFireballProjectile extends ThrowableItemProjectile {
	private static final float DIRECT_DAMAGE = 9.0f;
	private static final float SPLASH_DAMAGE = 6.0f;
	private static final double SPLASH_RADIUS = 2.4;
	private static final int MAX_AGE_TICKS = 80;

	public CinderFireballProjectile(EntityType<? extends CinderFireballProjectile> type, Level level) {
		super(type, level);
	}

	public CinderFireballProjectile(Level level, LivingEntity shooter, Vec3 origin) {
		super(CinderDrakeBoss.CINDER_FIREBALL, shooter, level, new ItemStack(Items.FIRE_CHARGE));
		setPos(origin.x, origin.y, origin.z);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIRE_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		// Nearly straight blazing bolt with subtle arc
		return 0.008;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof AncientCinderDrake) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (!isRemoved()) {
				level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15, getZ(), 0.0, 0.01, 0.0);
				if (tickCount % 2 == 0) {
					level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15, getZ(), 0.0, 0.02, 0.0);
				}
			}
		} else if (tickCount > MAX_AGE_TICKS) {
			discard();
		}
	}

	@Override
	public void handleEntityEvent(@EntityEvent.Value byte id) {
		if (id == EntityEvent.DEATH) {
			for (int i = 0; i < 18; i++) {
				level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(),
						random.nextGaussian() * 0.16, 0.08 + random.nextFloat() * 0.14, random.nextGaussian() * 0.16);
			}
			for (int i = 0; i < 8; i++) {
				level().addParticle(ParticleTypes.LAVA, getX(), getY() + 0.2, getZ(),
						random.nextGaussian() * 0.12, 0.1 + random.nextFloat() * 0.1, random.nextGaussian() * 0.12);
			}
			level().addParticle(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 0.0, 0.0, 0.0);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity hit = result.getEntity();
		Entity owner = getOwner();
		DamageSource src = damageSources().thrown(this, owner);
		if (hit.hurtServer(level, src, DIRECT_DAMAGE)) {
			hit.igniteForSeconds(3);
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 at = result.getLocation();
		Entity owner = getOwner();
		Entity directHit = result instanceof EntityHitResult ehr ? ehr.getEntity() : null;
		DamageSource src = damageSources().thrown(this, owner);

		// Non-griefing fiery splash around impact
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(SPLASH_RADIUS),
				e -> e.isAlive() && e != owner && e != directHit && !(e instanceof AncientCinderDrake))) {
			double dist = Math.sqrt(victim.distanceToSqr(at));
			if (dist > SPLASH_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.4, 1.0 - dist / (SPLASH_RADIUS + 0.6));
			if (victim.hurtServer(level, src, SPLASH_DAMAGE * falloff)) {
				victim.igniteForSeconds(2);
			}
		}

		level.broadcastEntityEvent(this, EntityEvent.DEATH);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.1f,
				0.8f + random.nextFloat() * 0.25f);
		discard();
	}
}
