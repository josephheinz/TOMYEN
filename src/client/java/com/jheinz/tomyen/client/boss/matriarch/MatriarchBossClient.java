package com.jheinz.tomyen.client.boss.matriarch;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.boss.matriarch.MatriarchBoss;

/** Client-side renderer and model layer registration for the Dread Catfish Matriarch boss. */
public final class MatriarchBossClient {
	private MatriarchBossClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(MatriarchBoss.DREAD_CATFISH_MATRIARCH, DreadCatfishMatriarchRenderer::new);
		ModelLayerRegistry.registerModelLayer(DreadCatfishMatriarchModel.LAYER, DreadCatfishMatriarchModel::createBodyLayer);
		EntityRendererRegistry.register(MatriarchBoss.ABYSSAL_BRINE, AbyssalBrineRenderer::new);
	}
}
