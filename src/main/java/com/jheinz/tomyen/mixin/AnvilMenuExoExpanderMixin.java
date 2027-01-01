package com.jheinz.tomyen.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.exoskeleton.ExoskeletonItem;

/**
 * Lets players install an Aux Socket Rail ({@link ModItems#EXO_SOCKET_EXPANDER}) onto an Exoskeleton Mk I or Mk II
 * in a vanilla Anvil (+1 bonus socket, up to +2 bonus sockets, preserving all sockets, enchants &amp; components).
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuExoExpanderMixin extends ItemCombinerMenu {
	@Shadow
	private int repairItemCountCost;
	@Shadow
	private @Nullable String itemName;
	@Shadow
	@Final
	private DataSlot cost;
	@Shadow
	private boolean onlyRenaming;

	protected AnvilMenuExoExpanderMixin(@Nullable MenuType<?> type, int containerId, Inventory inventory,
			ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slotDefinition) {
		super(type, containerId, inventory, access, slotDefinition);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void tomyen$applyAuxSocketRail(CallbackInfo ci) {
		ItemStack left = this.inputSlots.getItem(AnvilMenu.INPUT_SLOT);
		ItemStack right = this.inputSlots.getItem(AnvilMenu.ADDITIONAL_SLOT);
		if (!(left.getItem() instanceof ExoskeletonItem) || !right.is(ModItems.EXO_SOCKET_EXPANDER)) {
			return;
		}
		int bonus = ExoskeletonItem.bonusSockets(left);
		if (bonus >= ExoskeletonItem.MAX_BONUS_SOCKETS) {
			return;
		}
		ItemStack result = ExoskeletonItem.addBonusSocket(left.copy());
		int xpCost = 5;
		if (this.itemName != null && !StringUtil.isBlank(this.itemName)) {
			if (!this.itemName.equals(left.getHoverName().getString())) {
				result.set(DataComponents.CUSTOM_NAME, Component.literal(this.itemName));
				xpCost += 1;
			}
		} else if (left.has(DataComponents.CUSTOM_NAME)) {
			result.remove(DataComponents.CUSTOM_NAME);
			xpCost += 1;
		}
		this.repairItemCountCost = 1;
		this.onlyRenaming = false;
		this.cost.set(xpCost);
		this.resultSlots.setItem(0, result);
		this.broadcastChanges();
		ci.cancel();
	}
}
