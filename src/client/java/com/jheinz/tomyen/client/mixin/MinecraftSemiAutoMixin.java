package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jheinz.tomyen.FireMode;
import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MagazineContents;
import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.client.GunControls;

/**
 * Drives ALL gun firing from the rebindable {@link GunControls#SHOOT_KEY} (Left-Click by default) instead of
 * vanilla's Right-Click use key (which is now Scope/ADS by default):
 * <ul>
 *   <li>Blocks vanilla {@code startUseItem} on guns so Right-Click scopes cleanly without shooting or opening blocks.</li>
 *   <li>Supports semi-auto/burst fresh-click gating, exact full-auto RPM cadence, AND continuous hold-to-use guns
 *       (Minigun spin-up & Railgun charging) while allowing simultaneous Right-Click scoping!</li>
 * </ul>
 */
@Mixin(Minecraft.class)
public abstract class MinecraftSemiAutoMixin {
	@Shadow
	public LocalPlayer player;

	@Shadow
	public MultiPlayerGameMode gameMode;

	private boolean tomyen$shootHeldLastTick;
	private int tomyen$shootDelay;

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void tomyen$blockRightClickGunFire(CallbackInfo ci) {
		Minecraft mc = (Minecraft) (Object) this;
		if (GunControls.canControlGun(mc)) {
			// Right-click is Scope/ADS on guns — never fire or interact with blocks while holding a gun!
			ci.cancel();
		}
	}

	@Redirect(method = "handleKeybinds", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
	private void tomyen$keepContinuousGunFiringOnShootKey(MultiPlayerGameMode gm, Player p) {
		if (p != null && p.getUseItem().getItem() instanceof GunItem
				&& GunControls.SHOOT_KEY != null && GunControls.SHOOT_KEY.isDown()) {
			return;
		}
		gm.releaseUsingItem(p);
	}

	@Inject(method = "handleKeybinds", at = @At("TAIL"))
	private void tomyen$handleGunShootKey(CallbackInfo ci) {
		if (tomyen$shootDelay > 0) {
			tomyen$shootDelay--;
		}
		Minecraft mc = (Minecraft) (Object) this;
		if (GunControls.SHOOT_KEY == null || player == null || gameMode == null) {
			tomyen$shootHeldLastTick = false;
			return;
		}

		// Release continuous guns (Minigun / Railgun) as soon as the Shoot key is let go (even if Scope/Right-Click is still held!)
		if (player.isUsingItem() && player.getUseItem().getItem() instanceof GunItem && !GunControls.SHOOT_KEY.isDown()) {
			gameMode.releaseUsingItem(player);
		}

		if (!GunControls.canControlGun(mc)) {
			while (GunControls.SHOOT_KEY.consumeClick()) {
			}
			tomyen$shootHeldLastTick = false;
			return;
		}

		boolean clicked = false;
		while (GunControls.SHOOT_KEY.consumeClick()) {
			clicked = true;
		}
		boolean down = GunControls.SHOOT_KEY.isDown();

		ItemStack held = player.getMainHandItem();
		GunItem gun = (GunItem) held.getItem();
		if (!player.isUsingItem()) {
			boolean freshClick = clicked || (down && !tomyen$shootHeldLastTick);
			boolean wantsFire = gun.fireMode(held).needsFreshClick() ? freshClick : (freshClick || down);
			if (wantsFire && tomyen$shootDelay <= 0 && !player.getCooldowns().isOnCooldown(held)) {
				gameMode.useItem(player, InteractionHand.MAIN_HAND);
				if (gun.fireMode(held) == FireMode.AUTO) {
					MagazineContents loaded = held.get(ModComponents.LOADED_MAGAZINE);
					boolean hasAmmo = player.hasInfiniteMaterials() || (loaded != null && !loaded.isEmpty());
					tomyen$shootDelay = hasAmmo ? Math.max(1, gun.autoTicks(held, player)) : 4;
				} else {
					tomyen$shootDelay = 1;
				}
			}
		}

		tomyen$shootHeldLastTick = down;
	}
}
