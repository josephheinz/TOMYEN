package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.datacenter.ComputeDroneEntity;

/** Renders Compute Drones in cyan (nominal) or glowing crimson (Paperclip Maximizer rogue mode). */
public class ComputeDroneRenderer extends MobRenderer<ComputeDroneEntity, ComputeDroneModel.State, ComputeDroneModel> {
	private static final Identifier NOMINAL = MyMod.id("textures/entity/datacenter/compute_drone.png");
	private static final Identifier ROGUE = MyMod.id("textures/entity/datacenter/compute_drone_rogue.png");

	public ComputeDroneRenderer(EntityRendererProvider.Context context) {
		super(context, new ComputeDroneModel(context.bakeLayer(ComputeDroneModel.LAYER)), 0.45f);
	}

	@Override
	public Identifier getTextureLocation(ComputeDroneModel.State state) {
		return state.rogue ? ROGUE : NOMINAL;
	}

	@Override
	public ComputeDroneModel.State createRenderState() {
		return new ComputeDroneModel.State();
	}

	@Override
	public void extractRenderState(ComputeDroneEntity drone, ComputeDroneModel.State state, float partialTick) {
		super.extractRenderState(drone, state, partialTick);
		state.rogue = drone.isPaperclipRogue();
	}
}
