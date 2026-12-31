package com.jheinz.tomyen.client.boss.drake;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.drake.AncientCinderDrake;

/**
 * Renders the {@link AncientCinderDrake} with a vibrant emissive {@link EyesLayer} making its molten chest/belly magma
 * cracks, blazing dragon eyes, inner maw, and amber wing membrane veins glow dramatically in the dark.
 */
public class AncientCinderDrakeRenderer
		extends MobRenderer<AncientCinderDrake, AncientCinderDrakeRenderState, AncientCinderDrakeModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/cinder_drake/ancient_cinder_drake.png");
	private static final RenderType GLOW_LAYER = RenderTypes.eyes(
			MyMod.id("textures/entity/cinder_drake/ancient_cinder_drake_glow.png"));

	public AncientCinderDrakeRenderer(EntityRendererProvider.Context context) {
		super(context, new AncientCinderDrakeModel(context.bakeLayer(AncientCinderDrakeModel.LAYER)), 1.4f);
		addLayer(new MoltenGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(AncientCinderDrakeRenderState state) {
		return TEXTURE;
	}

	@Override
	public AncientCinderDrakeRenderState createRenderState() {
		return new AncientCinderDrakeRenderState();
	}

	@Override
	public void extractRenderState(AncientCinderDrake drake, AncientCinderDrakeRenderState state, float partialTicks) {
		super.extractRenderState(drake, state, partialTicks);
		state.action = drake.getAction();
		state.animTicks = drake.getSmoothAnimTicks(partialTicks);
		state.hoverBlend = drake.getHoverBlend(partialTicks);
		state.enraged = drake.isEnraged();

		// Vibrant magma pulse; flares to full brilliance during breath, dive, and Phase 2 enraged!
		float pulse = 0.80f + 0.14f * Mth.sin(state.ageInTicks * (state.enraged ? 0.24f : 0.12f));
		if (state.enraged) {
			pulse = Math.max(pulse, 0.92f);
		}
		if (state.action == AncientCinderDrake.ACTION_BREATH_CHARGE
				|| state.action == AncientCinderDrake.ACTION_BREATH_FIRE
				|| state.action == AncientCinderDrake.ACTION_DIVE_HOVER
				|| state.action == AncientCinderDrake.ACTION_DIVE_SLAM) {
			pulse = 1.0f;
		}
		state.glowIntensity = Mth.clamp(pulse, 0.0f, 1.0f);
	}

	@Override
	protected AABB getBoundingBoxForCulling(AncientCinderDrake drake, float partialTicks) {
		// Wide wingspan and long sweeping tail reach far outside the collision box.
		return super.getBoundingBoxForCulling(drake, partialTicks).inflate(2.6, 1.6, 2.6);
	}

	/** Emissive EyesLayer rendering molten magma cracks, fiery eyes, inner mouth, and amber wing veins. */
	private static class MoltenGlowLayer extends EyesLayer<AncientCinderDrakeRenderState, AncientCinderDrakeModel> {
		MoltenGlowLayer(AncientCinderDrakeRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW_LAYER;
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
				AncientCinderDrakeRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}
			float g = state.glowIntensity;
			collector.order(1).submitModel(getParentModel(), state, poseStack, renderType(), light,
					OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0f, g, g, g), null, state.outlineColor);
		}
	}
}
