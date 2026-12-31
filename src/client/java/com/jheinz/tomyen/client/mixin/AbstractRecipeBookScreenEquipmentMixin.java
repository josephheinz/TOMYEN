package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.client.equipment.InventoryAccessoryPanel;

/**
 * Ensures clicking inside the Survival {@link InventoryScreen}'s attached accessory wing
 * never counts as clicking outside the container (preventing accidental item drops).
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class AbstractRecipeBookScreenEquipmentMixin {
	@Inject(method = "hasClickedOutside", at = @At("RETURN"), cancellable = true)
	private void tomyen$allowClickingAccessoryPanel(double mouseX, double mouseY, int left, int top,
			CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()
				&& (Object) this instanceof InventoryScreen
				&& InventoryAccessoryPanel.isInsideSurvivalPanel(mouseX, mouseY, left, top)) {
			cir.setReturnValue(false);
		}
	}
}
