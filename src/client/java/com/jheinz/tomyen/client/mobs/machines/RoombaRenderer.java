package com.jheinz.tomyen.client.mobs.machines;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.RoombaEntity;

/**
 * Renders the Roomba vacuum bot with its glowing cyan/green LED top ring &amp; front sensor strip ({@link EyesLayer}).
 */
public class RoombaRenderer extends MobRenderer<RoombaEntity, RoombaRenderer.State, RoombaModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/machines/roomba.png");
	private static final RenderType LEDS = RenderTypes.eyes(MyMod.id("textures/entity/machines/roomba_eyes.png"));

	public static class State extends LivingEntityRenderState {
		public boolean vacuuming;
		public int storedCount;
	}

	public RoombaRenderer(EntityRendererProvider.Context context) {
		super(context, new RoombaModel(context.bakeLayer(RoombaModel.LAYER)), 0.35f);
		addLayer(new RoombaLedLayer(this));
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
	public void extractRenderState(RoombaEntity roomba, State state, float partialTicks) {
		super.extractRenderState(roomba, state, partialTicks);
		state.vacuuming = roomba.isVacuuming();
		state.storedCount = roomba.storedCount();
	}

	private static class RoombaLedLayer extends EyesLayer<State, RoombaModel> {
		RoombaLedLayer(RoombaRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return LEDS;
		}
	}
}
