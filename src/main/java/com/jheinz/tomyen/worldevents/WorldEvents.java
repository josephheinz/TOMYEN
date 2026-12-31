package com.jheinz.tomyen.worldevents;

import com.jheinz.tomyen.worldevents.cheese.MoonCheese;
import com.jheinz.tomyen.worldevents.fishrain.RainingFish;

/**
 * Sky & world events: Moon Cheese Meteorites and Raining Fish weather events.
 */
public final class WorldEvents {
	private WorldEvents() {
	}

	public static void initialize() {
		MoonCheese.initialize();
		RainingFish.initialize();
	}
}
