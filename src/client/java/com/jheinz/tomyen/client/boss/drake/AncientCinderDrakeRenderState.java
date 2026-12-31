package com.jheinz.tomyen.client.boss.drake;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import com.jheinz.tomyen.boss.drake.AncientCinderDrake;

/** Render state snapshot for {@link AncientCinderDrakeModel} and {@link AncientCinderDrakeRenderer}. */
public class AncientCinderDrakeRenderState extends LivingEntityRenderState {
	public byte action = AncientCinderDrake.ACTION_IDLE;
	public float animTicks;
	public float hoverBlend;
	public boolean enraged;
	public float glowIntensity = 0.9f;
}
