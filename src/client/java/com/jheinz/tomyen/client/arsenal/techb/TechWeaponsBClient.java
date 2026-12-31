package com.jheinz.tomyen.client.arsenal.techb;

import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

import com.jheinz.tomyen.arsenal.techb.TechWeaponsB;

/** Client-side renderers for Tech Weapons Part B projectiles and the Boss Trophy Stand rotating display BER. */
public final class TechWeaponsBClient {
	private TechWeaponsBClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(TechWeaponsB.TONIC_DART, ThrownItemRenderer::new);
		EntityRendererRegistry.register(TechWeaponsB.FOAM_GLOB, ThrownItemRenderer::new);
		EntityRendererRegistry.register(TechWeaponsB.CAVE_FLARE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(TechWeaponsB.THROWN_BRIEFCASE, ThrownItemRenderer::new);
		BlockEntityRendererRegistry.register(TechWeaponsB.BOSS_TROPHY_STAND_ENTITY, BossTrophyStandRenderer::new);
	}
}
