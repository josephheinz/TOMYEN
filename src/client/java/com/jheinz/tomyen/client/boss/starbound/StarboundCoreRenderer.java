package com.jheinz.tomyen.client.boss.starbound;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.starbound.StarboundCore;

/**
 * Renders the Starbound Core with its 128x128 obsidian/gold/asteroid diffuse atlas and an {@link EyesLayer}
 * emissive pass making the inner Starlight Core, obsidian shell cracks, and violet gyro-ring runes glow brightly.
 */
public class StarboundCoreRenderer extends MobRenderer<StarboundCore, StarboundCoreRenderState, StarboundCoreModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/starbound_core/starbound_core.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/starbound_core/starbound_core_glow.png"));

	public StarboundCoreRenderer(EntityRendererProvider.Context context) {
		super(context, new StarboundCoreModel(context.bakeLayer(StarboundCoreModel.LAYER)), 1.15f);
		addLayer(new StarboundGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(StarboundCoreRenderState state) {
		return TEXTURE;
	}

	@Override
	public StarboundCoreRenderState createRenderState() {
		return new StarboundCoreRenderState();
	}

	@Override
	public void extractRenderState(StarboundCore entity, StarboundCoreRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.bossState = entity.bossState();
		state.phase2 = entity.isPhase2();
		state.exposed = entity.exposedAmount(partialTicks);
		state.charge = entity.chargeAmount(partialTicks);
		state.volley = entity.volleyAmount(partialTicks);
		state.gravity = entity.gravityAmount(partialTicks);
		state.gyroAngleInner = entity.gyroAngleInner(partialTicks);
		state.gyroAngleOuter = entity.gyroAngleOuter(partialTicks);
	}

	@Override
	protected AABB getBoundingBoxForCulling(StarboundCore entity, float partialTicks) {
		// Orbiting asteroid shards and outer gyroscopic ring extend past the core hitbox.
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(2.4, 1.8, 2.4);
	}

	private static class StarboundGlowLayer extends EyesLayer<StarboundCoreRenderState, StarboundCoreModel> {
		StarboundGlowLayer(StarboundCoreRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
