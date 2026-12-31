package com.jheinz.tomyen.client.boss.drake;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

import com.jheinz.tomyen.boss.drake.CinderDrakeBoss;

/** Client registration for the Ancient Cinder Drake model, renderer, and blazing Cinder Fireball projectile. */
public final class CinderDrakeBossClient {
	private CinderDrakeBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(CinderDrakeBoss.ANCIENT_CINDER_DRAKE, AncientCinderDrakeRenderer::new);
		ModelLayerRegistry.registerModelLayer(AncientCinderDrakeModel.LAYER, AncientCinderDrakeModel::createBodyLayer);
		EntityRendererRegistry.register(CinderDrakeBoss.CINDER_FIREBALL, context -> new ThrownItemRenderer<>(context, 1.6f, true));
	}
}
