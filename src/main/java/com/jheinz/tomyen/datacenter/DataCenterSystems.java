package com.jheinz.tomyen.datacenter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.neuralink.NeuralinkItem;

/**
 * Global server-tick & combat coordinator for:
 * <ul>
 *   <li><b>Deepfake Holo-Mask</b>: real-time mob disguise & Hero of the Village trade spoofing while linked to an online cluster.</li>
 *   <li><b>AI Neuralink Combat Co-Pilot</b>: Tactical Crit Prediction, Emergency Auto-Totem Shield, Auto-Projectile Interception, and Auto-Stim Injection!</li>
 *   <li><b>Data-Center-Linked Neuralink Boost</b>: cooling/heat bonuses + overheat hallucinations.</li>
 *   <li><b>Smart Homing Arrows</b>: steers arrows fired from the AI-Engineered Smart Homing Bow onto nearby hostiles.</li>
 * </ul>
 */
public final class DataCenterSystems {
	private static final Set<UUID> HOMING_ARROWS = new HashSet<>();
	private static final Map<UUID, Long> COPILOT_TOTEM_READY = new HashMap<>();
	private static final Map<UUID, Long> COPILOT_STIM_READY = new HashMap<>();
	private static final Map<UUID, Long> COPILOT_ZAP_READY = new HashMap<>();

	private DataCenterSystems() {
	}

	public static void trackHomingArrow(UUID id) {
		HOMING_ARROWS.add(id);
	}

	/** Called by TOMYEN's NeuralCore: returns 2.5x cooling when linked to a nominal Data Center! */
	public static float neuralinkCoolingMultiplier(ServerPlayer player) {
		ClusterTerminalBlockEntity cluster = ClusterRegistry.forPlayer(player);
		if (cluster != null && cluster.stats().isOnline() && !cluster.stats().isOverheating()) {
			return 2.5f;
		}
		return 1.0f;
	}

	/** Called by TOMYEN's NeuralCore: cuts active heat generation by 40% when linked to a nominal Data Center! */
	public static float neuralinkHeatMultiplier(ServerPlayer player) {
		ClusterTerminalBlockEntity cluster = ClusterRegistry.forPlayer(player);
		if (cluster != null && cluster.stats().isOnline() && !cluster.stats().isOverheating()) {
			return 0.6f;
		}
		return 1.0f;
	}

