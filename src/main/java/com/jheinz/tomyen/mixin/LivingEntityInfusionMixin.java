package com.jheinz.tomyen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.jheinz.tomyen.datacenter.ReforgeEffects;
import com.jheinz.tomyen.starforge.InfusionEffects;

/**
 * Star Forge infusions & Compute Reforge bonuses in the damage path: weapon/gun multipliers, Fabled/Shaded/Quantum
 * crit spikes, Ancient AI-Tier scaling, Voidtouched's armor-piercing share, and infused armor's resistances.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityInfusionMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float tomyen$infusedWeapon(float damage, ServerLevel level, DamageSource source) {
		LivingEntity victim = (LivingEntity) (Object) this;
		float afterInfusion = InfusionEffects.outgoing(victim, source, damage);
		return ReforgeEffects.outgoingDamage(victim, source, afterInfusion);
	}

	@WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
	private float tomyen$voidtouchedPierce(LivingEntity victim, float damage, DamageSource source, float armor, float toughness,
			Operation<Float> original) {
		return InfusionEffects.pierce(source, damage, original.call(victim, damage, source, armor, toughness));
	}

	@ModifyVariable(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), argsOnly = true)
	private float tomyen$infusedArmor(float damage, DamageSource source) {
		return InfusionEffects.incoming((LivingEntity) (Object) this, source, damage);
	}
}
