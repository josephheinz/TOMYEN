package com.jheinz.tomyen.client.arsenal.trick;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import com.jheinz.tomyen.arsenal.trick.DualModeHookShooterItem;
import com.jheinz.tomyen.arsenal.trick.TrickWeapons;

/** Client-side registration for all 7 Trick &amp; Transforming Weapons (renderers, beams, and Hook Shooter LMB fire). */
public final class TrickWeaponsClient {
	private TrickWeaponsClient() {
	}

	public static void initialize() {
		// Entity renderers
		EntityRendererRegistry.register(TrickWeapons.TOSSED_COIN, TossedCoinRenderer::new);
		EntityRendererRegistry.register(TrickWeapons.HOOK_SHOT, HookShotRenderer::new);
		EntityRendererRegistry.register(TrickWeapons.GRAVITY_ORB, GravityOrbRenderer::new);
		EntityRendererRegistry.register(TrickWeapons.THERMAL_DISC, ThermalDiscRenderer::new);
		EntityRendererRegistry.register(TrickWeapons.SOUL_WISP, SoulWispRenderer::new);

		// World-space beams (golden Coin-Toss ricochets, hook pulls, void tethers)
		ClientPlayNetworking.registerGlobalReceiver(TrickWeapons.TrickBeamPayload.TYPE,
				(payload, context) -> TrickBeams.receive(payload));
		LevelRenderEvents.COLLECT_SUBMITS.register(TrickBeams::submit);

		// Dual-Mode Hook Shooter: Right-Click toggles Yank <-> Grapple, Left-Click cleanly fires the chain-hook
		// into air or at any target/block without breaking blocks or punching!
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.mouseHandler == null || !client.mouseHandler.isMouseGrabbed()) {
				return;
			}
			if (client.player.getMainHandItem().getItem() instanceof DualModeHookShooterItem) {
				boolean fired = false;
				while (client.options.keyAttack.consumeClick()) {
					if (!fired) {
						fired = true;
						ClientPlayNetworking.send(TrickWeapons.FireHookPayload.INSTANCE);
						client.player.swing(InteractionHand.MAIN_HAND, client.player.getMainHandItem().getAttackAnimation(), false);
					}
				}
			}
		});

		// Guard against block-mining or vanilla melee punching if Left-Click is held down while wielding the Hook Shooter
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (hand == InteractionHand.MAIN_HAND && player.getMainHandItem().getItem() instanceof DualModeHookShooterItem) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (hand == InteractionHand.MAIN_HAND && player.getMainHandItem().getItem() instanceof DualModeHookShooterItem) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}
}