	/**
	 * Called by {@link com.jheinz.tomyen.mixin.LivingEntityAiCopilotMixin}:
	 * boosts outgoing combat damage by +15%..+60% and tags targets with Glowing when attacker has an active Co-Pilot!
	 */
	public static float copilotOutgoingDamage(LivingEntity victim, DamageSource source, float damage) {
		if (damage <= 0.0f || !(source.getEntity() instanceof ServerPlayer attacker) || victim == attacker) {
			return damage;
		}
		ClusterTerminalBlockEntity cluster = NeuralCopilotItem.findActiveCluster(attacker);
		if (cluster == null) {
			return damage;
		}
		ClusterStats stats = cluster.stats();
		if (stats.modelTier() < 1 || stats.flops() < 100) {
			return damage;
		}
		float bonus = 0.15f + stats.modelTier() * 0.07f + (stats.flops() >= 50_000 ? 0.10f : 0.0f);
		victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, false));
		if (victim.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getEyeY(), victim.getZ(),
					5, 0.2, 0.2, 0.2, 0.08);
		}
		return damage * (1.0f + Math.min(0.60f, bonus));
	}

	/**
	 * Called by {@link com.jheinz.tomyen.mixin.LivingEntityAiCopilotMixin}:
	 * intercepts lethal hits on a player with an active Co-Pilot (AI Tier 2+, 500+ FLOPS) as an Emergency Auto-Totem Shield!
	 */
	public static boolean copilotTrySaveFromFatal(ServerPlayer player, ServerLevel level, DamageSource source, float damage) {
		if (damage < player.getHealth() || player.isCreative() || player.isSpectator()) {
			return false;
		}
		ClusterTerminalBlockEntity cluster = NeuralCopilotItem.findActiveCluster(player);
		if (cluster == null) {
			return false;
		}
		ClusterStats stats = cluster.stats();
		if (stats.modelTier() < 2 || stats.flops() < 500) {
			return false;
		}
		long now = level.getGameTime();
		long readyAt = COPILOT_TOTEM_READY.getOrDefault(player.getUUID(), 0L);
		if (now < readyAt) {
			return false;
		}
		// Cooldown scales from 90s down to 20s at 100k+ FLOPS!
		int cdTicks = stats.flops() >= 100_000 ? 400 : stats.flops() >= 10_000 ? 800 : stats.flops() >= 2_000 ? 1200 : 1800;
		COPILOT_TOTEM_READY.put(player.getUUID(), now + cdTicks);

		player.setHealth(Math.max(player.getHealth(), player.getMaxHealth() * 0.55f));
		player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1));
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 2));
		player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 160, 0));

		// EMP shockwave knocks nearby hostiles away!
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6.0),
				e -> e != player && e instanceof Monster)) {
			Vec3 push = mob.position().subtract(player.position()).normalize().scale(1.4);
			mob.push(push.x, 0.55, push.z);
		}
		level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(),
				36, 0.8, 0.9, 0.8, 0.15);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(),
				28, 1.0, 0.8, 1.0, 0.2);
		level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.85f, 1.4f);
		player.sendOverlayMessage(Component.literal("AI CO-PILOT: LETHAL BLOW INTERCEPTED! (CD: " + (cdTicks / 20) + "s)")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
		return true;
	}

	public static void tick(MinecraftServer server) {
		long tick = server.getTickCount();

		// 1. Steer Smart Homing Bow arrows every tick.
		if (!HOMING_ARROWS.isEmpty()) {
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer player : level.players()) {
					List<AbstractArrow> arrows = level.getEntitiesOfClass(AbstractArrow.class,
							player.getBoundingBox().inflate(48.0),
							a -> HOMING_ARROWS.contains(a.getUUID()) && a.isAlive() && !a.onGround());
					for (AbstractArrow arrow : arrows) {
						List<Monster> targets = level.getEntitiesOfClass(Monster.class, arrow.getBoundingBox().inflate(10.0),
								Monster::isAlive);
						if (!targets.isEmpty()) {
							Monster best = targets.getFirst();
							Vec3 desired = best.getEyePosition().subtract(arrow.position()).normalize()
									.scale(Math.max(1.2, arrow.getDeltaMovement().length()));
							arrow.setDeltaMovement(arrow.getDeltaMovement().lerp(desired, 0.35));
							level.sendParticles(ParticleTypes.ELECTRIC_SPARK, arrow.getX(), arrow.getY(), arrow.getZ(),
									1, 0, 0, 0, 0);
						}
					}
				}
			}
			if (tick % 200 == 0 && HOMING_ARROWS.size() > 64) {
				HOMING_ARROWS.clear();
			}
		}

		// 2. AI Combat Co-Pilot Auto-Projectile Interception (every 2 ticks)
		if (tick % 2 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!player.isAlive() || player.isSpectator()) continue;
				ClusterTerminalBlockEntity cluster = NeuralCopilotItem.findActiveCluster(player);
				if (cluster == null || cluster.stats().modelTier() < 3 || cluster.stats().flops() < 2000) continue;
				ServerLevel level = (ServerLevel) player.level();
				long now = level.getGameTime();
				if (now < COPILOT_ZAP_READY.getOrDefault(player.getUUID(), 0L)) continue;

				List<Projectile> incoming = level.getEntitiesOfClass(Projectile.class,
						player.getBoundingBox().inflate(4.5),
						p -> p.isAlive() && p.getOwner() != player && p.getDeltaMovement().lengthSqr() > 0.04
								&& p.getDeltaMovement().dot(player.getEyePosition().subtract(p.position())) > 0.0);
				if (!incoming.isEmpty()) {
					Projectile proj = incoming.getFirst();
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, proj.getX(), proj.getY(), proj.getZ(),
							12, 0.15, 0.15, 0.15, 0.12);
					level.playSound(null, proj.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.55f, 1.8f);
					proj.discard();
					int zapCd = cluster.stats().flops() >= 50_000 ? 10 : cluster.stats().flops() >= 10_000 ? 20 : 40;
					COPILOT_ZAP_READY.put(player.getUUID(), now + zapCd);
				}
			}
		}

		if (tick % 20 != 0) {
			return;
		}

		// 3. Per-player Deepfake Holo-Mask, AI Co-Pilot Auto-Stim, & Neuralink Overheat Hallucinations.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			ServerLevel level = (ServerLevel) player.level();

			// AI Co-Pilot Auto-Stim below 40% HP
			if (player.getHealth() < player.getMaxHealth() * 0.45f) {
				ClusterTerminalBlockEntity copilotCluster = NeuralCopilotItem.findActiveCluster(player);
				if (copilotCluster != null && copilotCluster.stats().modelTier() >= 2 && copilotCluster.stats().flops() >= 1000) {
					long now = level.getGameTime();
					if (now >= COPILOT_STIM_READY.getOrDefault(player.getUUID(), 0L)) {
						int stimCd = copilotCluster.stats().flops() >= 50_000 ? 100 : 240;
						COPILOT_STIM_READY.put(player.getUUID(), now + stimCd);
						player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1));
						player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 0));
						level.sendParticles(ParticleTypes.HEART, player.getX(), player.getEyeY(), player.getZ(),
								5, 0.3, 0.2, 0.3, 0.02);
						player.sendOverlayMessage(Component.literal("AI Co-Pilot: Auto-Stim Injected!").withStyle(ChatFormatting.GREEN));
					}
				}
			}

			// Deepfake Holo-Mask check
			ItemStack head = ExoSockets.activeAbilityStack(player, EquipmentSlot.HEAD, DataCenters.DEEPFAKE_MASK);
			if (!head.isEmpty()) {
				ClusterPos explicit = head.get(DataCenters.LINKED_TERMINAL);
				ClusterTerminalBlockEntity cluster = explicit != null
						? ClusterRegistry.resolve(server, explicit)
						: ClusterRegistry.forPlayer(player);
				boolean online = cluster != null && cluster.stats().isOnline();
				if (online && !cluster.stats().isHallucinating()) {
					player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 50, 0, false, false));
					List<Monster> nearby = level.getEntitiesOfClass(Monster.class,
							new AABB(player.blockPosition()).inflate(20.0),
							m -> m.getTarget() == player && !(m instanceof RogueMainframeEntity));
					for (Monster m : nearby) {
						m.setTarget(null);
					}
				} else if (online && cluster.stats().isHallucinating()) {
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY(), player.getZ(),
							8, 0.3, 0.2, 0.3, 0.15);
					if (player.getRandom().nextInt(3) == 0) {
						player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.deepfake_glitch")
								.withStyle(ChatFormatting.RED));
						level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 0.35f, 1.9f);
					}
				}
			}

			// Neuralink Overheat Hallucination (fake creeper hiss behind you!)
			if (!NeuralinkItem.activeModules(player).isEmpty()) {
				ClusterTerminalBlockEntity cluster = ClusterRegistry.forPlayer(player);
				if (cluster != null && cluster.stats().isHallucinating() && player.getRandom().nextInt(6) == 0) {
					Vec3 behind = player.position().subtract(player.getLookAngle().scale(2.0));
					player.level().playSound(null, behind.x, behind.y + 1.0, behind.z,
							SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 0.9f, 1.0f);
					player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.neuralink_phantom")
							.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				}
			}
		}
	}
}
