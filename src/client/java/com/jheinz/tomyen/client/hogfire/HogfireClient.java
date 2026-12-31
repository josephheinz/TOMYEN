package com.jheinz.tomyen.client.hogfire;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.hogfire.AirForceCraft;
import com.jheinz.tomyen.hogfire.Hogfire;
import com.jheinz.tomyen.hogfire.Hogfires;
import com.jheinz.tomyen.minigun.MinigunState;
import com.jheinz.tomyen.minigun.Miniguns;

/**
 * Client side for both Hogfire pigs and the Hogfire Air Force fleet (Cow Carpet Bombers, Chicken Interceptors,
 * Horse Minigun Gunships, and Wool Fighters): entity &amp; projectile renderers, pilot controls, rocket engine audio,
 * rotary minigun audio for gunships, and the shared flight HUD.
 */
public final class HogfireClient {
	private static final double HEARING = 64.0;
	private static final Map<Integer, HogfireEngineSound> ENGINES = new HashMap<>();
	private static final Map<Integer, TrackedMinigun> AIRFORCE_MINIGUNS = new HashMap<>();

	private static final class TrackedMinigun {
		AirForceMinigunSound spin;
		AirForceMinigunSound fire;
		float lastSpin;
		boolean windingDown;
	}

	private HogfireClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(Hogfires.HOGFIRE, HogfireRenderer::new);
		EntityRendererRegistry.register(Hogfires.AIR_FORCE_CRAFT, AirForceRenderer::new);
		EntityRendererRegistry.register(Hogfires.AIR_FORCE_BOMB, AirForceBombRenderer::new);
		EntityRendererRegistry.register(Hogfires.INTERCEPTOR_BOLT, InterceptorBoltRenderer::new);

		ModelLayerRegistry.registerModelLayer(HogfireGearLayer.LAYER, HogfireGearLayer::createLayer);
		ModelLayerRegistry.registerModelLayer(AirForceModel.COW_LAYER, AirForceModel::createCowBomberLayer);
		ModelLayerRegistry.registerModelLayer(AirForceModel.CHICKEN_LAYER, AirForceModel::createChickenInterceptorLayer);
		ModelLayerRegistry.registerModelLayer(AirForceModel.HORSE_LAYER, AirForceModel::createHorseGunshipLayer);
		ModelLayerRegistry.registerModelLayer(AirForceModel.WOOL_LAYER, AirForceModel::createWoolFighterLayer);
		ModelLayerRegistry.registerModelLayer(AirForceBombRenderer.LAYER, AirForceBombRenderer::createLayer);
		ModelLayerRegistry.registerModelLayer(InterceptorBoltRenderer.LAYER, InterceptorBoltRenderer::createLayer);

		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MyMod.id("hogfire"), HogfireHud::extract);
		ClientTickEvents.END_CLIENT_TICK.register(HogfireClient::tick);
	}

	/** Whether this player is piloting an armed Hogfire or Hogfire Air Force aircraft, so Attack fires its weapon. */
	public static boolean gunner(LocalPlayer player) {
		if (player == null) {
			return false;
		}
		if (player.getVehicle() instanceof Hogfire hogfire && hogfire.pilot() == player && hogfire.hasGunMount()) {
			return true;
		}
		return player.getVehicle() instanceof AirForceCraft craft && craft.pilot() == player && craft.canFireWeapon();
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null) {
			ENGINES.clear();
			AIRFORCE_MINIGUNS.clear();
			return;
		}
		boolean pilotingHogfire = client.player.getVehicle() instanceof Hogfire hogfire && hogfire.pilot() == client.player;
		boolean pilotingAirForce = client.player.getVehicle() instanceof AirForceCraft craft && craft.pilot() == client.player;
		if (pilotingHogfire || pilotingAirForce) {
			ClientPlayNetworking.send(new Hogfires.Controls(client.player.getYRot(), client.player.getXRot(),
					client.options.keyUp.isDown(), client.options.keyDown.isDown(), client.options.keyJump.isDown(),
					gunner(client.player) && client.options.keyAttack.isDown()));
		}

		ENGINES.values().removeIf(HogfireEngineSound::isStopped);
		AABB hearing = client.player.getBoundingBox().inflate(HEARING);
		for (Hogfire hogfire : client.level.getEntitiesOfClass(Hogfire.class, hearing, Hogfire::hasEngine)) {
			ENGINES.computeIfAbsent(hogfire.getId(), id -> {
				HogfireEngineSound sound = new HogfireEngineSound(hogfire);
				client.getSoundManager().play(sound);
				return sound;
			});
		}

		Set<Integer> heardGuns = new HashSet<>();
		for (AirForceCraft craft : client.level.getEntitiesOfClass(AirForceCraft.class, hearing, AirForceCraft::hasEngine)) {
			ENGINES.computeIfAbsent(craft.getId(), id -> {
				HogfireEngineSound sound = new HogfireEngineSound(craft);
				client.getSoundManager().play(sound);
				return sound;
			});
			if (craft.usesRotaryMinigun()) {
				tickAirForceMinigunAudio(client, craft, heardGuns);
			}
		}
		AIRFORCE_MINIGUNS.keySet().retainAll(heardGuns);
	}

	private static void tickAirForceMinigunAudio(Minecraft client, AirForceCraft craft, Set<Integer> heard) {
		heard.add(craft.getId());
		MinigunState state = craft.gunState();
		TrackedMinigun tracked = AIRFORCE_MINIGUNS.computeIfAbsent(craft.getId(), id -> new TrackedMinigun());
		if (state.spin() > 0.0f && (tracked.spin == null || tracked.spin.isStopped())) {
			tracked.spin = new AirForceMinigunSound(craft, false);
			client.getSoundManager().play(tracked.spin);
		}
		if (state.firing() && (tracked.fire == null || tracked.fire.isStopped())) {
			tracked.fire = new AirForceMinigunSound(craft, true);
			client.getSoundManager().play(tracked.fire);
		}
		if (state.spin() > tracked.lastSpin) {
			if (tracked.lastSpin == 0.0f) {
				playOneShot(client, craft, Miniguns.SPIN_UP);
			}
			tracked.windingDown = false;
		} else if (state.spin() < tracked.lastSpin && !tracked.windingDown && tracked.lastSpin > 0.3f) {
			playOneShot(client, craft, Miniguns.SPIN_DOWN);
			tracked.windingDown = true;
		}
		tracked.lastSpin = state.spin();
	}

	private static void playOneShot(Minecraft client, AirForceCraft craft, SoundEvent sound) {
		if (client.player == null) {
			return;
		}
		float near = (float) Mth.clamp(1.0 - client.player.distanceTo(craft) / AirForceMinigunSound.RANGE, 0.0, 1.0);
		if (near > 0.0f) {
			client.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.NEUTRAL,
					near, 1.0f, SoundInstance.createUnseededRandom(), craft.getX(), craft.getEyeY(), craft.getZ()));
		}
	}
}
