package com.jheinz.tomyen.boss.crimson;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import com.jheinz.tomyen.ModEffects;

/**
 * Glowing crimson rotating rune projectile fired in a 3-bolt fan by The Crimson Sovereign's
 * Blood Sigil Barrage. Deals magic damage plus brief Bleeding and Wither.
 */
public class BloodSigilProjectile extends ThrowableProjectile {
	private static final int LIFETIME_TICKS = 75;
	private static final float DEFAULT_DAMAGE = 8.5f;
	private static final DustParticleOptions CRIMSON_DUST = new DustParticleOptions(0xE82438, 1.0f);
	private static final DustParticleOptions DARK_DUST = new DustParticleOptions(0x6E0B1E, 0.85f);

	private float damage = DEFAULT_DAMAGE;

	public BloodSigilProjectile(EntityType<? extends BloodSigilProjectile> type, Level level) {
		super(type, level);
	}

	public BloodSigilProjectile(Level level, LivingEntity owner, float damage) {
		super(CrimsonBoss.BLOOD_SIGIL, level);
		this.damage = damage;
		setOwner(owner);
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
			if (!isRemoved()) {
				level().addParticle(CRIMSON_DUST, getX(), getY() + 0.25, getZ(), 0.0, 0.01, 0.0);
				if (tickCount % 2 == 0) {
					level().addParticle(ParticleTypes.CRIMSON_SPORE, getRandomX(0.4), getY() + 0.25, getRandomZ(0.4),
							0.0, 0.02, 0.0);
				}
			}
		} else if (tickCount > LIFETIME_TICKS) {
			burst((ServerLevel) level());
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		if (entity == getOwner() || entity instanceof CrimsonSovereign || entity instanceof CrimsonBat) {
			return false;
		}
		return super.canHitEntity(entity);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity hit = result.getEntity();
		Entity owner = getOwner();
		DamageSource source = damageSources().indirectMagic(this, owner);
		if (hit.hurtServer(level, source, damage) && hit instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100, 0), owner);
			living.addEffect(new MobEffectInstance(MobEffects.WITHER, 50, 0), owner);
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel level) {
			burst(level);
		}
	}

	private void burst(ServerLevel level) {
		for (int i = 0; i < 12; i++) {
			float angle = i * Mth.TWO_PI / 12.0f;
			double ox = Mth.cos(angle) * 0.35;
			double oz = Mth.sin(angle) * 0.35;
			level.sendParticles(i % 2 == 0 ? CRIMSON_DUST : DARK_DUST,
					getX() + ox, getY() + 0.25, getZ() + oz, 1, 0.04, 0.08, 0.04, 0.02);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.9f, 1.35f);
		discard();
	}
}
