package com.jheinz.tomyen.client.boss.matriarch;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state snapshot extracted each frame for {@link DreadCatfishMatriarchModel} and {@link DreadCatfishMatriarchRenderer}. */
public class DreadCatfishMatriarchRenderState extends LivingEntityRenderState {
	public byte attackState;
	public int animTimer;
	public boolean phase2;
	public boolean inWater;
	public float swim;
	public float tailPhase;
	public float mouthOpen;
	public float lureFlare;
	public float pitch;
	public float maelstromSpin;
}
