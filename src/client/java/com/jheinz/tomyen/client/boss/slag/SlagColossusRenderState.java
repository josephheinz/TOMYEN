package com.jheinz.tomyen.client.boss.slag;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state snapshot for {@link com.jheinz.tomyen.boss.slag.SlagColossus}. */
public class SlagColossusRenderState extends LivingEntityRenderState {
	public byte attackState;
	public float animTicks;
	/** Brightness multiplier for glowing magma veins (pulses gently, flares during slam & overpressure). */
	public float glowIntensity = 0.85f;
	/** True while hunching white-hot during Phase 2 Molten Overpressure charge. */
	public boolean whiteHot;
	/** True while Phase 2 Overpressure speed surge is active. */
	public boolean surged;
	public boolean phaseTwo;
}
