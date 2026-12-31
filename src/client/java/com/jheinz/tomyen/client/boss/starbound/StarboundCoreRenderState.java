package com.jheinz.tomyen.client.boss.starbound;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state for {@link StarboundCoreRenderer} and {@link StarboundCoreModel}. */
public class StarboundCoreRenderState extends LivingEntityRenderState {
	public byte bossState;
	public boolean phase2;
	public float exposed;
	public float charge;
	public float volley;
	public float gravity;
	public float gyroAngleInner;
	public float gyroAngleOuter;
}
