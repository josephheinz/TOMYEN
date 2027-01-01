package com.jheinz.tomyen.neuralink;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Adrenaline Reflex Loop ({@link NeuralinkModule#COMBAT_STIM_CHIP}):
 * triggers a 3-second adrenaline surge (15s / 300t internal cooldown) whenever the wearer scores a kill OR
 * takes a single hit dealing at least 35% of their max HP:
 * <ul>
 *   <li>Grants Speed II for 3 seconds.</li>
 *   <li>Immediately vents 15 Neural Heat in {@link NeuralCore}.</li>
 *   <li>Purges Slowness, Blindness, and Mining Fatigue.</li>
 *   <li>Plays a crisp heartbeat/stim cue and triggers a brief HUD flash.</li>
 * </ul>
 */
public final class CombatStim {
	private static final int COOLDOWN_TICKS = 300;
	private static final int SPEED_TICKS = 60;
	private static final float HEAT_VENT = 15.0f;
	private static final float HEAVY_HIT_FRACTION = 0.35f;
	private static final DustParticleOptions STIM_DUST = new DustParticleOptions(NeuralinkModule.COMBAT_STIM_CHIP.color(), 1.15f);

	private static final Map<UUID, Long> READY_AT = new HashMap<>();

	private CombatStim() {
	}

	static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
			if (blocked) {
				return;
			}
			// Heavy hit trigger (>= 35% of victim's max HP)
			if (entity instanceof ServerPlayer victim && victim.isAlive()
					&& damage >= victim.getMaxHealth() * HEAVY_HIT_FRACTION) {
				tryTrigger(victim);
			}
			// Kill trigger
			if (source.getEntity() instanceof ServerPlayer killer && entity != killer && entity.isDeadOrDying()) {
				tryTrigger(killer);
			}
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer killer && entity != killer && killer.isAlive()) {
				tryTrigger(killer);
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> READY_AT.remove(handler.getPlayer().getUUID()));
	}

	private static void tryTrigger(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || !NeuralinkItem.isActive(player, NeuralinkModule.COMBAT_STIM_CHIP)) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		long now = level.getGameTime();
		if (now < READY_AT.getOrDefault(player.getUUID(), 0L)) {
			return;
		}
		READY_AT.put(player.getUUID(), now + COOLDOWN_TICKS);

		// Speed II (3s), purge debilitating effects, vent 15 Neural Heat
		player.addEffect(new MobEffectInstance(MobEffects.SPEED, SPEED_TICKS, 1, false, true, true));
		player.removeEffect(MobEffects.SLOWNESS);
		player.removeEffect(MobEffects.BLINDNESS);
		player.removeEffect(MobEffects.MINING_FATIGUE);
		NeuralCore.ventHeat(player, HEAT_VENT);

		level.sendParticles(STIM_DUST, player.getX(), player.getY(0.6), player.getZ(), 18, 0.35, 0.45, 0.35, 0.04);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY(), player.getZ(), 10, 0.3, 0.2, 0.3, 0.15);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.9f, 1.45f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4f, 1.95f);
		ServerPlayNetworking.send(player, new NeuralNetworking.Flash(NeuralNetworking.Flash.STIM));
		player.sendOverlayMessage(Component.translatable("neuralink.tomyen.combat_stim.surge")
				.withColor(NeuralinkModule.COMBAT_STIM_CHIP.color()));
	}
}
