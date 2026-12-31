package com.jheinz.tomyen.arsenal.techa;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Heavy ship-anchor ground pin: roots the target horizontally and drags airborne mobs & bosses firmly downward to the
 * ground every tick for 4 seconds.
 */
public class AnchoredEffect extends MobEffect {
	public static final int COLOR = 0x525E6E;
	private static final DustParticleOptions CHAIN_DUST = new DustParticleOptions(0x474F5C, 1.1f);

	public AnchoredEffect() {
		super(MobEffectCategory.HARMFUL, COLOR, ParticleTypes.CRIT);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
		return true;
	}

	@Override
	public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
		if (mob.tickCount % 10 == 0) {
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 4, true, false, false));
		}

		Vec3 vel = mob.getDeltaMovement();
		double nx = vel.x * 0.12;
		double nz = vel.z * 0.12;
		// Strongly drag fliers, jumpers, and hovering bosses downward toward the ground!
		double ny = mob.onGround() ? Math.min(vel.y, 0.0) : Math.min(vel.y - 0.18, -0.42);
		mob.setDeltaMovement(nx, ny, nz);
		mob.needsSync = true;
		mob.resetFallDistance();

		if (mob.tickCount % 4 == 0) {
			double w = Math.max(0.35, mob.getBbWidth() * 0.45);
			level.sendParticles(CHAIN_DUST, mob.getX(), mob.getY(0.25), mob.getZ(), 4, w, 0.25, w, 0.02);
		}
		if (mob.tickCount % 20 == 0) {
			level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.55f, 0.7f);
		}
		return true;
	}
}
