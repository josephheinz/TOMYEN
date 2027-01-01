package com.jheinz.tomyen.client.wyvern;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import com.jheinz.tomyen.wyvern.ElementalWyvern;
import com.jheinz.tomyen.wyvern.WyvernElement;

/** Render state snapshot for {@link WyvernModel} and {@link WyvernRenderer}. */
public class WyvernRenderState extends LivingEntityRenderState {
	public WyvernElement element = WyvernElement.EARTH;
	public byte action = ElementalWyvern.ACTION_IDLE;
	public float animTicks;
	public float hopBlend;
	public float glowIntensity = 0.85f;
}
