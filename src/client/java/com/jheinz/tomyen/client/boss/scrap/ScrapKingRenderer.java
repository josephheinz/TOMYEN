package com.jheinz.tomyen.client.boss.scrap;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.scrap.ScrapKing;

/**
 * Renderer for {@link ScrapKing}: draws the 128&times;128 Mojang Jappa scrap automaton texture with an emissive
 * {@link EyesLayer} illuminating the glowing orange visor eyes and blazing molten chest furnace grate.
 */
public class ScrapKingRenderer extends MobRenderer<ScrapKing, ScrapKingRenderState, ScrapKingModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/boss/scrap_king.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/boss/scrap_king_glow.png"));

	public ScrapKingRenderer(EntityRendererProvider.Context context) {
		super(context, new ScrapKingModel(context.bakeLayer(ScrapKingModel.LAYER)), 1.0f);
		addLayer(new ScrapKingGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(ScrapKingRenderState state) {
		return TEXTURE;
	}

	@Override
	public ScrapKingRenderState createRenderState() {
		return new ScrapKingRenderState();
	}

	@Override
	public void extractRenderState(ScrapKing king, ScrapKingRenderState state, float partialTicks) {
		super.extractRenderState(king, state, partialTicks);
		state.attackState = king.getAttackState();
		state.animTicks = king.getInterpolatedAnimTicks(partialTicks);
		state.phaseTwo = king.isPhaseTwo();
		state.furnaceFlare = king.getFurnaceFlare(partialTicks);
	}

	@Override
	protected AABB getBoundingBoxForCulling(ScrapKing king, float partialTicks) {
		// Inflate culling box so the giant swinging mallet never clips out at screen edges.
		return super.getBoundingBoxForCulling(king, partialTicks).inflate(1.4, 0.8, 1.4);
	}

	private static class ScrapKingGlowLayer extends EyesLayer<ScrapKingRenderState, ScrapKingModel> {
		ScrapKingGlowLayer(ScrapKingRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
