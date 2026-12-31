package com.jheinz.tomyen;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Tracks whether each player is currently aiming down sights (Right-Click / Scope key) so both client
 * visuals and server-side bullet spread & RPG-7 lock-on respond to the dedicated Scope keybind!
 */
public final class GunAimState {
	private static final Set<UUID> SERVER_AIMING = new HashSet<>();
	private static boolean clientAiming;

	private GunAimState() {
	}

	public static void setClientAiming(boolean aiming) {
		clientAiming = aiming;
	}

	public static void setServerAiming(ServerPlayer player, boolean aiming) {
		if (aiming && player.getMainHandItem().getItem() instanceof GunItem) {
			SERVER_AIMING.add(player.getUUID());
		} else {
			SERVER_AIMING.remove(player.getUUID());
		}
	}

	public static void clear(UUID playerId) {
		SERVER_AIMING.remove(playerId);
	}

	public static boolean isAiming(Player player) {
		if (player == null) {
			return false;
		}
		if (player.level().isClientSide()) {
			return clientAiming && player.getMainHandItem().getItem() instanceof GunItem;
		}
		if (!SERVER_AIMING.contains(player.getUUID())) {
			return false;
		}
		if (!(player.getMainHandItem().getItem() instanceof GunItem)) {
			SERVER_AIMING.remove(player.getUUID());
			return false;
		}
		return true;
	}
}
