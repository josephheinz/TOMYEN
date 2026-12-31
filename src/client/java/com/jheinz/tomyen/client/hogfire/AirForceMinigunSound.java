package com.jheinz.tomyen.client.hogfire;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import com.jheinz.tomyen.hogfire.AirForceCraft;
import com.jheinz.tomyen.minigun.MinigunState;
import com.jheinz.tomyen.minigun.Miniguns;

/**
 * Looping rotary minigun motor whine or firing roar following a Horse Minigun Gunship (or gun-mounted Wool Fighter)
 * in flight, faded cleanly with distance.
 */
public class AirForceMinigunSound extends AbstractTickableSoundInstance {
	static final double RANGE = 52.0;
	private final AirForceCraft craft;
	private final boolean fireLoop;

	public AirForceMinigunSound(AirForceCraft craft, boolean fireLoop) {
		super(fireLoop ? Miniguns.FIRE : Miniguns.SPIN, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.craft = craft;
		this.fireLoop = fireLoop;
		looping = true;
		delay = 0;
		volume = 0.0f;
		follow();
	}

	private void follow() {
		x = craft.getX();
		y = craft.getY() + 1.0;
		z = craft.getZ();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (craft.isRemoved() || !craft.usesRotaryMinigun()) {
			stop();
			return;
		}
		follow();
		MinigunState state = craft.gunState();
		Player listener = Minecraft.getInstance().player;
		double distance = listener == null ? 0.0 : listener.distanceTo(craft);
		float near = (float) Mth.clamp(1.0 - distance / RANGE, 0.0, 1.0);
		float target;
		if (fireLoop) {
			target = state.firing() ? near : 0.0f;
			volume = Mth.approach(volume, target, state.firing() ? 0.5f : 0.25f);
			pitch = 0.88f + 0.14f * state.spin();
		} else {
			target = state.spin() * near * 0.85f;
			volume = Mth.approach(volume, target, 0.15f);
			pitch = 0.5f + 0.5f * state.spin();
		}
		if (target <= 0.0f && volume <= 0.0f) {
			stop();
		}
	}
}
