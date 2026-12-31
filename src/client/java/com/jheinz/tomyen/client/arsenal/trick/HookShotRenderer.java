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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.arsenal.trick.HookShotEntity;

/**
 * Renders the Dual-Mode Hook Shooter's hook head (amber-red Yank claw or cyan Grapple harpoon)
 * with a taut metallic chain cable running back to the wielder's hand.
 */
public class HookShotRenderer extends EntityRenderer<HookShotEntity, HookShotRenderer.State> {
	private static final RenderType GLOW = RenderTypes.eyes(MyMod.id("textures/entity/light_orb.png"));

	public static class State extends EntityRenderState {
		boolean grappleMode;
	}

	public HookShotRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected boolean affectedByCulling(HookShotEntity entity) {
		return false;
	}

	@Override
	protected int getBlockLightLevel(HookShotEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(HookShotEntity hook, State state, float partialTicks) {
		super.extractRenderState(hook, state, partialTicks);
		state.grappleMode = hook.isGrappleMode();
		Player player = hook.player();
		if (player == null) {
			state.leashStates = null;
			return;
		}
		if (state.leashStates == null || state.leashStates.size() != 1) {
			state.leashStates = new ArrayList<>(1);
			state.leashStates.add(new EntityRenderState.LeashState());
		}
		EntityRenderState.LeashState chain = state.leashStates.getFirst();
		Vec3 at = hook.getPosition(partialTicks);
		BlockPos hookPos = BlockPos.containing(at);
		BlockPos handPos = BlockPos.containing(player.getEyePosition(partialTicks));
		chain.offset = Vec3.ZERO;
		chain.start = at;
		chain.end = player.getRopeHoldPosition(partialTicks);
		chain.startBlockLight = hook.level().getBrightness(LightLayer.BLOCK, hookPos);
		chain.endBlockLight = hook.level().getBrightness(LightLayer.BLOCK, handPos);
		chain.startSkyLight = hook.level().getBrightness(LightLayer.SKY, hookPos);
		chain.endSkyLight = hook.level().getBrightness(LightLayer.SKY, handPos);
		chain.slack = false;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.rotate(camera.orientation);
		int outer = state.grappleMode ? 0xC83FD4DE : 0xC8FF6633;
		int core = state.grappleMode ? 0xFFE6FFFF : 0xFFFFE5B4;
		poseStack.pushPose();
		poseStack.scale(0.85f, 0.85f, 0.85f);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, outer));
		poseStack.popPose();
		poseStack.scale(0.38f, 0.38f, 0.38f);
		collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> quad(pose, buffer, core));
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
