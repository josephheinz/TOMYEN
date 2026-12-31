package com.jheinz.tomyen.client.mixin;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MagazineItem;
import com.jheinz.tomyen.ModNetworking;
import com.jheinz.tomyen.client.GunControls;
import com.jheinz.tomyen.client.gunsmith.GunsmithClient;
import com.jheinz.tomyen.holy.CrucifixItem;

/**
 * Prevents vanilla punching/block-mining while holding a gun (since Left-Click is now Shoot by default, and
 * Reload lives on its own R keybind!). Still handles bayonet stabs when Shoot isn't bound to attack, sneaking
 * with a magazine to pack rounds, and crucifix light-orb punches.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftAttackMixin {
	private static final int PACK_INTERVAL_TICKS = 4;

	@Shadow
	public LocalPlayer player;

	private int tomyen$packCooldown;

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void tomyen$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (player == null) {
			return;
		}
		Item held = player.getMainHandItem().getItem();
		if (held instanceof GunItem) {
			// If the player rebound Shoot off Left-Click and has a bayonet on a mob, allow bayonet thrust.
			if (GunControls.SHOOT_KEY != null && !GunControls.SHOOT_KEY.same(((Minecraft) (Object) this).options.keyAttack)
					&& GunsmithClient.bayonetStab(player)) {
				return;
			}
			// Never punch or mine with a gun (Left-Click shoots via GunControls / MinecraftSemiAutoMixin).
			cir.setReturnValue(false);
		} else if (held instanceof MagazineItem && player.isShiftKeyDown()) {
			cir.setReturnValue(false);
		} else if (held instanceof CrucifixItem) {
			ItemStack stack = player.getMainHandItem();
			if (!player.getCooldowns().isOnCooldown(stack)) {
				ClientPlayNetworking.send(ModNetworking.CrucifixPunch.INSTANCE);
				player.swing(InteractionHand.MAIN_HAND, stack.getAttackAnimation(), false);
			}
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void tomyen$continueAttack(boolean attacking, CallbackInfo ci) {
		if (player == null) {
			return;
		}
		Item held = player.getMainHandItem().getItem();
		if (held instanceof MagazineItem && player.isShiftKeyDown()) {
			if (attacking && --tomyen$packCooldown <= 0) {
				ClientPlayNetworking.send(ModNetworking.PackMagazine.INSTANCE);
				tomyen$packCooldown = PACK_INTERVAL_TICKS;
			}
			ci.cancel();
		} else if (held instanceof CrucifixItem || held instanceof GunItem) {
			// Guns and crucifixes never mine blocks.
			ci.cancel();
		}
	}
}
