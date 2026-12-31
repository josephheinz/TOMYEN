package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.client.equipment.InventoryAccessoryPanel;

/**
 * Shows empty accessory slot tooltips (Necklace, Ring 1, Ring 2, Belt / Cloak) and active 4/4
 * Armor Set Bonus hover tooltips on both Survival {@link InventoryScreen} and Creative's
 * Survival Inventory tab.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenEquipmentMixin<T extends AbstractContainerMenu> extends Screen {
	@Shadow
	@Final
	protected T menu;

	@Shadow
	protected Slot hoveredSlot;

	@Shadow
	protected int leftPos;

	@Shadow
	protected int topPos;

	protected AbstractContainerScreenEquipmentMixin(Component title) {
		super(title);
	}

	@Inject(method = "extractTooltip", at = @At("HEAD"))
	private void tomyen$extractAccessoryTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		if (!menu.getCarried().isEmpty()) {
			return;
		}
		if ((Object) this instanceof InventoryScreen) {
			InventoryAccessoryPanel.renderTooltips(graphics, font, hoveredSlot, leftPos, topPos, mouseX, mouseY, false);
		} else if ((Object) this instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
			InventoryAccessoryPanel.renderTooltips(graphics, font, hoveredSlot, leftPos, topPos, mouseX, mouseY, true);
		}
	}
}
