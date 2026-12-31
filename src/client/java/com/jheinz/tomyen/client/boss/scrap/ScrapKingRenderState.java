package com.jheinz.tomyen.client.boss.scrap;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Client render state extracted each frame for {@link ScrapKingModel} and {@link ScrapKingRenderer}. */
public class ScrapKingRenderState extends LivingEntityRenderState {
	/** Active synced boss attack state ({@code ScrapKing.STATE_*}). */
	public byte attackState;
	/** Smoothly interpolated tick count within the current attack state. */
	public float animTicks;
	/** Whether the boss is in Phase 2 (&lt;50% HP). */
	public boolean phaseTwo;
	/** Furnace glow intensity multiplier (0..1), flaring during attack windups and Phase 2. */
	public float furnaceFlare;
}
