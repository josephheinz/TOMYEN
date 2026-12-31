package com.jheinz.tomyen.client.fusion.ranged;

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

import com.jheinz.tomyen.client.BeamRibbon;
import com.jheinz.tomyen.fusion.ranged.RangedFusions;

/** Radiant angelic-gold piercing hitscan beams fired by the Holy Ray. */
public final class HolyRayBeams {
	private static final long LIFETIME_MILLIS = 420;

	private record Beam(Vec3 from, Vec3 to, boolean smoteEvil, long startMillis) {
	}

	private static final List<Beam> BEAMS = new ArrayList<>();

	private HolyRayBeams() {
	}

	public static void receive(RangedFusions.HolyRayBeamPayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		Vec3 from = payload.from();
		if (minecraft.player != null && payload.shooterId() == minecraft.player.getId()
				&& minecraft.options.getCameraType().isFirstPerson()) {
			Vec3 look = minecraft.player.getViewVector(1.0f);
			float side = minecraft.player.getMainArm() == HumanoidArm.RIGHT ? 1.0f : -1.0f;
			Vec3 right = new Vec3(-look.z, 0.0, look.x);
			right = right.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : right.normalize().scale(side);
			from = minecraft.player.getEyePosition().add(look.scale(0.85)).add(right.scale(0.22)).add(0.0, -0.20, 0.0);
		}
		BEAMS.add(new Beam(from, payload.to(), payload.smoteEvil(), Util.getMillis()));
	}

	public static void submit(LevelRenderContext context) {
		if (BEAMS.isEmpty()) {
			return;
		}
		long now = Util.getMillis();
		Vec3 camera = context.levelState().cameraRenderState.pos;
		for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
			Beam beam = it.next();
			float age = (now - beam.startMillis) / (float) LIFETIME_MILLIS;
			if (age >= 1.0f) {
				it.remove();
				continue;
			}
			float fade = (1.0f - age) * (1.0f - age);
			float boost = beam.smoteEvil ? 1.4f : 1.0f;
			Vector3f a = beam.from.subtract(camera).toVector3f();
			Vector3f b = beam.to.subtract(camera).toVector3f();
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, buffer) -> {
				// Outer radiant angelic gold halo
				BeamRibbon.draw(pose, buffer, a, b, 0.28f * boost * (1.0f + age * 0.7f), 1.0f, 0.82f, 0.30f, 0.48f * fade);
				// Mid warm golden beam
				BeamRibbon.draw(pose, buffer, a, b, 0.14f * boost * (1.0f + age * 0.3f), 1.0f, 0.92f, 0.58f, 0.72f * fade);
				// Blinding white-gold holy core
				BeamRibbon.draw(pose, buffer, a, b, 0.055f * boost, 1.0f, 1.0f, 0.94f, 0.98f * fade);
			});
		}
	}
}
