package com.jheinz.tomyen.neuralink;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Subterranean Sonar: scans a 36-block radius for loot containers (chests, barrels, spawners, trial spawners,
 * vaults, decorated pots) and nearby hostile boss/elite mobs, then transmits a compact S2C ping so the wearer's
 * client renders crisp translucent teal 3D wireframe outlines for 6 seconds.
 */
public final class SonarPulse implements NeuralCore.Ability {
	public static final int RANGE = 36;
	public static final long DURATION_MS = 6000L;
	private static final int MAX_BLOCKS = 256;
	private static final int MAX_ENTITIES = 64;
	private static final DustParticleOptions SONAR_DUST = new DustParticleOptions(NeuralinkModule.SONAR_PULSE.color(), 1.25f);

	private record Wave(ResourceKey<Level> dimension, Vec3 origin, int age) {
	}

	private static final List<Wave> ACTIVE_WAVES = new ArrayList<>();

	@Override
	public boolean start(ServerPlayer player, NeuralCore.State state) {
		ServerLevel level = (ServerLevel) player.level();
		BlockPos origin = player.blockPosition();
		int rangeSq = RANGE * RANGE;

		record FoundBlock(BlockPos pos, int kind, double distSq) {
		}

		List<FoundBlock> found = new ArrayList<>();
		int minCx = (origin.getX() - RANGE) >> 4;
		int maxCx = (origin.getX() + RANGE) >> 4;
		int minCz = (origin.getZ() - RANGE) >> 4;
		int maxCz = (origin.getZ() + RANGE) >> 4;

		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				if (!level.hasChunk(cx, cz)) {
					continue;
				}
				LevelChunk chunk = level.getChunk(cx, cz);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					int kind = classify(be);
					if (kind < 0) {
						continue;
					}
					BlockPos pos = be.getBlockPos();
					double distSq = pos.distSqr(origin);
					if (distSq <= rangeSq) {
						found.add(new FoundBlock(pos.immutable(), kind, distSq));
					}
				}
			}
		}

		found.sort(Comparator.comparingInt(FoundBlock::kind).reversed().thenComparingDouble(FoundBlock::distSq));
		List<NeuralNetworking.SonarBlock> blocks = new ArrayList<>(Math.min(MAX_BLOCKS, found.size()));
		for (int i = 0; i < Math.min(MAX_BLOCKS, found.size()); i++) {
			FoundBlock fb = found.get(i);
			blocks.add(new NeuralNetworking.SonarBlock(fb.pos(), fb.kind()));
		}

		List<Integer> elites = new ArrayList<>();
		List<LivingEntity> nearbyMobs = level.getEntitiesOfClass(LivingEntity.class,
				new AABB(origin).inflate(RANGE),
				e -> e != player && e.isAlive() && !e.isSpectator()
						&& (NeuralTargets.isBoss(e) || (e instanceof Enemy && e.getMaxHealth() >= 30.0f)));
		nearbyMobs.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
		for (int i = 0; i < Math.min(MAX_ENTITIES, nearbyMobs.size()); i++) {
			elites.add(nearbyMobs.get(i).getId());
		}

		Vec3 waveOrigin = player.position().add(0.0, 0.35, 0.0);
		ServerPlayNetworking.send(player, new NeuralNetworking.SonarPing(waveOrigin, blocks, elites));
		ACTIVE_WAVES.add(new Wave(level.dimension(), waveOrigin, 0));

		// Resonant low ping audio cue
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.9f, 0.65f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 0.85f, 0.55f);
		player.sendOverlayMessage(Component.translatable("neuralink.tomyen.sonar_pulse.ping", blocks.size(), elites.size())
				.withColor(NeuralinkModule.SONAR_PULSE.color()));
		return true;
	}

	private static int classify(BlockEntity be) {
		if (be instanceof VaultBlockEntity) {
			return NeuralNetworking.SonarBlock.VAULT;
		}
		if (be instanceof SpawnerBlockEntity || be instanceof TrialSpawnerBlockEntity) {
			return NeuralNetworking.SonarBlock.SPAWNER;
		}
		if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof DecoratedPotBlockEntity) {
			return NeuralNetworking.SonarBlock.CONTAINER;
		}
		return -1;
	}

	/** Expands crisp teal sonar ring particles outward from each recent pulse. */
	static void tick(MinecraftServer server) {
		for (int idx = ACTIVE_WAVES.size() - 1; idx >= 0; idx--) {
			Wave wave = ACTIVE_WAVES.get(idx);
			ServerLevel level = server.getLevel(wave.dimension());
			if (level == null || wave.age() >= 14) {
				ACTIVE_WAVES.remove(idx);
				continue;
			}
			if (wave.age() % 2 == 0) {
				double radius = 1.5 + wave.age() * 1.15;
				int points = Math.min(48, (int) (radius * 5.0));
				for (int i = 0; i < points; i++) {
					double angle = (Math.PI * 2.0 * i) / points;
					double px = wave.origin().x + Math.cos(angle) * radius;
					double pz = wave.origin().z + Math.sin(angle) * radius;
					level.sendParticles(SONAR_DUST, px, wave.origin().y, pz, 1, 0.0, 0.02, 0.0, 0.0);
					if (i % 6 == 0) {
						level.sendParticles(ParticleTypes.GLOW, px, wave.origin().y + 0.15, pz, 1, 0.0, 0.02, 0.0, 0.0);
					}
				}
			}
			ACTIVE_WAVES.set(idx, new Wave(wave.dimension(), wave.origin(), wave.age() + 1));
		}
	}
}
