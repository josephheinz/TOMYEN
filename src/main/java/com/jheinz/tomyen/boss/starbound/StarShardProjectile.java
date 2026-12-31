package com.jheinz.tomyen.boss.starbound;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * High-speed violet meteorite crystal shard fired in staggered 4-shot volleys from the Starbound Core's
 * orbiting asteroid ring. Flies straight with no gravity, leaves bright purple starlight trails, and shatters
 * harmlessly on blocks (never griefs terrain).
 */
public class StarShardProjectile extends ThrowableProjectile {
	private static final int MAX_LIFETIME = 100;
	private static final DustParticleOptions TRAIL_DUST = new DustParticleOptions(0xB86BFF, 1.15f);
	private static final DustParticleOptions IMPACT_DUST = new DustParticleOptions(0xE2A8FF, 1.4f);
	private static final PowerParticleOption DRAGON_BREATH = PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 0.8f);

	private float damage = 9.0f;

	public StarShardProjectile(EntityType<? extends StarShardProjectile> type, Level level) {
		super(type, level);
	}

	public StarShardProjectile(Level level, LivingEntity owner, Vec3 origin, Vec3 direction, float speed, float damage) {
		super(StarboundBoss.STAR_SHARD, level);
		setOwner(owner);
		setPos(origin);
		setDeltaMovement(direction.normalize().scale(speed));
		this.damage = damage;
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
	public boolean isOnFire() {
		return false;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof StarboundCore) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			Vec3 motion = getDeltaMovement();
			level().addParticle(TRAIL_DUST, getX(), getY() + 0.25, getZ(), 0.0, 0.0, 0.0);
			level().addParticle(ParticleTypes.END_ROD,
					getX() - motion.x * 0.35, getY() + 0.25 - motion.y * 0.35, getZ() - motion.z * 0.35,
					(random.nextDouble() - 0.5) * 0.03, (random.nextDouble() - 0.5) * 0.03, (random.nextDouble() - 0.5) * 0.03);
			if (tickCount % 2 == 0) {
				level().addParticle(DRAGON_BREATH, getX(), getY() + 0.25, getZ(), 0.0, 0.01, 0.0);
			}
		} else if (tickCount > MAX_LIFETIME) {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Entity hit = result.getEntity();
		Entity owner = getOwner();
		DamageSource source = owner instanceof LivingEntity living
				? damageSources().indirectMagic(this, living)
				: damageSources().magic();
		if (hit.hurtServer(serverLevel, source, damage)) {
			if (hit instanceof LivingEntity livingHit) {
				livingHit.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0), owner);
			}
		}
		shatter(serverLevel, result.getLocation());
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (level() instanceof ServerLevel serverLevel) {
			shatter(serverLevel, result.getLocation());
		}
	}

	private void shatter(ServerLevel level, Vec3 at) {
		level.sendParticles(IMPACT_DUST, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.04);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.08);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 0.9f,
				1.3f + random.nextFloat() * 0.25f);
		discard();
	}
}
