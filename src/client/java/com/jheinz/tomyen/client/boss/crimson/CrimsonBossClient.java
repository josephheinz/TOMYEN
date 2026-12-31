package com.jheinz.tomyen.client.boss.crimson;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.boss.crimson.CrimsonBoss;

/** Client registration for The Crimson Sovereign, Blood Sigil projectiles, and Crimson Bats. */
public final class CrimsonBossClient {
	private CrimsonBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(CrimsonBoss.CRIMSON_SOVEREIGN, CrimsonSovereignRenderer::new);
		ModelLayerRegistry.registerModelLayer(CrimsonSovereignModel.LAYER, CrimsonSovereignModel::createBodyLayer);

		EntityRendererRegistry.register(CrimsonBoss.BLOOD_SIGIL, BloodSigilRenderer::new);

		EntityRendererRegistry.register(CrimsonBoss.CRIMSON_BAT, CrimsonBatRenderer::new);
		ModelLayerRegistry.registerModelLayer(CrimsonBatModel.LAYER, CrimsonBatModel::createBodyLayer);
	}
}
