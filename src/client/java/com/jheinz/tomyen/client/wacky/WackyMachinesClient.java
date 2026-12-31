package com.jheinz.tomyen.client.wacky;

import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

import com.jheinz.tomyen.wacky.WackyMachines;

/** Client-side registration for Wacky Machines (Microwave spinning turntable BER). */
public final class WackyMachinesClient {
	private WackyMachinesClient() {
	}

	public static void initialize() {
		BlockEntityRendererRegistry.register(WackyMachines.MICROWAVE_ENTITY, MicrowaveRenderer::new);
	}
}
