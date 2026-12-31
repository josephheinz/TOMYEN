package com.jheinz.tomyen.client.mobs.machines;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.RustCrawler;

/**
 * Renders the Rust Crawler with its glowing amber optic eye ({@link EyesLayer}) and any stolen item clamped between
 * its front mandibles.
 */
public class RustCrawlerRenderer extends MobRenderer<RustCrawler, RustCrawlerRenderer.State, RustCrawlerModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/machines/rust_crawler.png");
	private static final RenderType EYES = RenderTypes.eyes(MyMod.id("textures/entity/machines/rust_crawler_eyes.png"));

	public static class State extends LivingEntityRenderState {
		public final ItemStackRenderState carried = new ItemStackRenderState();
		public boolean carrying;
	}

	public RustCrawlerRenderer(EntityRendererProvider.Context context) {
		super(context, new RustCrawlerModel(context.bakeLayer(RustCrawlerModel.LAYER)), 0.55f);
		addLayer(new CrawlerEyesLayer(this));
		addLayer(new CarriedItemLayer(this));
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RustCrawler crawler, State state, float partialTicks) {
		super.extractRenderState(crawler, state, partialTicks);
		state.carrying = !crawler.carried().isEmpty();
		itemModelResolver.updateForLiving(state.carried, crawler.carried(), ItemDisplayContext.GROUND, crawler);
	}

	private static class CrawlerEyesLayer extends EyesLayer<State, RustCrawlerModel> {
		CrawlerEyesLayer(RustCrawlerRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return EYES;
		}
	}

	private static class CarriedItemLayer extends RenderLayer<State, RustCrawlerModel> {
		CarriedItemLayer(RustCrawlerRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if (state.carried.isEmpty()) {
				return;
			}
			poseStack.pushPose();
			// Position right between the front mandibles
			poseStack.translate(0.0f, 1.32f, -0.68f);
			poseStack.rotateDegrees(Axis.XP, 90.0f);
			poseStack.rotateDegrees(Axis.ZP, 180.0f);
			poseStack.scale(0.85f, 0.85f, 0.85f);
			state.carried.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			poseStack.popPose();
		}
	}
}
