package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.client.equipment.InventoryAccessoryPanel;
import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.equipment.TypedEquipmentSlot;

/**
 * Integrates TOMYEN's 4 accessory slots into Creative Mode's Survival Inventory tab:
 * repositions the 4 wrapped slots onto a matching vanilla-styled attached right side-panel,
 * draws the wing background &amp; active Armor Set Bonus indicator, and protects clicks inside the wing.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenEquipmentMixin
		extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
	@Shadow
	private boolean hasClickedOutside;

	@Shadow
	public abstract boolean isInventoryOpen();

	protected CreativeModeInventoryScreenEquipmentMixin(CreativeModeInventoryScreen.ItemPickerMenu menu,
			Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Inject(method = "selectTab", at = @At("TAIL"))
	private void tomyen$positionCreativeAccessorySlots(CreativeModeTab tab, CallbackInfo ci) {
		if (!isInventoryOpen()) {
			return;
		}
		for (int i = 0; i < EquipmentSlots.COUNT; i++) {
			int menuIndex = TypedEquipmentSlot.INVENTORY_MENU_START + i;
			if (menuIndex < menu.slots.size()) {
				Slot wrapped = menu.slots.get(menuIndex);
				SlotPositionAccessor pos = (SlotPositionAccessor) wrapped;
				pos.tomyen$setX(InventoryAccessoryPanel.CREATIVE_SLOT_X);
				pos.tomyen$setY(InventoryAccessoryPanel.CREATIVE_SLOT_Y + i * TypedEquipmentSlot.SLOT_STEP);
			}
		}
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void tomyen$drawCreativeAccessoryPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
			float partialTick, CallbackInfo ci) {
		if (isInventoryOpen()) {
			InventoryAccessoryPanel.drawCreativePanel(graphics, leftPos, topPos);
		}
	}

	@Inject(method = "hasClickedOutside", at = @At("RETURN"), cancellable = true)
	private void tomyen$allowClickingCreativeAccessoryPanel(double mouseX, double mouseY, int left, int top,
			CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()
				&& isInventoryOpen()
				&& InventoryAccessoryPanel.isInsideCreativePanel(mouseX, mouseY, left, top)) {
			hasClickedOutside = false;
			cir.setReturnValue(false);
		}
	}
}
