package com.jheinz.tomyen.client.danceoff;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.danceoff.DanceOffNetworking.BeatHitPayload;
import com.jheinz.tomyen.danceoff.DanceOffNetworking.EndPayload;
import com.jheinz.tomyen.danceoff.DanceOffNetworking.StartPayload;

/**
 * Client-side controller for the Villager Dance-Off rhythm minigame.
 * Captures Right-Click, Left-Click, and Space/Jump presses on the beat while keeping the mouse free.
 */
public final class DanceOffClient {
	static final int RESULT_TICKS = 52;

	static DanceOffMinigame game;
	static int endAge;
	static EndPayload verdict;
	private static boolean wasJumpDown;

	private DanceOffClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(StartPayload.TYPE, (payload, context) -> start(payload));
		ClientPlayNetworking.registerGlobalReceiver(EndPayload.TYPE, (payload, context) -> end(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
		ClientTickEvents.START_CLIENT_TICK.register(DanceOffClient::tick);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MyMod.id("dance_off"), DanceOffHud::extract);
	}

	private static void start(StartPayload payload) {
		game = new DanceOffMinigame(payload.sessionId(), payload.seed(), payload.totalBeats());
		verdict = null;
		endAge = 0;
		Minecraft mc = Minecraft.getInstance();
		wasJumpDown = mc.options.keyJump.isDown();
	}

	private static void end(EndPayload payload) {
		if (game == null || payload.sessionId() != game.sessionId) {
			return;
		}
		verdict = payload;
		if (game.running()) {
			game.finished = true;
			endAge = game.age;
		}
	}

	private static void reset() {
		game = null;
		verdict = null;
		wasJumpDown = false;
	}

	static void sendBeat(int sessionId, int beatIndex, int grade) {
		ClientPlayNetworking.send(new BeatHitPayload(sessionId, beatIndex, grade));
	}

	static void localSound(SoundEvent sound, float volume, float pitch) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null) {
			mc.level.playLocalSound(mc.player, sound, SoundSource.RECORDS, volume, pitch);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			reset();
			return;
		}
		if (game == null) {
			wasJumpDown = mc.options.keyJump.isDown();
			return;
		}
		if (mc.isPaused()) {
			return;
		}

		int presses = 0;
		boolean jumpDown = mc.options.keyJump.isDown();
		if (game.running() && mc.gui.screen() == null) {
			// Consume Right-Click & Left-Click BEFORE vanilla handleKeybinds so player doesn't punch or open villager trade!
			while (mc.options.keyUse.consumeClick()) {
				presses++;
			}
			while (mc.options.keyAttack.consumeClick()) {
				presses++;
			}
			// Rising edge of Space / Jump triggers a beat hit AND lets the player groove-hop!
			if (jumpDown && !wasJumpDown) {
				presses++;
			}
		}
		wasJumpDown = jumpDown;

		boolean wasRunning = game.running();
		game.tick(presses);
		if (wasRunning && !game.running()) {
			endAge = game.age;
		}
		if (!game.running() && game.age - endAge > RESULT_TICKS) {
			game = null;
			verdict = null;
		}
	}
}
