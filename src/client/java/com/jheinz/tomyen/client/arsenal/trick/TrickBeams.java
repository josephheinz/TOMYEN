package com.jheinz.tomyen.client.arsenal.trick;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Vector3f;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.arsenal.trick.TrickWeapons;
import com.jheinz.tomyen.client.BeamRibbon;

/** Renders glowing world-space trick weapon beams (golden Coin-Toss ricochets, hook pulls, void tethers). */
public final class TrickBeams {
	private record Beam(Vec3 from, Vec3 to, float r, float g, float b, float width, long startMs, long durationMs) {
	}

	private static final List<Beam> BEAMS = new ArrayList<>();

	private TrickBeams() {
	}

	public static void receive(TrickWeapons.TrickBeamPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 from = payload.from();
		// Snap first-person origin to weapon muzzle only if beam starts very close to the local player's eyes
		if (mc.player != null && payload.shooterId() == mc.player.getId()
				&& mc.options.getCameraType().isFirstPerson()
				&& from.distanceToSqr(mc.player.getEyePosition()) < 2.25) {
			Vec3 look = mc.player.getViewVector(1.0f);
			float side = mc.player.getMainArm() == HumanoidArm.RIGHT ? 1.0f : -1.0f;
			Vec3 right = new Vec3(-look.z, 0.0, look.x);
			if (right.lengthSqr() > 1.0e-5) {
				right = right.normalize().scale(side);
			}
			from = mc.player.getEyePosition().add(look.scale(0.65)).add(right.scale(0.24)).add(0.0, -0.18, 0.0);
		}
		int rgb = payload.rgbColor();
		float r = ((rgb >> 16) & 0xFF) / 255.0f;
		float g = ((rgb >> 8) & 0xFF) / 255.0f;
		float b = (rgb & 0xFF) / 255.0f;
		BEAMS.add(new Beam(from, payload.to(), r, g, b, Math.max(0.02f, payload.width()), Util.getMillis(), Math.max(80, payload.durationMs())));
	}

	public static void submit(LevelRenderContext context) {
		if (BEAMS.isEmpty()) {
			return;
		}
		long now = Util.getMillis();
		Vec3 camera = context.levelState().cameraRenderState.pos;
		for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
			Beam beam = it.next();
			float age = (now - beam.startMs) / (float) beam.durationMs;
			if (age >= 1.0f) {
				it.remove();
				continue;
			}
			float fade = (1.0f - age) * (1.0f - age);
			Vector3f a = beam.from.subtract(camera).toVector3f();
			Vector3f b = beam.to.subtract(camera).toVector3f();
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, buffer) -> {
				BeamRibbon.draw(pose, buffer, a, b, beam.width * (2.6f + age), beam.r, beam.g, beam.b, 0.45f * fade);
				BeamRibbon.draw(pose, buffer, a, b, beam.width * 0.75f, 1.0f, 1.0f, 0.92f, 0.95f * fade);
			});
		}
	}
}
