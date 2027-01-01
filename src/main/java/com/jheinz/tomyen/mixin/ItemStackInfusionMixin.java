package com.jheinz.tomyen.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.datacenter.GearReforge;
import com.jheinz.tomyen.datacenter.RolledStats;
import com.jheinz.tomyen.starforge.Infusion;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Applies Skyblock-style colored Reforge prefixes (coloring the entire item name cleanly, e.g.
 * "Tactical M249 SAW"), Skyblock rarity-matched names on active-ability items, Star Forge infusion
 * name colors, and Mythic rolled-gear gold names wherever an item's hover name is displayed.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackInfusionMixin {
	@Inject(method = "getStyledHoverName", at = @At("RETURN"), cancellable = true)
	private void tomyen$infusionColour(CallbackInfoReturnable<Component> cir) {
		ItemStack self = (ItemStack) (Object) this;
		GearReforge reforge = GearReforge.of(self);
		if (reforge != null) {
			Component base = cir.getReturnValue();
			MutableComponent prefixed = Component.literal(reforge.type().displayName() + " " + base.getString())
					.withStyle(reforge.rarity().color());
			if (base.getStyle().isItalic()) {
				prefixed = prefixed.withStyle(ChatFormatting.ITALIC);
			}
			cir.setReturnValue(prefixed);
			return;
		}
		Infusion infusion = Infusion.of(self);
		if (infusion != null) {
			cir.setReturnValue(cir.getReturnValue().copy().withColor(infusion.color()));
			return;
		}
		RolledStats rolled = RolledStats.of(self);
		if (rolled != null && rolled.tier() == RolledStats.RarityTier.MYTHIC) {
			cir.setReturnValue(cir.getReturnValue().copy().withStyle(rolled.tier().color()));
			return;
		}
		if (self.getItem() instanceof SkyblockTooltip.SkyblockItem) {
			Component base = cir.getReturnValue();
			GearReforge.ReforgeRarity rarity = GearReforge.ReforgeRarity.baseFor(self);
			MutableComponent styled = Component.literal(base.getString()).withStyle(rarity.color());
			if (base.getStyle().isItalic()) {
				styled = styled.withStyle(ChatFormatting.ITALIC);
			}
			cir.setReturnValue(styled);
		}
	}
}
