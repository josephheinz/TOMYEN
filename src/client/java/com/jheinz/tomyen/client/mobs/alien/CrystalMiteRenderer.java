package com.jheinz.tomyen.client.mobs.alien;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.alien.CrystalMite;

public class CrystalMiteRenderer extends MobRenderer<CrystalMite, CrystalMiteRenderState, CrystalMiteModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/alien/crystal_mite.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/alien/crystal_mite_glow.png"));

	public CrystalMiteRenderer(EntityRendererProvider.Context context) {
		super(context, new CrystalMiteModel(context.bakeLayer(CrystalMiteModel.LAYER)), 0.45f);
		addLayer(new CrystalMiteGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(CrystalMiteRenderState state) {
		return TEXTURE;
	}

	@Override
	public CrystalMiteRenderState createRenderState() {
		return new CrystalMiteRenderState();
	}

	@Override
	public void extractRenderState(CrystalMite entity, CrystalMiteRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.lunging = entity.isLunging();
	}

	private static class CrystalMiteGlowLayer extends EyesLayer<CrystalMiteRenderState, CrystalMiteModel> {
		CrystalMiteGlowLayer(CrystalMiteRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
