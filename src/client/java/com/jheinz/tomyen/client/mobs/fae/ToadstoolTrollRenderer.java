package com.jheinz.tomyen.client.mobs.fae;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.fae.ToadstoolTroll;

public class ToadstoolTrollRenderer extends MobRenderer<ToadstoolTroll, ToadstoolTrollRenderState, ToadstoolTrollModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/fae/toadstool_troll.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/fae/toadstool_troll_glow.png"));

	public ToadstoolTrollRenderer(EntityRendererProvider.Context context) {
		super(context, new ToadstoolTrollModel(context.bakeLayer(ToadstoolTrollModel.LAYER)), 1.1f);
		addLayer(new TrollGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(ToadstoolTrollRenderState state) {
		return TEXTURE;
	}

	@Override
	public ToadstoolTrollRenderState createRenderState() {
		return new ToadstoolTrollRenderState();
	}

	@Override
	public void extractRenderState(ToadstoolTroll entity, ToadstoolTrollRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.action = entity.getAction();
		state.actionProgress = entity.actionProgress(partialTicks);
	}

	@Override
	protected AABB getBoundingBoxForCulling(ToadstoolTroll entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.0, 0.6, 1.0);
	}

	private static class TrollGlowLayer extends EyesLayer<ToadstoolTrollRenderState, ToadstoolTrollModel> {
		TrollGlowLayer(ToadstoolTrollRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
