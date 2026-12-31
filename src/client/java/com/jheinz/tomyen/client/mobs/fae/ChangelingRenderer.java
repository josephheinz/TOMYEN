package com.jheinz.tomyen.client.mobs.fae;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.fae.Changeling;

public class ChangelingRenderer extends MobRenderer<Changeling, ChangelingRenderState, ChangelingModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/fae/changeling.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/fae/changeling_glow.png"));

	public ChangelingRenderer(EntityRendererProvider.Context context) {
		super(context, new ChangelingModel(context.bakeLayer(ChangelingModel.LAYER)), 0.5f);
		addLayer(new ChangelingGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(ChangelingRenderState state) {
		return TEXTURE;
	}

	@Override
	public ChangelingRenderState createRenderState() {
		return new ChangelingRenderState();
	}

	@Override
	public void extractRenderState(Changeling entity, ChangelingRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.revealed = entity.isRevealed();
		state.hasLoot = entity.hasStolenLoot();
	}

	private static class ChangelingGlowLayer extends EyesLayer<ChangelingRenderState, ChangelingModel> {
		ChangelingGlowLayer(ChangelingRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
