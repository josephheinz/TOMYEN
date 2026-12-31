package com.jheinz.tomyen.client.mobs.uranium;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.uranium.GlowingRatKing;

/**
 * Renders the {@link GlowingRatKing} with an emissive {@link EyesLayer} that makes its neon toxic-green eyes and
 * radioactive uranium spine veins blaze in dark deep caves, scaling smoothly by cluster tier (3 -> 2 -> 1).
 */
public class GlowingRatKingRenderer extends MobRenderer<GlowingRatKing, GlowingRatKingRenderState, GlowingRatKingModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/uranium/glowing_rat_king.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/uranium/glowing_rat_king_glow.png"));

	public GlowingRatKingRenderer(EntityRendererProvider.Context context) {
		super(context, new GlowingRatKingModel(context.bakeLayer(GlowingRatKingModel.LAYER)), 0.7f);
		addLayer(new RatGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(GlowingRatKingRenderState state) {
		return TEXTURE;
	}

	@Override
	public GlowingRatKingRenderState createRenderState() {
		return new GlowingRatKingRenderState();
	}

	@Override
	public void extractRenderState(GlowingRatKing entity, GlowingRatKingRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.clusterSize = entity.getClusterSize();
		state.renderScale = entity.renderScale();
	}

	@Override
	protected void scale(GlowingRatKingRenderState state, PoseStack poseStack) {
		float s = state.renderScale;
		poseStack.scale(s, s, s);
	}

	@Override
	protected float getShadowRadius(GlowingRatKingRenderState state) {
		return super.getShadowRadius(state) * state.renderScale;
	}

	private static class RatGlowLayer extends EyesLayer<GlowingRatKingRenderState, GlowingRatKingModel> {
		RatGlowLayer(GlowingRatKingRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
