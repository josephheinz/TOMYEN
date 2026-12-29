package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.datacenter.RogueMainframeEntity;

/** Renders the towering Rogue Mainframe Server-Rack Mech Boss. */
public class RogueMainframeRenderer extends MobRenderer<RogueMainframeEntity, LivingEntityRenderState, RogueMainframeModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/datacenter/rogue_mainframe.png");

	public RogueMainframeRenderer(EntityRendererProvider.Context context) {
		super(context, new RogueMainframeModel(context.bakeLayer(RogueMainframeModel.LAYER)), 1.3f);
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}
}
