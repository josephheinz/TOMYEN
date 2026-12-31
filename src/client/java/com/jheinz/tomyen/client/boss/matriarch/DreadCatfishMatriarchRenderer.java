package com.jheinz.tomyen.client.boss.matriarch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.matriarch.DreadCatfishMatriarch;

/**
 * Renders the {@link DreadCatfishMatriarch} with cutout alpha (for serrated teeth &amp; forked fins)
 * and an emissive {@link EyesLayer} making the dangling cyan angler lantern and glowing eyes
 * shine brightly underwater and in darkness.
 */
public class DreadCatfishMatriarchRenderer
		extends MobRenderer<DreadCatfishMatriarch, DreadCatfishMatriarchRenderState, DreadCatfishMatriarchModel> {
	private static final Identifier TEXTURE =
			MyMod.id("textures/entity/dread_catfish_matriarch/dread_catfish_matriarch.png");
	private static final RenderType GLOW =
			RenderTypes.eyes(MyMod.id("textures/entity/dread_catfish_matriarch/dread_catfish_matriarch_glow.png"));

	public DreadCatfishMatriarchRenderer(EntityRendererProvider.Context context) {
		super(context, new DreadCatfishMatriarchModel(context.bakeLayer(DreadCatfishMatriarchModel.LAYER)), 1.5f);
		addLayer(new LanternGlowLayer(this));
	}

	@Override
	public Identifier getTextureLocation(DreadCatfishMatriarchRenderState state) {
		return TEXTURE;
	}

	@Override
	public DreadCatfishMatriarchRenderState createRenderState() {
		return new DreadCatfishMatriarchRenderState();
	}

	@Override
	public void extractRenderState(DreadCatfishMatriarch boss, DreadCatfishMatriarchRenderState state, float partialTicks) {
		super.extractRenderState(boss, state, partialTicks);
		state.attackState = boss.attackState();
		state.animTimer = boss.animTimer();
		state.phase2 = boss.isPhase2();
		state.inWater = boss.isInWater();
		state.swim = boss.swim(partialTicks);
		state.tailPhase = boss.tailPhase(partialTicks);
		state.mouthOpen = boss.mouth(partialTicks);
		state.lureFlare = boss.lureFlare(partialTicks);
		state.pitch = boss.pitch(partialTicks);
		state.maelstromSpin = boss.maelstromSpin(partialTicks);
	}

	@Override
	protected @Nullable RenderType getRenderType(DreadCatfishMatriarchRenderState state, boolean bodyVisible,
			boolean forceTransparent, boolean glowing) {
		if (forceTransparent) {
			return RenderTypes.entityTranslucent(TEXTURE);
		}
		if (bodyVisible) {
			return RenderTypes.entityCutout(TEXTURE);
		}
		return glowing ? RenderTypes.outline(TEXTURE) : null;
	}

	@Override
	protected void setupRotations(DreadCatfishMatriarchRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.maelstromSpin != 0.0f && state.deathTime <= 0.0f) {
			poseStack.rotate(Axis.YP.rotationDegrees(state.maelstromSpin));
		}
		if (state.pitch != 0.0f && state.deathTime <= 0.0f) {
			poseStack.translate(0.0f, 0.55f, 0.0f);
			poseStack.rotate(Axis.XP.rotationDegrees(state.pitch));
			poseStack.translate(0.0f, -0.55f, 0.0f);
		}
	}

	@Override
	protected AABB getBoundingBoxForCulling(DreadCatfishMatriarch boss, float partialTicks) {
		// Full ~3.8-block leviathan length plus dangling lantern extends beyond the core hitbox.
		return super.getBoundingBoxForCulling(boss, partialTicks).inflate(2.2, 1.0, 2.2);
	}

	private static final class LanternGlowLayer
			extends EyesLayer<DreadCatfishMatriarchRenderState, DreadCatfishMatriarchModel> {
		LanternGlowLayer(DreadCatfishMatriarchRenderer renderer) {
			super(renderer);
		}

		@Override
		public RenderType renderType() {
			return GLOW;
		}
	}
}
