package com.jheinz.tomyen.client.mobs.fae;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.mobs.fae.FaeMobs;

/** Registers client models and renderers for the 3 Fae &amp; Feywild mobs. */
public final class FaeMobsClient {
	private FaeMobsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(FaeMobs.WILL_O_WISP, WillOWispRenderer::new);
		ModelLayerRegistry.registerModelLayer(WillOWispModel.LAYER, WillOWispModel::createBodyLayer);

		EntityRendererRegistry.register(FaeMobs.CHANGELING, ChangelingRenderer::new);
		ModelLayerRegistry.registerModelLayer(ChangelingModel.LAYER, ChangelingModel::createBodyLayer);

		EntityRendererRegistry.register(FaeMobs.TOADSTOOL_TROLL, ToadstoolTrollRenderer::new);
		ModelLayerRegistry.registerModelLayer(ToadstoolTrollModel.LAYER, ToadstoolTrollModel::createBodyLayer);
	}
}
