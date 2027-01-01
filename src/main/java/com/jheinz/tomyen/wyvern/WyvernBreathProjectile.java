package com.jheinz.tomyen.wyvern;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
 * Non-griefing elemental breath projectile fired by Fire Wyverns (molten ember bolts)
 * and Ice Wyverns (chilling frost shards). Never breaks blocks or places fire/ice!
 */
public class WyvernBreathProjectile extends ThrowableItemProjectile {
	private static final EntityDataAccessor<Boolean> DATA_IS_ICE = SynchedEntityData.defineId(
			WyvernBreathProjectile.class, EntityDataSerializers.BOOLEAN);

	private static final float FIRE_DIRECT_DAMAGE = 8.0f;
	private static final float FIRE_SPLASH_DAMAGE = 4.5f;
	private static final float ICE_DIRECT_DAMAGE = 7.5f;
	private static final float ICE_SPLASH_DAMAGE = 4.0f;
	private static final double SPLASH_RADIUS = 2.0;
	private static final int MAX_AGE_TICKS = 70;

	public WyvernBreathProjectile(EntityType<? extends WyvernBreathProjectile> type, Level level) {
		super(type, level);
	}

	public WyvernBreathProjectile(Level level, LivingEntity shooter, Vec3 origin, boolean ice) {
		super(Wyverns.WYVERN_BREATH, shooter, level, new ItemStack(ice ? Items.BLUE_ICE : Items.FIRE_CHARGE));
		setPos(origin.x, origin.y, origin.z);
		entityData.set(DATA_IS_ICE, ice);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_IS_ICE, false);
	}

	public boolean isIce() {
		return entityData != null && entityData.get(DATA_IS_ICE);
	}

	@Override
	protected Item getDefaultItem() {
		return isIce() ? Items.BLUE_ICE : Items.FIRE_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.012;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof ElementalWyvern) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (!isRemoved()) {
				if (isIce()) {
					level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.15, getZ(), 0.0, 0.01, 0.0);
					if (tickCount % 2 == 0) {
						level().addParticle(ParticleTypes.CLOUD, getX(), getY() + 0.15, getZ(), 0.0, 0.01, 0.0);
					}
				} else {
					level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15, getZ(), 0.0, 0.01, 0.0);
					if (tickCount % 2 == 0) {
						level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15, getZ(), 0.0, 0.02, 0.0);
					}
				}
			}
		} else if (tickCount > MAX_AGE_TICKS) {
			discard();
		}
	}

	@Override
	public void handleEntityEvent(@EntityEvent.Value byte id) {
		if (id == EntityEvent.DEATH) {
			boolean ice = isIce();
			for (int i = 0; i < 14; i++) {
				level().addParticle(ice ? ParticleTypes.SNOWFLAKE : ParticleTypes.FLAME,
						getX(), getY() + 0.2, getZ(),
						random.nextGaussian() * 0.14, 0.06 + random.nextFloat() * 0.12, random.nextGaussian() * 0.14);
			}
			for (int i = 0; i < 6; i++) {
				level().addParticle(ice ? ParticleTypes.CLOUD : ParticleTypes.LAVA,
						getX(), getY() + 0.2, getZ(),
						random.nextGaussian() * 0.10, 0.06 + random.nextFloat() * 0.08, random.nextGaussian() * 0.10);
			}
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
		boolean ice = isIce();
		DamageSource src = ice ? damageSources().freeze() : damageSources().thrown(this, owner);
		if (hit.hurtServer(level, src, ice ? ICE_DIRECT_DAMAGE : FIRE_DIRECT_DAMAGE)) {
			applyElementalDebuff(hit, owner, ice, true);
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
		boolean ice = isIce();
		DamageSource src = ice ? damageSources().freeze() : damageSources().thrown(this, owner);
		float splashBase = ice ? ICE_SPLASH_DAMAGE : FIRE_SPLASH_DAMAGE;

		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(SPLASH_RADIUS),
				e -> e.isAlive() && e != owner && e != directHit && !(e instanceof ElementalWyvern))) {
			double dist = Math.sqrt(victim.distanceToSqr(at));
			if (dist > SPLASH_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.4, 1.0 - dist / (SPLASH_RADIUS + 0.5));
			if (victim.hurtServer(level, src, splashBase * falloff)) {
				applyElementalDebuff(victim, owner, ice, false);
			}
		}

		level.broadcastEntityEvent(this, EntityEvent.DEATH);
		level.playSound(null, at.x, at.y, at.z,
				ice ? SoundEvents.GLASS_BREAK : SoundEvents.FIRECHARGE_USE,
				SoundSource.HOSTILE, 0.95f, 0.85f + random.nextFloat() * 0.25f);
		discard();
	}

	private static void applyElementalDebuff(Entity target, Entity owner, boolean ice, boolean direct) {
		if (ice) {
			if (target instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, direct ? 90 : 60, 1), owner);
				if (living.canFreeze()) {
					living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 80,
							living.getTicksFrozen() + (direct ? 120 : 70)));
				}
			}
		} else {
			target.igniteForSeconds(direct ? 3 : 2);
		}
	}
}
