package com.jheinz.tomyen.client.boss.overlord;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.overlord.SkullcraneOverlord;

/**
 * Renders the {@link SkullcraneOverlord} with an additive {@link EyesLayer} illuminating its crimson cybernetic
 * right optic eye, rotating amber roof warning beacon, and reactor indicator lights at full brightness in the dark.
 */
public class SkullcraneOverlordRenderer
		extends MobRenderer<SkullcraneOverlord, SkullcraneOverlordRenderState, SkullcraneOverlordModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/overlord/skullcrane_overlord.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/overlord/skullcrane_overlord_glow.png"));

	public SkullcraneOverlordRenderer(EntityRendererProvider.Context context) {
		super(context, new SkullcraneOverlordModel(context.bakeLayer(SkullcraneOverlordModel.LAYER)), 1.35f);
		addLayer(new OverlordEyesLayer(this));
	}

	@Override
	public Identifier getTextureLocation(SkullcraneOverlordRenderState state) {
		return TEXTURE;
	}

	@Override
	public SkullcraneOverlordRenderState createRenderState() {
		return new SkullcraneOverlordRenderState();
	}

	@Override
	public void extractRenderState(SkullcraneOverlord entity, SkullcraneOverlordRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.attackState = entity.attackState();
		state.animTimer = entity.animTimer();
		state.animProgress = entity.animProgress(partialTicks);
		state.phaseTwo = entity.isPhaseTwo();
		state.treadScroll = entity.treadScroll(partialTicks);
	}

	@Override
	protected AABB getBoundingBoxForCulling(SkullcraneOverlord entity, float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.5, 1.0, 1.5);
	}

	private static class OverlordEyesLayer extends EyesLayer<SkullcraneOverlordRenderState, SkullcraneOverlordModel> {
		OverlordEyesLayer(SkullcraneOverlordRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
