package com.jheinz.tomyen.neuralink;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Synaptic Grapple: channels a crackling cyan hard-light tether onto a solid block or living entity/boss up to
 * {@value #RANGE}m away, reeling the player smoothly toward the anchor with upward lift and fall-damage cushioning
 * on release.
 */
public final class NeuralTether implements NeuralCore.Ability {
	public static final double RANGE = 26.0;
	private static final double MAX_BREAK_DIST = 34.0;
	private static final DustParticleOptions TETHER_DUST = new DustParticleOptions(NeuralinkModule.NEURAL_TETHER.color(), 0.9f);
	private static final DustParticleOptions CORE_DUST = new DustParticleOptions(0xD8FAFF, 0.6f);

	private static final Map<UUID, Vec3> BLOCK_ANCHORS = new HashMap<>();

	@Override
	public boolean start(ServerPlayer player, NeuralCore.State state) {
		ServerLevel level = (ServerLevel) player.level();
		Entity entityTarget = NeuralTargets.lookedAt(player, RANGE, e -> e instanceof LivingEntity && e != player);
		Vec3 anchor;
		if (entityTarget != null) {
			state.targetId = entityTarget.getId();
			BLOCK_ANCHORS.remove(player.getUUID());
			anchor = entityTarget.getBoundingBox().getCenter();
		} else {
			Vec3 eye = player.getEyePosition();
			Vec3 end = eye.add(player.getViewVector(1.0f).scale(RANGE));
			BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() != HitResult.Type.BLOCK) {
				return false;
			}
			state.targetId = -1;
			anchor = hit.getLocation();
			BLOCK_ANCHORS.put(player.getUUID(), anchor);
		}

		player.stopRiding();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, anchor.x, anchor.y, anchor.z, 14, 0.2, 0.2, 0.2, 0.2);
		level.sendParticles(TETHER_DUST, anchor.x, anchor.y, anchor.z, 10, 0.18, 0.18, 0.18, 0.02);
		level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.7f, 1.65f);
		level.playSound(null, anchor.x, anchor.y, anchor.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.85f);
		return true;
	}

	@Override
	public boolean channel(ServerPlayer player, NeuralCore.State state) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 anchor;
		if (state.targetId >= 0) {
			Entity target = level.getEntity(state.targetId);
			if (target == null || !target.isAlive() || target.isRemoved()) {
				return false;
			}
			anchor = target.getBoundingBox().getCenter();
		} else {
			anchor = BLOCK_ANCHORS.get(player.getUUID());
			if (anchor == null) {
				return false;
			}
		}

		Vec3 from = player.position().add(0.0, player.getBbHeight() * 0.55, 0.0);
		Vec3 toAnchor = anchor.subtract(from);
		double dist = toAnchor.length();
		if (dist > MAX_BREAK_DIST) {
			return false;
		}

		if (dist > 1.8) {
			Vec3 dir = toAnchor.scale(1.0 / dist);
			double targetSpeed = Math.min(1.18, 0.52 + dist * 0.045);
			Vec3 desired = dir.scale(targetSpeed).add(0.0, 0.09, 0.0);
			Vec3 blended = player.getDeltaMovement().lerp(desired, 0.42);
			player.setDeltaMovement(blended);
		} else {
			// Hover-cushion cleanly right near the anchor
			Vec3 slowed = player.getDeltaMovement().scale(0.65);
			player.setDeltaMovement(slowed.x, Math.max(0.05, slowed.y), slowed.z);
		}
		player.resetFallDistance();
		player.syncVelocity = true;

		// Crackling cyan hard-light beam particle stream between player and anchor
		int steps = Math.max(4, Math.min(36, (int) (dist * 1.6)));
		for (int i = 1; i <= steps; i++) {
			double t = i / (double) (steps + 1);
			Vec3 p = from.lerp(anchor, t);
			level.sendParticles(i % 3 == 0 ? CORE_DUST : TETHER_DUST, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
			if (i % 5 == (player.tickCount % 5)) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.06, 0.06, 0.06, 0.02);
			}
		}

		// Periodic electric zip cue while reeling
		if (player.tickCount % 6 == 0) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 0.35f, 1.8f);
		}
		return true;
	}

	@Override
	public void stop(ServerPlayer player, NeuralCore.State state, boolean interrupted) {
		BLOCK_ANCHORS.remove(player.getUUID());
		state.cooldowns[NeuralinkModule.NEURAL_TETHER.ordinal()] = NeuralinkModule.NEURAL_TETHER.cooldownTicks();
		player.resetFallDistance();
		if (!player.onGround()) {
			// Brief fall-damage cushioning on airborne release
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 45, 0, false, false, true));
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.65f, 1.5f);
	}
}
