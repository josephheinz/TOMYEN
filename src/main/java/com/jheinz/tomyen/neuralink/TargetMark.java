package com.jheinz.tomyen.neuralink;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * Weakpoint Lock: raycasts up to {@value #RANGE}m to lock onto a mob or boss for 8 seconds.
 * The next {@value #MAX_CHARGES} hits (gunshots, arrows, or melee/heavy strikes) deal +35% bonus damage.
 * If the marker has {@link NeuralinkModule#HIVE_MIND} active, nearby allies also trigger the weakpoint bonus!
 */
public final class TargetMark implements NeuralCore.Ability {
	public static final double RANGE = 48.0;
	private static final int DURATION_TICKS = 160;
	private static final int MAX_CHARGES = 4;
	private static final float DAMAGE_MULTIPLIER = 1.35f;
	private static final DustParticleOptions MARK_DUST = new DustParticleOptions(NeuralinkModule.TARGET_MARK.color(), 1.25f);
	private static final DustParticleOptions WHITE_SPARK = new DustParticleOptions(0xFFF5F7, 0.9f);

	private record Mark(UUID markerUuid, ResourceKey<Level> dimension, int charges, long expiresAt, boolean hiveShared) {
	}

	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	@Override
	public boolean start(ServerPlayer player, NeuralCore.State state) {
		Entity looked = NeuralTargets.lookedAt(player, RANGE, entity -> entity instanceof LivingEntity && entity != player);
		if (!(looked instanceof LivingEntity target)) {
			return false;
		}
		ServerLevel level = (ServerLevel) player.level();
		boolean hiveShared = NeuralinkItem.isActive(player, NeuralinkModule.HIVE_MIND);
		MARKS.put(target.getUUID(), new Mark(player.getUUID(), level.dimension(), MAX_CHARGES, level.getGameTime() + DURATION_TICKS, hiveShared));
		target.addEffect(new MobEffectInstance(MobEffects.GLOWING, DURATION_TICKS, 0, false, false, true));

		// Crimson targeting ring around the locked target
		double radius = Math.max(0.6, target.getBbWidth() * 0.75);
		double midY = target.getY(0.55);
		for (int i = 0; i < 16; i++) {
			double angle = (Math.PI * 2.0 * i) / 16.0;
			level.sendParticles(MARK_DUST,
					target.getX() + Math.cos(angle) * radius, midY, target.getZ() + Math.sin(angle) * radius,
					1, 0.0, 0.04, 0.0, 0.0);
		}
		level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY(), target.getZ(), 10, 0.25, 0.25, 0.25, 0.15);
		level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.85f);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.6f);
		player.sendOverlayMessage(Component.translatable("neuralink.tomyen.target_mark.locked", target.getDisplayName())
				.withColor(NeuralinkModule.TARGET_MARK.color()));
		return true;
	}

	/** Called from {@link com.jheinz.tomyen.mixin.LivingEntityNeuralinkMixin} to amplify hits on marked targets. */
	public static float applyBonusDamage(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (damage <= 0.0f || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim) {
			return damage;
		}
		Mark mark = MARKS.get(victim.getUUID());
		if (mark == null) {
			return damage;
		}
		if (level.getGameTime() > mark.expiresAt() || !level.dimension().equals(mark.dimension())) {
			MARKS.remove(victim.getUUID());
			return damage;
		}
		if (!canTrigger(attacker, victim, mark, level)) {
			return damage;
		}

		int remaining = mark.charges() - 1;
		if (remaining <= 0) {
			MARKS.remove(victim.getUUID());
		} else {
			MARKS.put(victim.getUUID(), new Mark(mark.markerUuid(), mark.dimension(), remaining, mark.expiresAt(), mark.hiveShared()));
		}

		double midY = victim.getY(0.6);
		level.sendParticles(MARK_DUST, victim.getX(), midY, victim.getZ(), 10, 0.3, 0.35, 0.3, 0.04);
		level.sendParticles(WHITE_SPARK, victim.getX(), midY, victim.getZ(), 6, 0.25, 0.25, 0.25, 0.06);
		level.sendParticles(ParticleTypes.CRIT, victim.getX(), midY, victim.getZ(), 8, 0.25, 0.3, 0.25, 0.22);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), midY, victim.getZ(), 6, 0.2, 0.25, 0.2, 0.15);

		// Crisp double-chirp weakpoint confirmation cue
		level.playSound(null, attacker.getX(), attacker.getEyeY(), attacker.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65f, 1.65f);
		level.playSound(null, attacker.getX(), attacker.getEyeY(), attacker.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 2.0f);

		return damage * DAMAGE_MULTIPLIER;
	}

	private static boolean canTrigger(ServerPlayer attacker, LivingEntity victim, Mark mark, ServerLevel level) {
		if (attacker.getUUID().equals(mark.markerUuid())) {
			return true;
		}
		if (!mark.hiveShared()) {
			return false;
		}
		ServerPlayer marker = level.getServer().getPlayerList().getPlayer(mark.markerUuid());
		if (marker == null || marker.level() != level || !NeuralinkItem.isActive(marker, NeuralinkModule.HIVE_MIND)) {
			return false;
		}
		double maxDist = NeuralinkItem.isActive(attacker, NeuralinkModule.HIVE_MIND) ? HiveMind.RANGE : 32.0;
		return attacker.distanceTo(marker) <= maxDist || attacker.distanceTo(victim) <= 32.0;
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || MARKS.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Mark>> it = MARKS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Mark> entry = it.next();
			Mark mark = entry.getValue();
			ServerLevel level = server.getLevel(mark.dimension());
			if (level == null || level.getGameTime() > mark.expiresAt()) {
				it.remove();
				continue;
			}
			Entity target = level.getEntity(entry.getKey());
			if (!(target instanceof LivingEntity living) || !living.isAlive()) {
				it.remove();
			} else {
				level.sendParticles(MARK_DUST, living.getX(), living.getEyeY() + 0.35, living.getZ(), 2, 0.15, 0.08, 0.15, 0.0);
			}
		}
	}
}
