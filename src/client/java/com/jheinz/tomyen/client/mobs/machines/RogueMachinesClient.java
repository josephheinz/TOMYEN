package com.jheinz.tomyen.client.mobs.machines;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

import com.jheinz.tomyen.mobs.machines.RogueMachines;

/**
 * Registers entity renderers and sculpted model layers for all 4 Rogue Machines and the Drone Hornet's BB projectile.
 */
public final class RogueMachinesClient {
	private RogueMachinesClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(RogueMachines.RUST_CRAWLER, RustCrawlerRenderer::new);
		ModelLayerRegistry.registerModelLayer(RustCrawlerModel.LAYER, RustCrawlerModel::createLayer);

		EntityRendererRegistry.register(RogueMachines.VENDING_MIMIC, VendingMimicRenderer::new);
		ModelLayerRegistry.registerModelLayer(VendingMimicModel.LAYER, VendingMimicModel::createLayer);

		EntityRendererRegistry.register(RogueMachines.ROOMBA, RoombaRenderer::new);
		ModelLayerRegistry.registerModelLayer(RoombaModel.LAYER, RoombaModel::createLayer);

		EntityRendererRegistry.register(RogueMachines.DRONE_HORNET, DroneHornetRenderer::new);
		ModelLayerRegistry.registerModelLayer(DroneHornetModel.LAYER, DroneHornetModel::createLayer);

		EntityRendererRegistry.register(RogueMachines.HORNET_BB, HornetBbRenderer::new);
	}
}
