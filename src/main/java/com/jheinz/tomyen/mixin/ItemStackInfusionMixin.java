package com.jheinz.tomyen.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.datacenter.RolledStats;
import com.jheinz.tomyen.starforge.Infusion;

/** An infused item's name takes its infusion's colour (and Mythic rolled gear glows gold), wherever it's shown. */
@Mixin(ItemStack.class)
public abstract class ItemStackInfusionMixin {
	@Inject(method = "getStyledHoverName", at = @At("RETURN"), cancellable = true)
	private void tomyen$infusionColour(CallbackInfoReturnable<Component> cir) {
		ItemStack self = (ItemStack) (Object) this;
		Infusion infusion = Infusion.of(self);
		if (infusion != null) {
			cir.setReturnValue(cir.getReturnValue().copy().withColor(infusion.color()));
			return;
		}
		RolledStats rolled = RolledStats.of(self);
		if (rolled != null && rolled.tier() == RolledStats.RarityTier.MYTHIC) {
			cir.setReturnValue(cir.getReturnValue().copy().withStyle(rolled.tier().color()));
		}
	}
}
