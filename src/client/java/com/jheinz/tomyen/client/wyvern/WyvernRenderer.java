package com.jheinz.tomyen.client.wyvern;

import java.util.EnumMap;
import java.util.Map;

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
import com.jheinz.tomyen.wyvern.ElementalWyvern;
import com.jheinz.tomyen.wyvern.WyvernElement;

/**
 * Renders all four {@link ElementalWyvern} variants with calm Mojang-style 128x128 textures and matching
 * emissive {@link RenderTypes#eyes} overlays (glowing eyes, amber veins / lava cracks / ice crystals / storm circuits).
 */
public class WyvernRenderer extends MobRenderer<ElementalWyvern, WyvernRenderState, WyvernModel> {
	private static final Map<WyvernElement, Identifier> TEXTURES = new EnumMap<>(WyvernElement.class);
	private static final Map<WyvernElement, RenderType> GLOW_LAYERS = new EnumMap<>(WyvernElement.class);

	static {
		for (WyvernElement element : WyvernElement.values()) {
			String base = "textures/entity/wyvern/" + element.id() + "_wyvern";
			TEXTURES.put(element, MyMod.id(base + ".png"));
			GLOW_LAYERS.put(element, RenderTypes.eyes(MyMod.id(base + "_glow.png")));
		}
	}

	public WyvernRenderer(EntityRendererProvider.Context context) {
		super(context, new WyvernModel(context.bakeLayer(WyvernModel.LAYER)), 1.15f);
		addLayer(new ElementalGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(WyvernRenderState state) {
		return TEXTURES.get(state.element);
	}

	@Override
	public WyvernRenderState createRenderState() {
		return new WyvernRenderState();
	}

	@Override
	public void extractRenderState(ElementalWyvern wyvern, WyvernRenderState state, float partialTicks) {
		super.extractRenderState(wyvern, state, partialTicks);
		state.element = wyvern.getElement();
		state.action = wyvern.getAction();
		state.animTicks = wyvern.getSmoothAnimTicks(partialTicks);
		state.hopBlend = wyvern.getHopBlend(partialTicks);

		float pulse = 0.78f + 0.14f * Mth.sin(state.ageInTicks * 0.12f);
		if (state.action == ElementalWyvern.ACTION_SPECIAL_WINDUP || state.action == ElementalWyvern.ACTION_SPECIAL_EXEC) {
			pulse = 1.0f;
		}
		state.glowIntensity = Mth.clamp(pulse, 0.0f, 1.0f);
	}

	@Override
	protected AABB getBoundingBoxForCulling(ElementalWyvern wyvern, float partialTicks) {
		return super.getBoundingBoxForCulling(wyvern, partialTicks).inflate(1.8, 1.2, 1.8);
	}

	private static class ElementalGlowLayer extends EyesLayer<WyvernRenderState, WyvernModel> {
		ElementalGlowLayer(WyvernRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW_LAYERS.get(WyvernElement.EARTH);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
				WyvernRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}
			float g = state.glowIntensity;
			RenderType type = GLOW_LAYERS.get(state.element);
			collector.order(1).submitModel(getParentModel(), state, poseStack, type, light,
					OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0f, g, g, g), null, state.outlineColor);
		}
	}
}
