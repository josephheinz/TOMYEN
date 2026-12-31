package com.jheinz.tomyen.client.mobs.machines;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.mobs.machines.VendingMimic;

/**
 * Renders the Vending Mimic with two {@link EyesLayer} passes:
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
		addLayer(new WindowGlowLayer(this));
		addLayer(new MimicEyesLayer(this));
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
	public void extractRenderState(VendingMimic mimic, State state, float partialTicks) {
		super.extractRenderState(mimic, state, partialTicks);
		state.openAmount = mimic.openAmount(partialTicks);
		state.rumbling = mimic.isRumbling();
		state.hostile = mimic.isHostileState();
		state.biteTicks = mimic.biteTicks();
	}

	private static class WindowGlowLayer extends EyesLayer<State, VendingMimicModel> {
		WindowGlowLayer(VendingMimicRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return WINDOW_GLOW;
		}
	}

	private static class MimicEyesLayer extends EyesLayer<State, VendingMimicModel> {
		MimicEyesLayer(VendingMimicRenderer renderer) {
			super(renderer);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if (state.openAmount > 0.08f) {
				super.submit(poseStack, collector, light, state, yRot, xRot);
			}
		}

		@Override
		public RenderType renderType() {
			return EYES_GLOW;
		}
	}
}
