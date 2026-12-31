package com.jheinz.tomyen.client.arsenal.trick;

import java.util.ArrayList;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.arsenal.trick.GravityOrbEntity;

/** Renders the pulsing Voidsteel Gravity Orb tethered back to its wielder's flail handle. */
public class GravityOrbRenderer extends EntityRenderer<GravityOrbEntity, GravityOrbRenderer.State> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/light_orb.png"));

	public static class State extends EntityRenderState {
		boolean anchored;
	}

	public GravityOrbRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected boolean affectedByCulling(GravityOrbEntity entity) {
		return false;
	}

	@Override
	protected int getBlockLightLevel(GravityOrbEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(GravityOrbEntity orb, State state, float partialTicks) {
		super.extractRenderState(orb, state, partialTicks);
		state.anchored = orb.isAnchored();
		Player player = orb.player();
		if (player == null) {
			state.leashStates = null;
			return;
		}
		if (state.leashStates == null || state.leashStates.size() != 1) {
			state.leashStates = new ArrayList<>(1);
			state.leashStates.add(new EntityRenderState.LeashState());
		}
		EntityRenderState.LeashState tether = state.leashStates.getFirst();
		Vec3 at = orb.getPosition(partialTicks);
		BlockPos orbPos = BlockPos.containing(at);
		BlockPos handPos = BlockPos.containing(player.getEyePosition(partialTicks));
		tether.offset = Vec3.ZERO;
		tether.start = at;
		tether.end = player.getRopeHoldPosition(partialTicks);
		tether.startBlockLight = orb.level().getBrightness(LightLayer.BLOCK, orbPos);
		tether.endBlockLight = orb.level().getBrightness(LightLayer.BLOCK, handPos);
		tether.startSkyLight = orb.level().getBrightness(LightLayer.SKY, orbPos);
		tether.endSkyLight = orb.level().getBrightness(LightLayer.SKY, handPos);
		tether.slack = true;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.rotate(camera.orientation);
		float pulse = (state.anchored ? 1.25f : 0.95f) + 0.16f * Mth.sin(state.ageInTicks * 0.45f);
		poseStack.pushPose();
		poseStack.scale(1.5f * pulse, 1.5f * pulse, 1.5f * pulse);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xA88E30E6));
		poseStack.popPose();
		poseStack.scale(0.62f * pulse, 0.62f * pulse, 0.62f * pulse);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, 0xFFF3CCFF));
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color) {
		v(buffer, pose, -0.5f, -0.5f, 0, 1, color);
		v(buffer, pose, 0.5f, -0.5f, 1, 1, color);
		v(buffer, pose, 0.5f, 0.5f, 1, 0, color);
		v(buffer, pose, -0.5f, 0.5f, 0, 0, color);
	}

	private static void v(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, int u, int v, int color) {
		buffer.addVertex(pose, x, y, 0.0f).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}
}
