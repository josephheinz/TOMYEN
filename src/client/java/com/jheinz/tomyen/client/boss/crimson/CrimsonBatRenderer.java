package com.jheinz.tomyen.client.boss.crimson;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.crimson.CrimsonBat;

/** Renderer for Crimson Bat minions with a glowing crimson eyes layer. */
public class CrimsonBatRenderer extends MobRenderer<CrimsonBat, LivingEntityRenderState, CrimsonBatModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/crimson_sovereign/crimson_bat.png");
	private static final RenderType EYES = RenderTypes.eyes(MyMod.id("textures/entity/crimson_sovereign/crimson_bat_eyes.png"));

	public CrimsonBatRenderer(EntityRendererProvider.Context context) {
		super(context, new CrimsonBatModel(context.bakeLayer(CrimsonBatModel.LAYER)), 0.25f);
		addLayer(new BatEyesLayer(this));
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	private static class BatEyesLayer extends EyesLayer<LivingEntityRenderState, CrimsonBatModel> {
		BatEyesLayer(CrimsonBatRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return EYES;
		}
	}
}
