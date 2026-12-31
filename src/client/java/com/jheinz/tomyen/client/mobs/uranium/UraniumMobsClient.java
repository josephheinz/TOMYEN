package com.jheinz.tomyen.client.mobs.uranium;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.mobs.uranium.UraniumMobs;

/** Registers client models and emissive renderers for the Uranium Mutant Mobs. */
public final class UraniumMobsClient {
	private UraniumMobsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(UraniumMobs.GLOWING_RAT_KING, GlowingRatKingRenderer::new);
		ModelLayerRegistry.registerModelLayer(GlowingRatKingModel.LAYER, GlowingRatKingModel::createBodyLayer);

		EntityRendererRegistry.register(UraniumMobs.TWO_HEADED_COW, TwoHeadedCowRenderer::new);
		ModelLayerRegistry.registerModelLayer(TwoHeadedCowModel.LAYER, TwoHeadedCowModel::createBodyLayer);
	}
}
