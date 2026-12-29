package com.jheinz.tomyen.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.datacenter.DataCenterSystems;

/**
 * Hooks the AI Neuralink Combat Co-Pilot into combat:
 * <ul>
 *   <li>Tactical Weak-Point & Crit Prediction boosts outgoing damage from Co-Pilot players.</li>
 *   <li>Emergency Auto-Totem Shield intercepts lethal hits on Co-Pilot players before death.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityAiCopilotMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float tomyen$copilotOutgoingDamage(float damage, ServerLevel level, DamageSource source) {
		return DataCenterSystems.copilotOutgoingDamage((LivingEntity) (Object) this, source, damage);
	}

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void tomyen$copilotInterceptLethal(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer player) {
			if (DataCenterSystems.copilotTrySaveFromFatal(player, level, source, damage)) {
				cir.setReturnValue(false);
			}
		}
	}
}
