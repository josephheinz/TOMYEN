package com.jheinz.tomyen.mobs.uranium;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import com.jheinz.tomyen.ModEffects;

/**
 * Radiation Shield (granted by drinking {@link AntiRadiationMilkItem}): confers full immunity to
 * {@link ModEffects#RADIATION_SICKNESS} and {@link MobEffects#POISON} while active.
 */
public class RadiationShieldEffect extends MobEffect {
	private static final int COLOR = 0x72F068;

	public RadiationShieldEffect() {
		super(MobEffectCategory.BENEFICIAL, COLOR);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
		return tickCount % 10 == 0;
	}

	@Override
	public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplification) {
		if (entity.hasEffect(ModEffects.RADIATION_SICKNESS)) {
			entity.removeEffect(ModEffects.RADIATION_SICKNESS);
		}
		if (entity.hasEffect(MobEffects.POISON)) {
			entity.removeEffect(MobEffects.POISON);
		}
		return true;
	}
}
