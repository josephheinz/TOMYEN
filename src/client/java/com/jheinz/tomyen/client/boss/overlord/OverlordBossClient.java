package com.jheinz.tomyen.client.boss.overlord;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.boss.overlord.OverlordBoss;

/** Client-side model layer and entity renderer registration for the Skullcrane Overlord boss. */
public final class OverlordBossClient {
	private OverlordBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(OverlordBoss.SKULLCRANE_OVERLORD, SkullcraneOverlordRenderer::new);
		ModelLayerRegistry.registerModelLayer(SkullcraneOverlordModel.LAYER, SkullcraneOverlordModel::createBodyLayer);
		EntityRendererRegistry.register(OverlordBoss.OVERLORD_LASER_BOLT, OverlordLaserBoltRenderer::new);
	}
}
