package com.jheinz.tomyen.client.mobs.machines;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.VendingMimic;

/**
 * Renders the Vending Mimic using explicit {@link RenderTypes#entityCutout} (preserving transparent tooth cutouts)
 * and a dual emissive glow layer:
 * <ul>
 *   <li>Glowing glass snack window (always illuminated like a real retro vending machine).</li>
 *   <li>Glowing crimson interior mimic eyes (visible once the jaw opens).</li>
 * </ul>
 */
public class VendingMimicRenderer extends MobRenderer<VendingMimic, VendingMimicRenderer.State, VendingMimicModel> {
	private static final Identifier TEXTURE = MyMod.id("textures/entity/machines/vending_mimic.png");
	private static final RenderType WINDOW_GLOW = RenderTypes.eyes(MyMod.id("textures/entity/machines/vending_mimic_window.png"));
	private static final RenderType EYES_GLOW = RenderTypes.eyes(MyMod.id("textures/entity/machines/vending_mimic_eyes.png"));

	public static class State extends LivingEntityRenderState {
		public float openAmount;
		public boolean rumbling;
		public boolean hostile;
		public int biteTicks;
	}

	public VendingMimicRenderer(EntityRendererProvider.Context context) {
		super(context, new VendingMimicModel(context.bakeLayer(VendingMimicModel.LAYER)), 0.6f);
		addLayer(new MimicGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}

	@Override
	protected @Nullable RenderType getRenderType(State state, boolean bodyVisible, boolean forceTransparent, boolean glowing) {
		if (forceTransparent) {
			return RenderTypes.entityTranslucent(TEXTURE);
		}
		if (bodyVisible) {
			return RenderTypes.entityCutout(TEXTURE);
		}
		return glowing ? RenderTypes.outline(TEXTURE) : null;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(VendingMimic mimic, State state, float partialTicks) {
		super.extractRenderState(mimic, state, partialTicks);
		state.openAmount = mimic.openAmount(partialTicks);
		state.rumbling = mimic.isRumbling();
		state.hostile = mimic.isHostileState();
		state.biteTicks = mimic.biteTicks();
	}

	private static class MimicGlowLayer extends RenderLayer<State, VendingMimicModel> {
		MimicGlowLayer(VendingMimicRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}
			collector.order(1).submitModel(getParentModel(), state, poseStack, WINDOW_GLOW, light,
					OverlayTexture.NO_OVERLAY, ARGB.white(1.0f), null, state.outlineColor);
			if (state.openAmount > 0.08f) {
				collector.order(1).submitModel(getParentModel(), state, poseStack, EYES_GLOW, light,
						OverlayTexture.NO_OVERLAY, ARGB.white(1.0f), null, state.outlineColor);
			}
		}
	}
}
