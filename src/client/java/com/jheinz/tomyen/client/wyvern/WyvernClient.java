package com.jheinz.tomyen.client.wyvern;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

import com.jheinz.tomyen.wyvern.Wyverns;

/** Client registration for all 4 Elemental Wyverns and their breath/shard projectile. */
public final class WyvernClient {
	private WyvernClient() {
	}

	public static void initialize() {
		ModelLayerRegistry.registerModelLayer(WyvernModel.LAYER, WyvernModel::createBodyLayer);
		EntityRendererRegistry.register(Wyverns.EARTH_WYVERN, WyvernRenderer::new);
		EntityRendererRegistry.register(Wyverns.FIRE_WYVERN, WyvernRenderer::new);
		EntityRendererRegistry.register(Wyverns.ICE_WYVERN, WyvernRenderer::new);
		EntityRendererRegistry.register(Wyverns.LIGHTNING_WYVERN, WyvernRenderer::new);
		EntityRendererRegistry.register(Wyverns.WYVERN_BREATH, context -> new ThrownItemRenderer<>(context, 1.35f, true));
	}
}
