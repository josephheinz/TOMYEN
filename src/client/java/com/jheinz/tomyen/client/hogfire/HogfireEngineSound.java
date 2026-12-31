package com.jheinz.tomyen.client.hogfire;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import com.jheinz.tomyen.hogfire.AirForceCraft;
import com.jheinz.tomyen.hogfire.AirForceRole;
import com.jheinz.tomyen.hogfire.Hogfire;
import com.jheinz.tomyen.hogfire.Hogfires;

/**
 * A Hogfire or Hogfire Air Force aircraft's rocket engine loop, following it around: silent while cold, a low rumble
 * rising to a roar with throttle, higher again with the afterburner lit. Faded out over {@link #RANGE} blocks.
 */
public class HogfireEngineSound extends AbstractTickableSoundInstance {
	private static final double RANGE = 52.0;
	private final Entity craft;

	public HogfireEngineSound(Hogfire hogfire) {
		this((Entity) hogfire);
	}

	public HogfireEngineSound(AirForceCraft airForce) {
		this((Entity) airForce);
	}

	private HogfireEngineSound(Entity craft) {
		super(Hogfires.ENGINE_SOUND, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.craft = craft;
		looping = true;
		delay = 0;
		volume = 0.0f;
		pitch = 0.6f;
		follow();
	}

	private void follow() {
		x = craft.getX();
		y = craft.getY() + 0.8;
		z = craft.getZ();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		boolean hasEngine;
		float throttle;
		boolean running;
		boolean afterburner;
		float pitchBias = 0.0f;

		if (craft instanceof Hogfire hogfire) {
			hasEngine = hogfire.hasEngine();
			throttle = hogfire.throttle();
			running = hogfire.engineRunning();
			afterburner = hogfire.afterburner();
		} else if (craft instanceof AirForceCraft airForce) {
			hasEngine = airForce.hasEngine();
			throttle = airForce.throttle();
			running = airForce.engineRunning();
			afterburner = airForce.afterburner();
			pitchBias = switch (airForce.role()) {
				case CHICKEN_INTERCEPTOR -> 0.22f;
				case COW_BOMBER -> -0.10f;
				case HORSE_GUNSHIP -> -0.05f;
				case WOOL_FIGHTER -> 0.05f;
			};
		} else {
			stop();
			return;
		}

		if (craft.isRemoved() || !hasEngine) {
			stop();
			return;
		}
		follow();
		float targetVolume = running ? 0.35f + throttle * 0.65f + (afterburner ? 0.4f : 0.0f) : 0.0f;
		float targetPitch = Math.max(0.35f, 0.55f + throttle * 0.75f + (afterburner ? 0.3f : 0.0f) + pitchBias);
		Player listener = Minecraft.getInstance().player;
		double distance = listener == null ? 0.0 : listener.distanceTo(craft);
		targetVolume *= (float) Mth.clamp(1.0 - distance / RANGE, 0.0, 1.0);
		volume = Mth.approach(volume, targetVolume, 0.08f);
		pitch = Mth.approach(pitch, running ? targetPitch : 0.5f, 0.05f);
	}
}
