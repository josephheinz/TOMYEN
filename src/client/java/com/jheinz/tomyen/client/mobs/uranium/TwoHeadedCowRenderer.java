package com.jheinz.tomyen.client.mobs.uranium;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.uranium.TwoHeadedCow;

/**
 * Renders the {@link TwoHeadedCow} with an emissive {@link EyesLayer} illuminating its glowing toxic-lime eyes,
 * radioactive hide blotches, and faintly glowing green udder.
 */
public class TwoHeadedCowRenderer extends MobRenderer<TwoHeadedCow, TwoHeadedCowRenderState, TwoHeadedCowModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/uranium/two_headed_cow.png");
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/uranium/two_headed_cow_glow.png"));

	public TwoHeadedCowRenderer(EntityRendererProvider.Context context) {
		super(context, new TwoHeadedCowModel(context.bakeLayer(TwoHeadedCowModel.LAYER)), 0.7f);
		addLayer(new CowGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(TwoHeadedCowRenderState state) {
		return TEXTURE;
	}

	@Override
	public TwoHeadedCowRenderState createRenderState() {
		return new TwoHeadedCowRenderState();
	}

	@Override
	public void extractRenderState(TwoHeadedCow entity, TwoHeadedCowRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.milkReady = entity.isMilkReady();
	}

	@Override
	protected void scale(TwoHeadedCowRenderState state, PoseStack poseStack) {
		float scale = state.ageScale;
		poseStack.scale(scale, scale, scale);
	}

	private static class CowGlowLayer extends EyesLayer<TwoHeadedCowRenderState, TwoHeadedCowModel> {
		CowGlowLayer(TwoHeadedCowRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
