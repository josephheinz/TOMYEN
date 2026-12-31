package com.jheinz.tomyen.client.boss.crimson;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.crimson.CrimsonSovereign;

/**
 * Renderer for The Crimson Sovereign with an emissive eyes/ruby/sigil glow layer that pulses
 * brighter during Phase 2 and Sanguine Nova, plus translucent fade during Bat-Swarm Blink.
 */
public class CrimsonSovereignRenderer
		extends MobRenderer<CrimsonSovereign, CrimsonSovereignRenderState, CrimsonSovereignModel> {

	private static final Identifier TEXTURE = MyMod.id("textures/entity/crimson_sovereign/crimson_sovereign.png");
	private static final RenderType EYES_GLOW =
			RenderTypes.eyes(MyMod.id("textures/entity/crimson_sovereign/crimson_sovereign_eyes.png"));

	public CrimsonSovereignRenderer(EntityRendererProvider.Context context) {
		super(context, new CrimsonSovereignModel(context.bakeLayer(CrimsonSovereignModel.LAYER)), 0.55f);
		addLayer(new SovereignGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(CrimsonSovereignRenderState state) {
		return TEXTURE;
	}

	@Override
	public CrimsonSovereignRenderState createRenderState() {
		return new CrimsonSovereignRenderState();
	}

	@Override
	public void extractRenderState(CrimsonSovereign entity, CrimsonSovereignRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.action = entity.getAction();
		state.animTimer = entity.getAnimTimer() + partialTicks;
		state.phase2 = entity.isPhase2();
		state.wingFlare = entity.getWingFlare(partialTicks);
		state.blinkFade = entity.getBlinkFade(partialTicks);
		float basePulse = 0.78f + 0.16f * Mth.sin(state.ageInTicks * 0.12f);
		if (state.phase2 || state.action == CrimsonSovereign.ACTION_NOVA_CHARGE) {
			basePulse = Mth.clamp(basePulse + 0.25f, 0.0f, 1.0f);
		}
		state.glowPulse = basePulse;
	}

	@Override
	protected @Nullable RenderType getRenderType(CrimsonSovereignRenderState state, boolean bodyVisible,
			boolean forceTransparent, boolean glowing) {
		if (state.blinkFade < 0.98f) {
			return RenderTypes.entityTranslucent(TEXTURE);
		}
		return RenderTypes.entityCutout(TEXTURE);
	}

	@Override
	protected int getModelTint(CrimsonSovereignRenderState state) {
		return ARGB.white(state.blinkFade);
	}

	@Override
	protected float getShadowRadius(CrimsonSovereignRenderState state) {
		return super.getShadowRadius(state) * state.blinkFade;
	}

	@Override
	protected AABB getBoundingBoxForCulling(CrimsonSovereign entity, float partialTicks) {
		// Wide flaring bat wings extend well past the core collision hitbox
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.5, 0.6, 1.5);
	}

	private static class SovereignGlowLayer
			extends RenderLayer<CrimsonSovereignRenderState, CrimsonSovereignModel> {

		SovereignGlowLayer(CrimsonSovereignRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
				CrimsonSovereignRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}
			float g = state.glowPulse * Math.max(0.4f, state.blinkFade);
			collector.order(1).submitModel(getParentModel(), state, poseStack, EYES_GLOW, light,
					OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0f, g, g, g), null, state.outlineColor);
		}
	}
}
