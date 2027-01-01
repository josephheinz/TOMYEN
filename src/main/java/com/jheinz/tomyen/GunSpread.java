package com.jheinz.tomyen;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Shot spread: each gun's resting inaccuracy plus bloom that builds with rapid fire and recovers between
 * shots. Aiming down sights (optic, scope, or built-in iron sights) removes hipfire drift and tightens bloom;
 * focusing an unscoped firearm gives a smaller brace; hip-only weapons (Minigun, Flamethrower, Leaf Blower,
 * Fish Gun) do not gain ADS accuracy from right-click.
 *
 * <p>The server decides where bullets go; the client runs the same model for its own shots so the
 * crosshair shows the spread.
 */
public final class GunSpread {
	/** Bloom falls to about a third this many ticks after the last shot. */
	private static final float RECOVERY_TICKS = 6.0f;
	private static final float MAX_BLOOM = 7.0f;
	private static final float SNEAK_FACTOR = 0.65f;
	/** Aiming down a scope, optic, or built-in iron sights tightens both resting spread and rapid-fire bloom. */
	private static final float ADS_FACTOR = 0.40f;
	/** Bracing a bare firearm without an optic/iron-sight line gives a modest focus (still rewards optics!). */
	private static final float BRACE_FACTOR = 0.72f;
	private static final float AIRBORNE_PENALTY = 2.0f;

	private record Bloom(float amount, float time) {
	}

	private static final Map<UUID, Bloom> SERVER = new HashMap<>();
	private static Bloom client;

	private GunSpread() {
	}

	private static float bloomAt(Bloom bloom, float now) {
		return bloom == null ? 0.0f : bloom.amount() * (float) Math.exp(-(now - bloom.time()) / RECOVERY_TICKS);
	}

	private static Bloom afterShot(Bloom bloom, GunStats stats, float now) {
		return new Bloom(Math.min(MAX_BLOOM, bloomAt(bloom, now) + stats.bloomPerShot()), now);
	}

	/**
	 * Strays a unit direction {@code look} uniformly across a circular cone of radius {@code spreadDegrees}
	 * using an orthonormal basis perpendicular to {@code look}, so spread stays truly circular even when aiming
	 * straight up at flying mobs or down from ledges.
	 */
	public static Vec3 strayDirection(Vec3 look, float spreadDegrees, RandomSource random) {
		if (spreadDegrees <= 0.0f) {
			return look.normalize();
		}
		Vec3 forward = look.normalize();
		Vec3 ref = Math.abs(forward.y) < 0.99 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
		Vec3 right = forward.cross(ref).normalize();
		Vec3 up = right.cross(forward).normalize();
		double radiusRad = Math.toRadians(spreadDegrees) * Math.sqrt(random.nextDouble());
		double angle = random.nextDouble() * Math.PI * 2.0;
		double sinR = Math.sin(radiusRad);
		double cosR = Math.cos(radiusRad);
		return forward.scale(cosR)
				.add(right.scale(sinR * Math.cos(angle)))
				.add(up.scale(sinR * Math.sin(angle)))
				.normalize();
	}

	/** Cone radius in degrees for a shot with the given bloom. */
	private static float spread(GunStats stats, Player player, float bloom) {
		ItemStack held = player.getMainHandItem();
		GunItem gun = held.getItem() instanceof GunItem g ? g : null;
		boolean canAim = gun != null && gun.canAim(held);
		boolean aiming = canAim && GunAimState.isAiming(player);
		boolean hasSight = stats.scoped() || (gun != null && gun.hasIronSights());
		boolean crouching = player.isShiftKeyDown();

		float total;
		if (aiming && hasSight) {
			// True ADS down an optic, scope, or built-in iron sights.
			float base = stats.scoped() ? 0.0f : stats.spreadDegrees() * 0.15f;
			total = (base + bloom) * ADS_FACTOR;
			if (crouching) {
				total *= 0.80f;
			}
		} else if (aiming) {
			// Braced focus on a bare firearm without an optic: tighter than pure hipfire, but optics remain much sharper.
			total = (stats.spreadDegrees() + bloom) * BRACE_FACTOR;
			if (crouching) {
				total *= 0.85f;
			}
		} else {
			total = stats.spreadDegrees() + bloom;
			if (crouching) {
				total *= SNEAK_FACTOR;
			}
		}
		if (!player.onGround()) {
			total += AIRBORNE_PENALTY;
		}
		return total;
	}

	/** Spread for a shot the server is firing now; also adds that shot's bloom. */
	public static float serverShot(ServerPlayer player, GunStats stats) {
		float now = player.level().getGameTime();
		Bloom bloom = SERVER.get(player.getUUID());
		float spread = spread(stats, player, bloomAt(bloom, now));
		SERVER.put(player.getUUID(), afterShot(bloom, stats, now));
		return spread;
	}

	/** Records one of the local player's own shots, for the crosshair. */
	public static void clientShot(GunStats stats) {
		client = afterShot(client, stats, clientTime());
	}

	/** The local player's current spread, for the crosshair. */
	public static float clientSpread(GunStats stats, Player player) {
		return spread(stats, player, bloomAt(client, clientTime()));
	}

	private static float clientTime() {
		return Util.getMillis() / 50.0f;
	}
}
