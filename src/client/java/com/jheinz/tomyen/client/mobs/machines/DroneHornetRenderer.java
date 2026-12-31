package com.jheinz.tomyen.client.mobs.machines;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.DroneHornet;

/**
 * Renders the Drone Hornet quadcopter wasp with its glowing red camera lens ({@link EyesLayer}).
 */
public class DroneHornetRenderer extends MobRenderer<DroneHornet, DroneHornetRenderer.State, DroneHornetModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/machines/drone_hornet.png");
	private static final RenderType LENS = RenderTypes.eyes(MyMod.id("textures/entity/machines/drone_hornet_eyes.png"));

	public static class State extends LivingEntityRenderState {
		public int fireRecoil;
	}

	public DroneHornetRenderer(EntityRendererProvider.Context context) {
		super(context, new DroneHornetModel(context.bakeLayer(DroneHornetModel.LAYER)), 0.4f);
		addLayer(new HornetLensLayer(this));
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(DroneHornet drone, State state, float partialTicks) {
		super.extractRenderState(drone, state, partialTicks);
		state.fireRecoil = drone.fireRecoil();
	}

	private static class HornetLensLayer extends EyesLayer<State, DroneHornetModel> {
		HornetLensLayer(DroneHornetRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return LENS;
		}
	}
}
