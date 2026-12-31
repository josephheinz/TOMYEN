package com.jheinz.tomyen.client.boss.scrap;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

import com.jheinz.tomyen.boss.scrap.ScrapKingBoss;

/** Client registration for The Scrap King's model layer, renderer, and fiery cinder projectile renderer. */
public final class ScrapKingBossClient {
	private ScrapKingBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(ScrapKingBoss.SCRAP_KING, ScrapKingRenderer::new);
		ModelLayerRegistry.registerModelLayer(ScrapKingModel.LAYER, ScrapKingModel::createBodyLayer);
		EntityRendererRegistry.register(ScrapKingBoss.SCRAP_CINDER, context -> new ThrownItemRenderer<>(context, 1.15f, true));
	}
}
