package com.jheinz.tomyen.client.boss.starbound;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.boss.starbound.StarboundBoss;

/** Client-side renderer and model layer registration for the Starbound Core boss and its shard projectiles. */
public final class StarboundBossClient {
	private StarboundBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(StarboundBoss.STARBOUND_CORE, StarboundCoreRenderer::new);
		ModelLayerRegistry.registerModelLayer(StarboundCoreModel.LAYER, StarboundCoreModel::createLayer);
		EntityRendererRegistry.register(StarboundBoss.STAR_SHARD, StarShardRenderer::new);
	}
}
