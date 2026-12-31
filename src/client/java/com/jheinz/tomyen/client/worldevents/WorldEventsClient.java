package com.jheinz.tomyen.client.worldevents;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import com.jheinz.tomyen.worldevents.cheese.MoonCheese;
import com.jheinz.tomyen.worldevents.fishrain.RainingFish;

/**
 * Client-side registrations for World & Sky Events (Moon Cheese Meteorite & Raining Fish).
 */
public final class WorldEventsClient {
	private WorldEventsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(MoonCheese.CHEESE_METEOR, CheeseMeteorRenderer::new);
		EntityRendererRegistry.register(RainingFish.SKY_FISH, SkyFishRenderer::new);
	}
}
