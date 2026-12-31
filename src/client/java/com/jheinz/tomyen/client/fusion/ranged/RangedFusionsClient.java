package com.jheinz.tomyen.client.fusion.ranged;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

import com.jheinz.tomyen.fusion.ranged.RangedFusions;

/** Client-side registration for the 5 Ranged Item Fusions (projectiles, tethered harpoon, vortex, and Holy Ray beam). */
public final class RangedFusionsClient {
	private RangedFusionsClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(RangedFusions.CHUM_PELLET, RangedFusionRenderers.ChumPelletRenderer::new);
		EntityRendererRegistry.register(RangedFusions.HARPOON_HOOKSHOT_ENTITY, RangedFusionRenderers.HarpoonHookshotRenderer::new);
		EntityRendererRegistry.register(RangedFusions.FEATHER_DART, RangedFusionRenderers.FeatherDartRenderer::new);
		EntityRendererRegistry.register(RangedFusions.SOUL_VORTEX, RangedFusionRenderers.SoulVortexRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(RangedFusions.HolyRayBeamPayload.TYPE,
				(payload, context) -> HolyRayBeams.receive(payload));
		LevelRenderEvents.COLLECT_SUBMITS.register(HolyRayBeams::submit);
	}
}
