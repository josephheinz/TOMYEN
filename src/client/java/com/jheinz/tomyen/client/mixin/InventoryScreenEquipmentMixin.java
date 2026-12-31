package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.client.equipment.InventoryAccessoryPanel;

/**
 * Renders the seamless vanilla-styled attached right side-panel for TOMYEN's 4 accessory slots
 * (plus the compact 4/4 active Armor Set Bonus indicator) on the Survival {@link InventoryScreen}.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenEquipmentMixin extends AbstractRecipeBookScreen<InventoryMenu> {
	protected InventoryScreenEquipmentMixin(InventoryMenu menu, RecipeBookComponent<?> recipeBookComponent,
			Inventory inventory, Component title) {
		super(menu, recipeBookComponent, inventory, title);
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void tomyen$drawAccessorySidePanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
			CallbackInfo ci) {
		InventoryAccessoryPanel.drawSurvivalPanel(graphics, leftPos, topPos);
	}
}
