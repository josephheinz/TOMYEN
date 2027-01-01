package com.jheinz.tomyen.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.jheinz.tomyen.client.GunAim;
import com.jheinz.tomyen.client.GunScope;

/** Walking barely bobs the view (or the gun with it) while aiming down a sight or full scope, so the sight stays on target. */
@Mixin(GameRenderer.class)
public abstract class GameRendererAimBobMixin {
	private static final float AIMED_BOB = 0.03f;

	@ModifyVariable(method = "bobView", at = @At("STORE"), ordinal = 1)
	private float tomyen$steadyWhileAiming(float bob) {
		Minecraft mc = Minecraft.getInstance();
		float aim = GunAim.update(mc.player);
		if (mc.player != null && GunScope.throughScope(mc.player)) {
			aim = 1.0f;
		}
		return bob * (1.0f - (1.0f - AIMED_BOB) * aim);
	}
}
