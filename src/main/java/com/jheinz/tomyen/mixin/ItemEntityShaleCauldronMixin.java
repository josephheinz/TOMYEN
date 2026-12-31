package com.jheinz.tomyen.mixin;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.industry.CrudeOilCauldronBlock;
import com.jheinz.tomyen.industry.Industry;

/** Allows Oil Shale Chunks tossed into a heated vanilla Cauldron (or partial Crude Oil Cauldron) to melt into Crude Oil. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityShaleCauldronMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void tomyen$meltShaleInHeatedCauldron(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!self.level().isClientSide() && self.tickCount % 5 == 0 && self.getItem().is(Industry.SHALE_CHUNK)) {
			CrudeOilCauldronBlock.tryMeltDroppedShale(self);
		}
	}
}
