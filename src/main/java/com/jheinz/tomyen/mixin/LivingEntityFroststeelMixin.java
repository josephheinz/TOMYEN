package com.jheinz.tomyen.mixin;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.wyvern.WyvernArmorEffects;

/**
 * Each piece of froststeel armor takes its share off freeze damage, before protection enchantments; the full set
 * (and Glacierscale armor) can't freeze at all, as if it were leather (so powder snow neither frosts it over nor hurts
 * it). Quakescale armor also halves fall damage here.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFroststeelMixin {
	@ModifyVariable(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), argsOnly = true)
	private float tomyen$froststeelFreezeResistance(float damage, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (source.is(DamageTypeTags.IS_FREEZING)) {
			if (WyvernArmorEffects.isFreezeImmune(self)) {
				return 0.0f;
			}
			return damage * Froststeel.freezeDamageScale(self);
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			return damage * WyvernArmorEffects.fallDamageScale(self);
		}
		return damage;
	}

	@Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
	private void tomyen$froststeelColdProof(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (Froststeel.coldProof(self) || WyvernArmorEffects.isFreezeImmune(self)) {
			cir.setReturnValue(false);
		}
	}
}
