package com.jheinz.tomyen.boss.slag;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.industry.Industry;

/**
 * Heavy burning crude-oil shale glob hurled by {@link SlagColossus}.
 *
 * <p>Strictly non-griefing (never breaks or places blocks). On impact it splashes Slowness II and brief burn
 * across a 3-block puddle of dark smoke and glowing molten ember particles that lingers for 3 seconds.
 */
public class SlagOilGlobProjectile extends ThrowableItemProjectile {
	private static final double PUDDLE_RADIUS = 3.0;
	private static final float IMPACT_DAMAGE = 7.0f;
	private static final int SLOW_DURATION = 80; // 4s Slowness II
	private static final int PUDDLE_LIFETIME = 60; // 3s lingering burning oil puddle

	private static final DustParticleOptions OIL_SMOKE_DUST = new DustParticleOptions(0x16141C, 2.0f);

	private static final EntityDataAccessor<Boolean> DATA_PUDDLE =
			SynchedEntityData.defineId(SlagOilGlobProjectile.class, EntityDataSerializers.BOOLEAN);

	private int puddleTicks;

	public SlagOilGlobProjectile(EntityType<? extends SlagOilGlobProjectile> type, Level level) {
		super(type, level);
	}

	public SlagOilGlobProjectile(Level level, LivingEntity thrower) {
		super(SlagColossusBoss.SLAG_OIL_GLOB, thrower, level, new ItemStack(Industry.TAR));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_PUDDLE, false);
	}

	@Override
	protected Item getDefaultItem() {
		return Industry.TAR;
	}

	public boolean isPuddle() {
		return entityData.get(DATA_PUDDLE);
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return !isPuddle() && entity != getOwner() && !(entity instanceof SlagColossus) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		if (isPuddle()) {
			tickPuddle();
			return;
		}
		super.tick();
		if (level().isClientSide() && !isRemoved()) {
			level().addParticle(OIL_SMOKE_DUST, getX(), getY() + 0.25, getZ(), 0.0, 0.02, 0.0);
			if (random.nextInt(2) == 0) {
				level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.25, getZ(), 0.0, 0.02, 0.0);
			}
		}
	}

	private void tickPuddle() {
		if (level().isClientSide()) {
			// 3-block puddle of dark oil smoke and glowing embers!
			for (int i = 0; i < 4; i++) {
				float angle = random.nextFloat() * Mth.TWO_PI;
				double r = Math.sqrt(random.nextDouble()) * PUDDLE_RADIUS;
				double px = getX() + Mth.cos(angle) * r;
				double pz = getZ() + Mth.sin(angle) * r;
				level().addParticle(OIL_SMOKE_DUST, px, getY() + 0.12, pz, 0.0, 0.03, 0.0);
				if (i == 0) {
					level().addParticle(ParticleTypes.FLAME, px, getY() + 0.15, pz, 0.0, 0.04, 0.0);
				} else if (i == 1 && random.nextInt(2) == 0) {
					level().addParticle(ParticleTypes.SMOKE, px, getY() + 0.18, pz, 0.0, 0.04, 0.0);
				}
			}
			return;
		}

		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		puddleTicks++;
		if (puddleTicks % 10 == 0) {
			Entity owner = getOwner();
			for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class,
					new AABB(getX() - PUDDLE_RADIUS, getY() - 0.8, getZ() - PUDDLE_RADIUS,
							getX() + PUDDLE_RADIUS, getY() + 1.5, getZ() + PUDDLE_RADIUS),
					e -> e.isAlive() && !(e instanceof SlagColossus)
							&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
				double flatSq = (victim.getX() - getX()) * (victim.getX() - getX())
						+ (victim.getZ() - getZ()) * (victim.getZ() - getZ());
				if (flatSq <= PUDDLE_RADIUS * PUDDLE_RADIUS) {
					victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), owner);
					if (!victim.fireImmune()) {
						victim.igniteForSeconds(2.0f);
					}
				}
			}
		}
		if (puddleTicks >= PUDDLE_LIFETIME) {
			discard();
		}
	}

	@Override
	protected void onHit(HitResult result) {
		if (isPuddle()) {
			return;
		}
		super.onHit(result);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}

		Vec3 at = result.getLocation();
		Entity owner = getOwner();
		DamageSource source = damageSources().thrown(this, owner);

		// Splash damage + Slowness II + brief burn in 3-block puddle radius (strictly non-griefing!)
		for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(PUDDLE_RADIUS, 2.0, PUDDLE_RADIUS),
				e -> e.isAlive() && !(e instanceof SlagColossus)
						&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double dist = Math.sqrt(victim.distanceToSqr(at.x, victim.getY(), at.z));
			if (dist > PUDDLE_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.45, 1.0 - dist / (PUDDLE_RADIUS + 1.0));
			victim.hurtServer(serverLevel, source, IMPACT_DAMAGE * falloff);
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_DURATION, 1), owner);
			if (!victim.fireImmune()) {
				victim.igniteForSeconds(3.0f);
			}
		}

		// Dramatic splash burst of dark crude-oil smoke + glowing molten embers
		int count = 24;
		for (int i = 0; i < count; i++) {
			float angle = i * Mth.TWO_PI / count;
			double r = 0.6 + random.nextDouble() * (PUDDLE_RADIUS - 0.6);
			double px = at.x + Mth.cos(angle) * r;
			double pz = at.z + Mth.sin(angle) * r;
			serverLevel.sendParticles(OIL_SMOKE_DUST, px, at.y + 0.2, pz, 2, 0.2, 0.15, 0.2, 0.02);
			serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, px, at.y + 0.25, pz, 1, 0.15, 0.15, 0.15, 0.03);
			if (i % 2 == 0) {
				serverLevel.sendParticles(ParticleTypes.FLAME, px, at.y + 0.2, pz, 2, 0.15, 0.15, 0.15, 0.06);
				serverLevel.sendParticles(ParticleTypes.LAVA, px, at.y + 0.2, pz, 1, 0.1, 0.1, 0.1, 0.04);
			}
		}

		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.MAGMA_CUBE_SQUISH, SoundSource.HOSTILE, 1.4f, 0.55f);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 0.9f, 0.7f);

		// Transition into non-griefing lingering oil puddle at impact location!
		setPos(at.x, at.y, at.z);
		setDeltaMovement(Vec3.ZERO);
		setNoGravity(true);
		setInvisible(true);
		entityData.set(DATA_PUDDLE, true);
		puddleTicks = 0;
	}
}
