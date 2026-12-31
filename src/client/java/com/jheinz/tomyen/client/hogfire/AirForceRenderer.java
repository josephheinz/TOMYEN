package com.jheinz.tomyen.client.hogfire;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.hogfire.AirForceCraft;
import com.jheinz.tomyen.hogfire.AirForceRole;
import com.jheinz.tomyen.minigun.MinigunState;

/**
 * Renders every Hogfire Air Force aircraft using its role-specific sculpted model, 128x128 Jappa texture, full-bright
 * emissive glow pass (goggles, nozzles, flames, muzzle flashes), and pitched/banked flight attitude.
 */
public class AirForceRenderer extends MobRenderer<AirForceCraft, AirForceRenderState, AirForceModel> {
	private static final Map<AirForceRole, Identifier> BASE_TEXTURES = Map.of(
			AirForceRole.COW_BOMBER, MyMod.id("textures/entity/hogfire/cow_bomber.png"),
			AirForceRole.CHICKEN_INTERCEPTOR, MyMod.id("textures/entity/hogfire/chicken_interceptor.png"),
			AirForceRole.HORSE_GUNSHIP, MyMod.id("textures/entity/hogfire/horse_gunship.png"),
			AirForceRole.WOOL_FIGHTER, MyMod.id("textures/entity/hogfire/wool_fighter.png"));

	private static final Map<AirForceRole, Identifier> GLOW_TEXTURES = Map.of(
			AirForceRole.COW_BOMBER, MyMod.id("textures/entity/hogfire/cow_bomber_glow.png"),
			AirForceRole.CHICKEN_INTERCEPTOR, MyMod.id("textures/entity/hogfire/chicken_interceptor_glow.png"),
			AirForceRole.HORSE_GUNSHIP, MyMod.id("textures/entity/hogfire/horse_gunship_glow.png"),
			AirForceRole.WOOL_FIGHTER, MyMod.id("textures/entity/hogfire/wool_fighter_glow.png"));

	private final Map<AirForceRole, AirForceModel> models = new EnumMap<>(AirForceRole.class);

	public AirForceRenderer(EntityRendererProvider.Context context) {
		super(context, new AirForceModel(context.bakeLayer(AirForceModel.COW_LAYER)), 0.85f);
		models.put(AirForceRole.COW_BOMBER, getModel());
		models.put(AirForceRole.CHICKEN_INTERCEPTOR, new AirForceModel(context.bakeLayer(AirForceModel.CHICKEN_LAYER)));
		models.put(AirForceRole.HORSE_GUNSHIP, new AirForceModel(context.bakeLayer(AirForceModel.HORSE_LAYER)));
		models.put(AirForceRole.WOOL_FIGHTER, new AirForceModel(context.bakeLayer(AirForceModel.WOOL_LAYER)));
		addLayer(new GlowLayer(this));
	}

	@Override
	public AirForceRenderState createRenderState() {
		return new AirForceRenderState();
	}

	@Override
	public void extractRenderState(AirForceCraft craft, AirForceRenderState state, float partialTicks) {
		super.extractRenderState(craft, state, partialTicks);
		state.role = craft.role();
		state.gear = craft.gear();
		state.flying = craft.pilot() != null;
		state.pitch = state.flying ? Mth.lerp(partialTicks, craft.xRotO, craft.getXRot()) : 0.0f;
		state.bank = craft.bank(partialTicks);
		state.engineRunning = craft.engineRunning();
		state.afterburner = craft.afterburner();
		state.throttle = craft.throttle();
		state.gunMount = craft.hasGunMount();

		MinigunState gun = craft.gunState();
		state.gunSpin = gun.spin();
		state.firing = gun.firing();
		state.barrelAngle = craft.barrelAngle(partialTicks);

		if (state.role == AirForceRole.COW_BOMBER && craft.weaponCooldown() > 0) {
			float frac = (float) craft.weaponCooldown() / craft.weaponMaxCooldown();
			state.bombBayOpen = Mth.clamp(frac * 1.4f, 0.0f, 1.0f);
		} else {
			state.bombBayOpen = 0.0f;
		}

		if (state.flying) {
			state.xRot = 0.0f;
			state.yRot = 0.0f;
		}
	}

	@Override
	public void submit(AirForceRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		model = models.getOrDefault(state.role, models.get(AirForceRole.COW_BOMBER));
		super.submit(state, poseStack, collector, camera);
	}

	@Override
	public Identifier getTextureLocation(AirForceRenderState state) {
		return BASE_TEXTURES.getOrDefault(state.role, BASE_TEXTURES.get(AirForceRole.COW_BOMBER));
	}

	@Override
	protected void setupRotations(AirForceRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.pitch != 0.0f || state.bank != 0.0f) {
			float centre = (float) state.role.bodyCentre;
			poseStack.translate(0.0f, centre, 0.0f);
			poseStack.rotate(Axis.XP.rotationDegrees(-state.pitch));
			poseStack.rotate(Axis.ZP.rotationDegrees(-state.bank));
			poseStack.translate(0.0f, -centre, 0.0f);
		}
	}

	/** Full-bright emissive pass for goggles, glowing thruster nozzles, afterburner flames, and muzzle flashes. */
	private static class GlowLayer extends RenderLayer<AirForceRenderState, AirForceModel> {
		GlowLayer(RenderLayerParent<AirForceRenderState, AirForceModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AirForceRenderState state, float yRot, float xRot) {
			Identifier glowTex = GLOW_TEXTURES.get(state.role);
			if (glowTex == null) {
				return;
			}
			collector.submitModel(getParentModel(), state, poseStack, RenderTypes.eyes(glowTex), light, OverlayTexture.NO_OVERLAY, 0);
		}
	}
}
