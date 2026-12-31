package com.jheinz.tomyen.boss.scrap;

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
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An arcing fiery scrap-slag bolt spat from The Scrap King's chest furnace. Deals early-game fire &amp; impact damage
 * with a small ember splash and brief ignite, and is strictly non-griefing (never breaks blocks or places fire).
 */
public class ScrapCinderProjectile extends ThrowableItemProjectile {
	private static final float DIRECT_DAMAGE = 6.0f;
	private static final float SPLASH_DAMAGE = 4.0f;
	private static final double SPLASH_RADIUS = 1.4;
	private static final float BURN_SECONDS = 3.0f;

	public ScrapCinderProjectile(EntityType<? extends ScrapCinderProjectile> type, Level level) {
		super(type, level);
	}

	public ScrapCinderProjectile(Level level, LivingEntity thrower) {
		super(ScrapKingBoss.SCRAP_CINDER, thrower, level, new ItemStack(Items.FIRE_CHARGE));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIRE_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.04;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof ScrapKing) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && !isRemoved()) {
			level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15, getZ(), 0.0, 0.01, 0.0);
			if (random.nextInt(2) == 0) {
				level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15, getZ(), 0.0, 0.02, 0.0);
			}
		} else if (!level().isClientSide() && tickCount > 120) {
			discard();
		}
	}

	@Override
	public void handleEntityEvent(@EntityEvent.Value byte id) {
		if (id == EntityEvent.DEATH) {
			for (int i = 0; i < 14; i++) {
				level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15, getZ(),
						random.nextGaussian() * 0.14, 0.06 + random.nextFloat() * 0.12, random.nextGaussian() * 0.14);
			}
			for (int i = 0; i < 6; i++) {
				level().addParticle(ParticleTypes.LAVA, getX(), getY() + 0.15, getZ(),
						random.nextGaussian() * 0.1, 0.1, random.nextGaussian() * 0.1);
			}
			level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 0.0, 0.04, 0.0);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (level() instanceof ServerLevel serverLevel && result.getEntity() instanceof LivingEntity victim
				&& !(victim instanceof ScrapKing)) {
			DamageSource source = damageSources().thrown(this, getOwner());
			if (victim.hurtServer(serverLevel, source, DIRECT_DAMAGE)) {
				victim.igniteForSeconds(BURN_SECONDS);
			}
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Vec3 at = result.getLocation();
		Entity directVictim = result instanceof EntityHitResult ehr ? ehr.getEntity() : null;
		DamageSource source = damageSources().thrown(this, getOwner());
		for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SPLASH_RADIUS),
				e -> e.isAlive() && e != directVictim && !(e instanceof ScrapKing)
						&& e.distanceToSqr(at) <= SPLASH_RADIUS * SPLASH_RADIUS)) {
			if (victim.hurtServer(serverLevel, source, SPLASH_DAMAGE)) {
				victim.igniteForSeconds(BURN_SECONDS * 0.65f);
			}
		}
		serverLevel.broadcastEntityEvent(this, EntityEvent.DEATH);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.7f,
				0.9f + random.nextFloat() * 0.3f);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.COPPER_HIT, SoundSource.HOSTILE, 0.8f,
				0.7f + random.nextFloat() * 0.2f);
		discard();
	}
}
