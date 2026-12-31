package com.jheinz.tomyen.client.isle;

import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.client.isle.shade.ShadeRenderer;
import com.jheinz.tomyen.client.isle.shade.SoulTideClient;
import com.jheinz.tomyen.client.isle.shade.SoulWispRenderer;
import com.jheinz.tomyen.isle.Isle;
import com.jheinz.tomyen.isle.shade.IsleShades;

/**
 * The Isle of the Damned on the client: the Revenant's volumetric Ghost Shader renderer, the gravestone's carved name
 * and HUD hint; and the Shades', Soul Wisps', rising soul-rim particles, and Soul Tide fog/HUD.
 */
public final class IsleClient {
	private IsleClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(Isle.REVENANT, RevenantRenderer::new);
		ModelLayerRegistry.registerModelLayer(RevenantRenderer.RIM, () -> RevenantRenderer.createRim(false));
		ModelLayerRegistry.registerModelLayer(RevenantRenderer.RIM_SLIM, () -> RevenantRenderer.createRim(true));
		ModelLayerRegistry.registerModelLayer(RevenantRenderer.AURA, () -> RevenantRenderer.createAura(false));
		ModelLayerRegistry.registerModelLayer(RevenantRenderer.AURA_SLIM, () -> RevenantRenderer.createAura(true));
		BlockEntityRendererRegistry.register(Isle.GRAVESTONE_ENTITY, GravestoneRenderer::new);
		HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, MyMod.id("isle_hint"), IsleHud::extract);
		EntityRendererRegistry.register(IsleShades.SHADE, ShadeRenderer::new);
		EntityRendererRegistry.register(IsleShades.SOUL_WISP_ENTITY, SoulWispRenderer::new);
		SoulTideClient.initialize();
		IsleGhostShader.initialize();
	}
}
