package com.jheinz.tomyen.client.boss.overlord;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state snapshot extracted from {@code SkullcraneOverlord} each frame. */
public class SkullcraneOverlordRenderState extends LivingEntityRenderState {
	public byte attackState;
	public int animTimer;
	public float animProgress;
	public boolean phaseTwo;
	public float treadScroll;
}
