package com.jheinz.tomyen.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import com.jheinz.tomyen.datacenter.TechTree;
import com.jheinz.tomyen.datacenter.TechTreeState;

/**
 * Enforces Computing Tech Tree research requirements on crafting tables and 2x2 inventory grids: beginner parts can be
 * crafted immediately, while advanced GPUs and AI machines require researching their Tech Tree node first.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuTechTreeMixin {
	@Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
	private static void tomyen$gateTechTreeCrafting(AbstractContainerMenu menu, ServerLevel level, Player player,
			CraftingContainer craftSlots, ResultContainer resultSlots,
			@Nullable RecipeHolder<CraftingRecipe> recipe, CallbackInfo ci) {
		if (player.isCreative()) {
			return;
		}
		ItemStack result = resultSlots.getItem(0);
		if (result.isEmpty()) {
			return;
		}
		TechTree.Node required = TechTree.requiredNode(result.getItem());
		if (required == null) {
			return;
		}
		TechTreeState state = TechTreeState.get(level);
		if (!state.isUnlocked(required.id())) {
			resultSlots.setItem(0, ItemStack.EMPTY);
			menu.setRemoteSlot(0, ItemStack.EMPTY);
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
						menu.containerId, menu.incrementStateId(), 0, ItemStack.EMPTY));
				serverPlayer.sendOverlayMessage(Component.literal(
						"Locked! Research '" + required.title() + "' in your Cluster Terminal first.")
						.withStyle(ChatFormatting.RED));
			}
		}
	}
}
