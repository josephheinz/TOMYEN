package com.jheinz.tomyen.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import com.jheinz.tomyen.GunAimState;
import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.ModNetworking;
import com.jheinz.tomyen.client.gunsmith.GunsmithClient;
import com.jheinz.tomyen.client.hogfire.HogfireClient;
import com.jheinz.tomyen.client.mech.MechClient;
import com.jheinz.tomyen.client.tank.TankClient;

/**
 * Rebindable FPS-style gun controls (category {@code TOMYEN: Weapons}):
 * <ul>
 *   <li><b>Shoot</b> ({@code key.tomyen.gun_shoot}): Left-Click by default.</li>
 *   <li><b>Aim / Scope</b> ({@code key.tomyen.gun_scope}): Right-Click by default.</li>
 *   <li><b>Reload</b> ({@code key.tomyen.gun_reload}): {@code R} by default (hold for single-round guns).</li>
 * </ul>
 */
public final class GunControls {
	private static final int LOAD_INTERVAL_TICKS = 5;

	public static KeyMapping SHOOT_KEY;
	public static KeyMapping SCOPE_KEY;
	public static KeyMapping RELOAD_KEY;
	public static KeyMapping BAYONET_KEY;

	private static boolean lastSentAiming;
	private static int reloadHoldCooldown;

	private GunControls() {
	}

	public static void register(KeyMapping.Category category) {
		SHOOT_KEY = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tomyen.gun_shoot", InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_LEFT, category));
		SCOPE_KEY = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tomyen.gun_scope", InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_RIGHT, category));
		RELOAD_KEY = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tomyen.gun_reload", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		BAYONET_KEY = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.tomyen.gun_bayonet", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));
	}

	/** True when the local player is actively holding a handheld gun (and not operating a Tank/Mech/Hogfire gun or in a screen). */
	public static boolean canControlGun(Minecraft client) {
		return client.player != null
				&& client.mouseHandler != null
				&& client.mouseHandler.isMouseGrabbed()
				&& client.player.getMainHandItem().getItem() instanceof GunItem
				&& TankClient.crewTank() == null
				&& MechClient.pilotedMech() == null
				&& !HogfireClient.gunner(client.player);
	}

	/** True when the local player is holding the Scope/ADS keybind while wielding a gun. */
	public static boolean isScoping() {
		Minecraft client = Minecraft.getInstance();
		return SCOPE_KEY != null && canControlGun(client) && SCOPE_KEY.isDown();
	}

	/** Called every client tick: syncs server-side aiming state and processes the Reload keybind (R). */
	public static void tick(Minecraft client) {
		boolean scoping = isScoping();
		GunAimState.setClientAiming(scoping);
		if (client.player == null || client.getConnection() == null) {
			lastSentAiming = false;
			reloadHoldCooldown = 0;
			return;
		}
		if (scoping != lastSentAiming) {
			lastSentAiming = scoping;
			ClientPlayNetworking.send(new ModNetworking.SetAiming(scoping));
		}

		if (!canControlGun(client)) {
			while (RELOAD_KEY.consumeClick()) {
			}
			while (BAYONET_KEY != null && BAYONET_KEY.consumeClick()) {
			}
			reloadHoldCooldown = 0;
			return;
		}

		// Bayonet melee thrust (V by default): triggers a vanilla attack when a bayoneted gun is pointed at a mob.
		while (BAYONET_KEY != null && BAYONET_KEY.consumeClick()) {
			if (GunsmithClient.bayonetStab(client.player)
					&& client.hitResult instanceof net.minecraft.world.phys.EntityHitResult ehr
					&& client.gameMode != null) {
				client.gameMode.attack(client.player, ehr.getEntity());
				client.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,
						client.player.getMainHandItem().getAttackAnimation(), false);
			}
		}

		GunItem gun = (GunItem) client.player.getMainHandItem().getItem();
		boolean pressed = false;
		while (RELOAD_KEY.consumeClick()) {
			pressed = true;
		}
		if (pressed) {
			ClientPlayNetworking.send(ModNetworking.Reload.INSTANCE);
			reloadHoldCooldown = LOAD_INTERVAL_TICKS;
		} else if (RELOAD_KEY.isDown() && gun.stats().singleRounds()) {
			if (--reloadHoldCooldown <= 0) {
				ClientPlayNetworking.send(ModNetworking.Reload.INSTANCE);
				reloadHoldCooldown = LOAD_INTERVAL_TICKS;
			}
		} else {
			reloadHoldCooldown = 0;
		}
	}
}
