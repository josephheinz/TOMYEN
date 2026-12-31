package com.jheinz.tomyen.client.worldevents;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;

import com.jheinz.tomyen.worldevents.cheese.MoonCheese;
import com.jheinz.tomyen.worldevents.cheese.MoonCheeseGear;
import com.jheinz.tomyen.worldevents.fishrain.RainingFish;

/**
 * Client-side registrations for World &amp; Sky Events (Moon Cheese Meteorite, Moon Cheese Gear &amp; Raining Fish).
 */
public final class WorldEventsClient {
	private static boolean wasUsing;

	private WorldEventsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(MoonCheese.CHEESE_METEOR, CheeseMeteorRenderer::new);
		EntityRendererRegistry.register(RainingFish.SKY_FISH, SkyFishRenderer::new);
		ClientTickEvents.END_CLIENT_TICK.register(WorldEventsClient::onClientTick);
	}

	private static void onClientTick(Minecraft client) {
		if (client.player == null || client.getConnection() == null) {
			wasUsing = false;
			return;
		}
		boolean inWorld = client.mouseHandler != null && client.mouseHandler.isMouseGrabbed();
		if (!inWorld || client.player.isSpectator()) {
			wasUsing = false;
			return;
		}
		boolean using = client.options.keyUse.isDown();
		boolean useEdge = using && !wasUsing;
		wasUsing = using;

		// Emergency Cheese Nibble: Sneak + Right-Click with an empty main hand when wearing Moon Cheese Armor & hungry.
		if (useEdge
				&& client.player.isShiftKeyDown()
				&& client.player.getMainHandItem().isEmpty()
				&& client.player.canEat(false)
				&& MoonCheeseGear.countMoonCheeseArmor(client.player) > 0) {
			ClientPlayNetworking.send(MoonCheeseGear.CheeseNibble.INSTANCE);
		}
	}
}
