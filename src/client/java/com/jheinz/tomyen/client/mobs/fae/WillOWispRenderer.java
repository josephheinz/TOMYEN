package com.jheinz.tomyen.client.mobs.fae;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.fae.WillOWisp;

public class WillOWispRenderer extends MobRenderer<WillOWisp, WillOWispRenderState, WillOWispModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/fae/will_o_wisp.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/fae/will_o_wisp_glow.png"));

	public WillOWispRenderer(EntityRendererProvider.Context context) {
		super(context, new WillOWispModel(context.bakeLayer(WillOWispModel.LAYER)), 0.25f);
		addLayer(new WispGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(WillOWispRenderState state) {
		return TEXTURE;
	}

	@Override
	public WillOWispRenderState createRenderState() {
		return new WillOWispRenderState();
	}

	@Override
	public void extractRenderState(WillOWisp entity, WillOWispRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.luring = entity.isLuring();
	}

	@Override
	protected int getBlockLightLevel(WillOWisp entity, BlockPos pos) {
		return 15;
	}

	private static class WispGlowLayer extends EyesLayer<WillOWispRenderState, WillOWispModel> {
		WispGlowLayer(WillOWispRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
