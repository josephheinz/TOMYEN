package com.jheinz.tomyen.arsenal.techa;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Encases the target in brittle pressurized cryo-foam ice. Strongly slows movement, holds vanilla freeze visual ticks
 * maxed, and primes the target for a 2.5× shatter burst + ice-shard AoE when struck by any follow-up attack.
 */
public class CryoFrozenEffect extends MobEffect {
	public static final int COLOR = 0x6EEBFF;
	private static final DustParticleOptions ICE_DUST = new DustParticleOptions(0x8EF2FF, 1.05f);

	public CryoFrozenEffect() {
		super(MobEffectCategory.HARMFUL, COLOR, ParticleTypes.SNOWFLAKE);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
		return true;
	}

	@Override
	public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
		if (mob.isOnFire()) {
			mob.extinguishFire();
		}
		if (mob.canFreeze()) {
			int targetFreeze = mob.getTicksRequiredToFreeze() + 40;
			if (mob.getTicksFrozen() < targetFreeze) {
				mob.setTicksFrozen(targetFreeze);
			}
		}
		// Keep target heavily slowed and dampen horizontal drift so it feels frozen solid.
		if (mob.tickCount % 10 == 0) {
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 4, true, false, false));
		}
		Vec3 vel = mob.getDeltaMovement();
		if (vel.horizontalDistanceSqr() > 0.002) {
			mob.setDeltaMovement(vel.x * 0.25, vel.y, vel.z * 0.25);
			mob.needsSync = true;
		}
		if (mob.tickCount % 4 == 0) {
			double w = Math.max(0.3, mob.getBbWidth() * 0.45);
			double h = Math.max(0.4, mob.getBbHeight() * 0.45);
			level.sendParticles(ICE_DUST, mob.getX(), mob.getY(0.5), mob.getZ(), 3, w, h, w, 0.01);
			level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY(0.55), mob.getZ(), 2, w, h, w, 0.02);
		}
		return true;
	}
}
