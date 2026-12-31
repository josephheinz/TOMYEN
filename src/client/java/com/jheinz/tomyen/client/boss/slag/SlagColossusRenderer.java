package com.jheinz.tomyen.client.boss.slag;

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
import com.jheinz.tomyen.boss.slag.SlagColossus;

/**
 * Renders {@link SlagColossus} with its dark charcoal oil-shale &amp; glossy tar body plus an {@link EyesLayer}
 * illuminating its glowing molten-orange eyes, jagged mouth slit, and magma fissures in dark caves.
 * Fissures flare brightly during Seismic Fist Slam windups and blaze white-hot during Phase 2 Molten Overpressure!
 */
public class SlagColossusRenderer extends MobRenderer<SlagColossus, SlagColossusRenderState, SlagColossusModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/boss/slag_colossus.png");
	private static final RenderType MAGMA_GLOW = RenderTypes.eyes(MyMod.id("textures/entity/boss/slag_colossus_glow.png"));

	public SlagColossusRenderer(EntityRendererProvider.Context context) {
		super(context, new SlagColossusModel(context.bakeLayer(SlagColossusModel.LAYER)), 1.15f);
		addLayer(new SlagMagmaEyesLayer(this));
	}

	@Override
	public Identifier getTextureLocation(SlagColossusRenderState state) {
		return TEXTURE;
	}

	@Override
	public SlagColossusRenderState createRenderState() {
		return new SlagColossusRenderState();
	}

	@Override
	public void extractRenderState(SlagColossus boss, SlagColossusRenderState state, float partialTicks) {
		super.extractRenderState(boss, state, partialTicks);
		byte attack = boss.getAttackState();
		state.attackState = attack;
		state.animTicks = attack == SlagColossus.STATE_IDLE ? 0.0f : boss.getAnimTimer() + partialTicks;
		state.surged = boss.isSurged();
		state.phaseTwo = boss.isPhaseTwo();
		state.whiteHot = attack == SlagColossus.STATE_OVERPRESSURE && state.animTicks < SlagColossus.OVERPRESSURE_CHARGE_TICKS;

		float pulse = 0.80f + 0.14f * Mth.sin(state.ageInTicks * 0.12f);
		if (state.whiteHot) {
			float k = Mth.clamp(state.animTicks / SlagColossus.OVERPRESSURE_CHARGE_TICKS, 0.0f, 1.0f);
			state.glowIntensity = 1.0f + k;
		} else if (attack == SlagColossus.STATE_SEISMIC_SLAM && state.animTicks < SlagColossus.SLAM_WINDUP_TICKS) {
			float k = Mth.clamp(state.animTicks / SlagColossus.SLAM_WINDUP_TICKS, 0.0f, 1.0f);
			state.glowIntensity = Mth.lerp(k, pulse, 1.35f);
		} else if (state.surged) {
			state.glowIntensity = 1.15f;
		} else {
			state.glowIntensity = pulse;
		}
	}

	@Override
	protected AABB getBoundingBoxForCulling(SlagColossus boss, float partialTicks) {
		// Giant club fists extend past the core hitbox when raised overhead for Seismic Fist Slam.
		return super.getBoundingBoxForCulling(boss, partialTicks).inflate(1.1, 0.9, 1.1);
	}

	/**
	 * Fullbright emissive magma-veins &amp; face layer built on {@link EyesLayer}.
	 * Always glows in pitch-black caves and adds an intense flare pass when slamming or charging Overpressure.
	 */
	private static class SlagMagmaEyesLayer extends EyesLayer<SlagColossusRenderState, SlagColossusModel> {
		SlagMagmaEyesLayer(SlagColossusRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return MAGMA_GLOW;
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
				SlagColossusRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}
			float g = Mth.clamp(state.glowIntensity, 0.65f, 1.0f);
			collector.order(1).submitModel(getParentModel(), state, poseStack, MAGMA_GLOW, light,
					OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0f, g, g, g), null, state.outlineColor);

			// Extra additive flare pass during Seismic Fist Slam windup, Speed Surge, or white-hot Overpressure charge
			if (state.glowIntensity > 1.0f) {
				float extra = Mth.clamp(state.glowIntensity - 1.0f, 0.0f, 1.0f);
				float r = state.whiteHot ? 1.0f : 1.0f * extra;
				float gr = state.whiteHot ? 0.95f * extra : 0.72f * extra;
				float b = state.whiteHot ? 0.85f * extra : 0.25f * extra;
				collector.order(2).submitModel(getParentModel(), state, poseStack, MAGMA_GLOW, light,
						OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0f, r, gr, b), null, state.outlineColor);
			}
		}
	}
}
