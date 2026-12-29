package com.jheinz.tomyen.datacenter;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Runtime index of loaded {@link ClusterTerminalBlockEntity} terminals and each player's primary linked cluster.
 * Keeps lookups instant for Neuralink boosts, Deepfake masks, Brainrot towers, Kiosks, Drones and Turrets without
 * scanning chunks every tick.
 */
public final class ClusterRegistry {
	private static final Map<ResourceKey<Level>, Set<BlockPos>> TERMINALS = new HashMap<>();
	private static final Map<UUID, ClusterPos> PLAYER_PRIMARY = new HashMap<>();

	private ClusterRegistry() {
	}

	public static void register(Level level, BlockPos pos) {
		if (!level.isClientSide()) {
			TERMINALS.computeIfAbsent(level.dimension(), key -> new HashSet<>()).add(pos.immutable());
		}
	}

	public static void unregister(Level level, BlockPos pos) {
		if (!level.isClientSide()) {
			Set<BlockPos> set = TERMINALS.get(level.dimension());
			if (set != null) {
				set.remove(pos);
			}
		}
	}

	public static void clear() {
		TERMINALS.clear();
		PLAYER_PRIMARY.clear();
	}

	public static void setPrimary(UUID playerId, ClusterPos pos) {
		PLAYER_PRIMARY.put(playerId, pos);
	}

	public static @Nullable ClusterPos primaryOf(UUID playerId) {
		return PLAYER_PRIMARY.get(playerId);
	}

	/** Resolves a saved {@link ClusterPos} if its chunk is currently loaded. */
	public static @Nullable ClusterTerminalBlockEntity resolve(MinecraftServer server, @Nullable ClusterPos ref) {
		if (ref == null) {
			return null;
		}
		ServerLevel level = server.getLevel(ref.dimension());
		if (level == null || !level.isLoaded(ref.pos())) {
			return null;
		}
		return level.getBlockEntity(ref.pos()) instanceof ClusterTerminalBlockEntity terminal ? terminal : null;
	}

	/** Finds the nearest loaded {@link ClusterTerminalBlockEntity} within {@code maxRange} blocks of {@code origin}. */
	public static @Nullable ClusterTerminalBlockEntity nearest(ServerLevel level, BlockPos origin, double maxRange) {
		Set<BlockPos> positions = TERMINALS.getOrDefault(level.dimension(), Collections.emptySet());
		double bestDistSq = maxRange * maxRange;
		ClusterTerminalBlockEntity best = null;
		for (BlockPos pos : positions) {
			double distSq = pos.distSqr(origin);
			if (distSq <= bestDistSq && level.isLoaded(pos)
					&& level.getBlockEntity(pos) instanceof ClusterTerminalBlockEntity terminal) {
				bestDistSq = distSq;
				best = terminal;
			}
		}
		return best;
	}

	/**
	 * Resolves the cluster serving a player: their explicitly bound primary cluster first, or the nearest loaded
	 * terminal within 96 blocks.
	 */
	public static @Nullable ClusterTerminalBlockEntity forPlayer(ServerPlayer player) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		ClusterTerminalBlockEntity primary = resolve(server, PLAYER_PRIMARY.get(player.getUUID()));
		if (primary != null && primary.stats().isOnline()) {
			return primary;
		}
		ClusterTerminalBlockEntity nearby = nearest((ServerLevel) player.level(), player.blockPosition(), 96.0);
		if (nearby != null) {
			return nearby;
		}
		return primary;
	}
}
