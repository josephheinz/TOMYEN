package com.jheinz.tomyen.client.mobs.alien;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.mobs.alien.AlienMobs;

/** Registers entity renderers and custom model layers for the 3 Alien &amp; Meteor Mobs and Stun Bolt projectile. */
public final class AlienMobsClient {
	private AlienMobsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(AlienMobs.GREY_SCOUT, GreyScoutRenderer::new);
		ModelLayerRegistry.registerModelLayer(GreyScoutModel.LAYER, GreyScoutModel::createBodyLayer);

		EntityRendererRegistry.register(AlienMobs.CRYSTAL_MITE, CrystalMiteRenderer::new);
		ModelLayerRegistry.registerModelLayer(CrystalMiteModel.LAYER, CrystalMiteModel::createBodyLayer);

		EntityRendererRegistry.register(AlienMobs.PROBE_DRONE, ProbeDroneRenderer::new);
		ModelLayerRegistry.registerModelLayer(ProbeDroneModel.LAYER, ProbeDroneModel::createBodyLayer);

		EntityRendererRegistry.register(AlienMobs.STUN_BOLT, StunBoltRenderer::new);
	}
}
