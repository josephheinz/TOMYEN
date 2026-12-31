package com.jheinz.tomyen.client.boss.crimson;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state snapshot for The Crimson Sovereign. */
public class CrimsonSovereignRenderState extends LivingEntityRenderState {
	public byte action;
	public float animTimer;
	public boolean phase2;
	public float wingFlare;
	public float blinkFade = 1.0f;
	public float glowPulse = 1.0f;
}
