package com.jheinz.tomyen.client.arsenal.techa;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import com.jheinz.tomyen.arsenal.techa.TechWeaponsA;

/** Client-side registration for Weird Ranged & Tech Weapons (Part A) projectile renderers. */
public final class TechWeaponsAClient {
	private TechWeaponsAClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(TechWeaponsA.CRYO_FOAM, TechProjectileRenderers.CryoFoamRenderer::new);
		EntityRendererRegistry.register(TechWeaponsA.ANCHOR_PROJECTILE, TechProjectileRenderers.AnchorRenderer::new);
		EntityRendererRegistry.register(TechWeaponsA.SWARM_MISSILE, TechProjectileRenderers.SwarmMissileRenderer::new);
	}
}
