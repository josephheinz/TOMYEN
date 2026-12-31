package com.jheinz.tomyen.client.mobs.alien;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.alien.GreyScout;

public class GreyScoutRenderer extends MobRenderer<GreyScout, GreyScoutRenderState, GreyScoutModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/alien/grey_scout.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/alien/grey_scout_glow.png"));

	public GreyScoutRenderer(EntityRendererProvider.Context context) {
		super(context, new GreyScoutModel(context.bakeLayer(GreyScoutModel.LAYER)), 0.4f);
		addLayer(new GreyScoutGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(GreyScoutRenderState state) {
		return TEXTURE;
	}

	@Override
	public GreyScoutRenderState createRenderState() {
		return new GreyScoutRenderState();
	}

	@Override
	public void extractRenderState(GreyScout entity, GreyScoutRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.seed = (entity.getId() % 47) * 0.63f;
		state.zapRaise = entity.zapRaise(partialTicks);
	}

	private static class GreyScoutGlowLayer extends EyesLayer<GreyScoutRenderState, GreyScoutModel> {
		GreyScoutGlowLayer(GreyScoutRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
