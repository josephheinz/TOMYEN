package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.jheinz.tomyen.client.equipment.InventoryAccessoryPanel;

/**
 * Shifts vanilla inventory status-effect cards right past TOMYEN's attached accessory wing
 * so potion/status icons never overlap the 4 accessory slots.
 */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryEquipmentMixin {
	@Shadow
	@Final
	private AbstractContainerScreen<?> screen;

	@ModifyConstant(method = {"canSeeEffects", "extractRenderState"}, constant = @Constant(intValue = 2, ordinal = 0))
	private int tomyen$shiftEffectsPastAccessoryPanel(int originalGap) {
		if (screen instanceof InventoryScreen) {
			return originalGap + InventoryAccessoryPanel.SURVIVAL_EFFECTS_SHIFT;
		}
		if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
			return originalGap + InventoryAccessoryPanel.CREATIVE_EFFECTS_SHIFT;
		}
		return originalGap;
	}
}
