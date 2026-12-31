package com.jheinz.tomyen.client.isle;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.isle.Revenant;
import com.jheinz.tomyen.isle.shade.Shade;

/**
 * Shared MC 26.3 multi-pass volumetric Ghost Shader utilities for BOTH Isle Revenants and Isle Shades!
 *
 * <p>Combines:
 * <ol>
 *   <li>Smoky dark-teal spectral core tint with animated vertical sine-wave shimmer alpha;</li>
 *   <li>Inflated ({@code 1.045x}) scrolling additive cyan-aqua Fresnel-rim aura ({@link RenderTypes#energySwirl});</li>
 *   <li>Rising translucent vertical spectral shimmer veil ({@link RenderTypes#breezeWind});</li>
 *   <li>Crisp full-bright glowing cyan eyes &amp; subtle rising soul-rim particles!</li>
 * </ol>
 */
public final class IsleGhostShader {
	public static final Identifier GHOST_SHIMMER_TEXTURE = MyMod.id("textures/entity/isle/ghost_shimmer.png");
	public static final Identifier GHOST_RIM_TEXTURE = MyMod.id("textures/entity/isle/ghost_rim.png");
	public static final float RIM_INFLATE_SCALE = 1.045f;
	public static final float SHIMMER_INFLATE_SCALE = 1.02f;

	private static final DustParticleOptions CYAN_RIM_MOTE = new DustParticleOptions(0x5EF6FF, 0.72f);
	private static final DustParticleOptions AQUA_RIM_MOTE = new DustParticleOptions(0x28C4D8, 0.58f);

	private IsleGhostShader() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IsleGhostShader::tickRimParticles);
	}

	/** Vertical sine-wave spectral shimmer multiplier in roughly {@code [0.82, 1.08]}. */
	public static float spectralShimmer(float ageInTicks, int entitySeed) {
		float phase = entitySeed * 1.37f;
		float wave1 = Mth.sin(ageInTicks * 0.16f + phase);
		float wave2 = Mth.cos(ageInTicks * 0.07f + phase * 0.5f);
		return 0.94f + 0.10f * wave1 + 0.04f * wave2;
	}

	/** Pulsing rim intensity in {@code [0.76, 1.0]} for the bright cyan-aqua Fresnel rim shell. */
	public static float rimPulse(float ageInTicks, int entitySeed) {
		return 0.88f + 0.12f * Mth.sin(ageInTicks * 0.13f + entitySeed * 0.91f);
	}

	/** Scrolling additive cyan-aqua Fresnel rim render type (100% OIT-safe in MC 26.3). */
	public static RenderType rimRenderType(float ageInTicks, int entitySeed) {
		float phase = (entitySeed * 0.173f) % 1.0f;
		float u = (ageInTicks * 0.0045f + phase) % 1.0f;
		// Negative V scroll makes the spectral wisps rise smoothly upward!
		float v = (1.0f - ((ageInTicks * 0.013f + phase) % 1.0f)) % 1.0f;
		return RenderTypes.energySwirl(GHOST_RIM_TEXTURE, u, v);
	}

	/** Scrolling translucent vertical spectral shimmer veil render type (100% OIT-safe in MC 26.3). */
	public static RenderType shimmerRenderType(float ageInTicks, int entitySeed) {
		float phase = (entitySeed * 0.291f) % 1.0f;
		float u = (ageInTicks * 0.0025f + phase) % 1.0f;
		float v = (1.0f - ((ageInTicks * 0.018f + phase) % 1.0f)) % 1.0f;
		return RenderTypes.breezeWind(GHOST_SHIMMER_TEXTURE, u, v);
	}

	/** Packs a cyan-aqua rim tint scaled by {@code strength} (for additive {@code energySwirl}). */
	public static int packRimTint(float r, float g, float b, float strength) {
		float s = Mth.clamp(strength, 0.0f, 1.0f);
		return ARGB.colorFromFloat(1.0f, Mth.clamp(r * s, 0.0f, 1.0f),
				Mth.clamp(g * s, 0.0f, 1.0f), Mth.clamp(b * s, 0.0f, 1.0f));
	}

	/** Packs a translucent vertical shimmer veil tint. */
	public static int packShimmerTint(float r, float g, float b, float alpha) {
		return ARGB.colorFromFloat(Mth.clamp(alpha, 0.0f, 1.0f),
				Mth.clamp(r, 0.0f, 1.0f), Mth.clamp(g, 0.0f, 1.0f), Mth.clamp(b, 0.0f, 1.0f));
	}

	/** Spawns subtle rising cyan-aqua soul-rim motes along nearby Revenants &amp; Shades. */
	private static void tickRimParticles(Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		LocalPlayer player = minecraft.player;
		if (level == null || player == null || minecraft.isPaused()) {
			return;
		}
		RandomSource rng = level.getRandom();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof Revenant) && !(entity instanceof Shade)) {
				continue;
			}
			if (entity.isInvisible() || entity.distanceToSqr(player) > 784.0) {
				continue;
			}
			// 1 gentle rim mote roughly every 3 ticks per ghost entity
			if (rng.nextInt(3) != 0) {
				continue;
			}
			double radius = Math.max(0.28, entity.getBbWidth() * 0.58);
			double angle = rng.nextDouble() * Math.PI * 2.0;
			double px = entity.getX() + Math.cos(angle) * radius;
			double py = entity.getY() + 0.15 + rng.nextDouble() * Math.max(0.6, entity.getBbHeight() * 0.88);
			double pz = entity.getZ() + Math.sin(angle) * radius;
			if (rng.nextInt(5) == 0) {
				level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 0.0, 0.028, 0.0);
			} else {
				level.addParticle(rng.nextBoolean() ? CYAN_RIM_MOTE : AQUA_RIM_MOTE,
						px, py, pz, 0.0, 0.022 + rng.nextDouble() * 0.015, 0.0);
			}
		}
	}
}
