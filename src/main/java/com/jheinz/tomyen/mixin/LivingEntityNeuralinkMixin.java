package com.jheinz.tomyen.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.jheinz.tomyen.neuralink.CortexShield;
import com.jheinz.tomyen.neuralink.TargetMark;

/**
 * Combat damage hooks for Neuralink modules:
 * <ul>
 *   <li>{@link TargetMark}: +35% bonus damage on marked weakpoints (up to 4 hits, Hive Mind shareable).</li>
 *   <li>{@link CortexShield}: -60% frontal melee damage while channelling Hard-Light Aegis.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityNeuralinkMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float tomyen$neuralinkCombatDamage(float damage, ServerLevel level, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		float modified = TargetMark.applyBonusDamage(self, level, source, damage);
		return CortexShield.modifyIncomingDamage(self, level, source, modified);
	}
}
