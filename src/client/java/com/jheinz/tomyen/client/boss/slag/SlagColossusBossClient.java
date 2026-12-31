package com.jheinz.tomyen.client.boss.slag;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

import com.jheinz.tomyen.boss.slag.SlagColossusBoss;

/** Client registration for The Slag Colossus model layer, renderer, and burning crude-oil glob projectile. */
public final class SlagColossusBossClient {
	private SlagColossusBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(SlagColossusBoss.SLAG_COLOSSUS, SlagColossusRenderer::new);
		ModelLayerRegistry.registerModelLayer(SlagColossusModel.LAYER, SlagColossusModel::createBodyLayer);
		EntityRendererRegistry.register(SlagColossusBoss.SLAG_OIL_GLOB, context -> new ThrownItemRenderer<>(context, 2.2f, true));
	}
}
