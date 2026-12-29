package com.jheinz.tomyen.casino;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Single source of truth for physical 3D rail chip barrel layout AND exact 3D ray-vs-chip-stack intersection!
 *
 * <p>Guarantees that:
 * <ul>
 *   <li>Rendered 3D chip stacks grow naturally across up to 4 barrels per denomination (up to 256 physical chips
 *       per denomination — never truncated at 28/30!).</li>
 *   <li>Looking at and Right-Clicking ANY physical chip stack (even a tall tower rising above the tabletop)
 *       hits THAT exact denomination stack cleanly instead of clicking through to the felt behind it.</li>
 * </ul>
 */
public final class CasinoChipLayout {
	public static final float CHIP_R = 0.038f;
	public static final float CHIP_H = 0.012f;
	public static final int BASE_BARREL_CAP = 25;
	public static final int MAX_BARRELS_PER_DENOM = 4;
	public static final int MAX_CHIPS_PER_BARREL = 64;

	public record Barrel(int denomIdx, float u, float v, float baseY, int count) {
	}

	public record StackBounds(int denomIdx, int totalCount, float u0, float y0, float v0, float u1, float y1, float v1) {
	}

	public record StackHit(BlockPos masterPos, DiegeticTableBlockEntity table, StackBounds bounds, double distance) {
	}

	private CasinoChipLayout() {
	}

	/** Computes every physical 3D chip barrel sitting inside a table's rail rectangle for {@code railCounts[0..N-1]}. */
	public static List<Barrel> computeRailBarrels(int[] railCounts, float railU0, float railV0, float railU1, float railV1) {
		List<Barrel> out = new ArrayList<>();
		int n = Math.min(railCounts.length, DiegeticTableBlockEntity.DENOM_COUNT);
		int activeCols = 0;
		int[] activeDenoms = new int[DiegeticTableBlockEntity.DENOM_COUNT];
		for (int d = n - 1; d >= 0; d--) {
			if (railCounts[d] > 0) {
				activeDenoms[activeCols++] = d;
			}
		}
		if (activeCols == 0) return out;

		float padU = 0.02f;
		float usableW = Math.max(0.18f, (railU1 - railU0) - padU * 2.0f);
		float laneW = usableW / activeCols;
		float centerV = (railV0 + railV1) * 0.5f;
		float baseY = TableCoords.SURFACE_Y + 0.007f;

		for (int c = 0; c < activeCols; c++) {
			int d = activeDenoms[c];
			int total = railCounts[d];
			float laneCenterU = railU0 + padU + laneW * (c + 0.5f);

			// Up to 4 barrels per denomination: 1..25 -> 1 barrel, 26..50 -> 2, 51..75 -> 3, 76+ -> 4 (growing up to 64 tall!)
			int perBarrelCap = total <= BASE_BARREL_CAP * MAX_BARRELS_PER_DENOM
					? BASE_BARREL_CAP
					: Math.min(MAX_CHIPS_PER_BARREL, (total + MAX_BARRELS_PER_DENOM - 1) / MAX_BARRELS_PER_DENOM);
			int barrelCount = Math.min(MAX_BARRELS_PER_DENOM, (total + perBarrelCap - 1) / perBarrelCap);

			float du = Math.min(0.043f, Math.max(0.028f, laneW * 0.23f));
			float dv = Math.min(0.044f, Math.max(0.028f, (railV1 - railV0) * 0.22f));

			int rem = total;
			for (int b = 0; b < barrelCount && rem > 0; b++) {
				int draw = Math.min(perBarrelCap, rem);
				rem -= draw;
				float bu;
				float bv;
				if (barrelCount == 1) {
					bu = laneCenterU;
					bv = centerV;
				} else if (barrelCount == 2) {
					bu = laneCenterU + (b == 0 ? -du : du);
					bv = centerV;
				} else {
					bu = laneCenterU + ((b % 2 == 0) ? -du : du);
					bv = centerV + ((b < 2) ? -dv : dv);
				}
				out.add(new Barrel(d, bu, bv, baseY, draw));
			}
		}
		return out;
	}

	/** Computes one tight 3D bounding box per active denomination wrapping all of its physical barrels. */
	public static List<StackBounds> computeRailStackBounds(int[] railCounts, float railU0, float railV0, float railU1, float railV1) {
		List<Barrel> barrels = computeRailBarrels(railCounts, railU0, railV0, railU1, railV1);
		List<StackBounds> out = new ArrayList<>();
		int n = Math.min(railCounts.length, DiegeticTableBlockEntity.DENOM_COUNT);
		for (int d = n - 1; d >= 0; d--) {
			if (railCounts[d] <= 0) continue;
			float minU = Float.MAX_VALUE, minV = Float.MAX_VALUE;
			float maxU = -Float.MAX_VALUE, maxV = -Float.MAX_VALUE;
			float minY = TableCoords.SURFACE_Y;
			float maxY = TableCoords.SURFACE_Y + 0.02f;
			boolean found = false;
			for (Barrel b : barrels) {
				if (b.denomIdx != d) continue;
				found = true;
				minU = Math.min(minU, b.u - CHIP_R - 0.008f);
				maxU = Math.max(maxU, b.u + CHIP_R + 0.008f);
				minV = Math.min(minV, b.v - CHIP_R - 0.008f);
				maxV = Math.max(maxV, b.v + CHIP_R + 0.008f);
				maxY = Math.max(maxY, b.baseY + b.count * CHIP_H + 0.012f);
			}
			if (found) {
				out.add(new StackBounds(d, railCounts[d], minU, minY, minV, maxU, maxY, maxV));
			}
		}
		return out;
	}

	/**
	 * Casts the player's eye ray against all physical 3D rail chip stacks on nearby casino tables within {@code maxDist}.
	 * Returns the closest hit stack, or {@code null} if the player is not looking at any physical chip stack.
	 */
	public static @Nullable StackHit raycastRailStacks(Player player, Level level, double maxDist) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getLookAngle().normalize();
		BlockPos center = BlockPos.containing(eye);
		int range = (int) Math.ceil(maxDist) + 2;

		StackHit best = null;
		double bestDist = maxDist;

		for (int dx = -range; dx <= range; dx++) {
			for (int dy = -3; dy <= 3; dy++) {
				for (int dz = -range; dz <= range; dz++) {
					BlockPos pos = center.offset(dx, dy, dz);
					if (!(level.getBlockEntity(pos) instanceof DiegeticTableBlockEntity table)) {
						continue;
					}
					if (table.railChips() <= 0) continue;

					Direction facing = table.facing();
					float[] rb = table.railBounds();
					List<StackBounds> stacks = computeRailStackBounds(table.railCountsCopy(), rb[0], rb[1], rb[2], rb[3]);
					if (stacks.isEmpty()) continue;

					// Transform eye & ray direction into this table's UNCLAMPED continuous (u, y, v) coordinate frame!
					double[] eyeUV = TableCoords.worldToTableUnclamped(pos, facing, eye);
					double[] tipUV = TableCoords.worldToTableUnclamped(pos, facing, eye.add(dir));
					double ru = eyeUV[0], ry = eye.y - pos.getY(), rv = eyeUV[1];
					double du = tipUV[0] - ru, dyRay = dir.y, dv = tipUV[1] - rv;

					for (StackBounds sb : stacks) {
						double hitT = intersectAabb(ru, ry, rv, du, dyRay, dv,
								sb.u0, sb.y0, sb.v0, sb.u1, sb.y1, sb.v1, bestDist);
						if (hitT >= 0.0 && hitT < bestDist) {
							bestDist = hitT;
							best = new StackHit(pos.immutable(), table, sb, hitT);
						}
					}
				}
			}
		}
		return best;
	}

	/** Standard slab ray-AABB intersection returning entry distance {@code t in [0, maxDist]} or {@code -1}. */
	private static double intersectAabb(double ox, double oy, double oz,
			double dx, double dy, double dz,
			double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ, double maxDist) {
		double tMin = 0.0;
		double tMax = maxDist;

		double[] o = {ox, oy, oz};
		double[] d = {dx, dy, dz};
		double[] mn = {minX, minY, minZ};
		double[] mx = {maxX, maxY, maxZ};

		for (int i = 0; i < 3; i++) {
			if (Math.abs(d[i]) < 1e-8) {
				if (o[i] < mn[i] || o[i] > mx[i]) return -1.0;
			} else {
				double inv = 1.0 / d[i];
				double t1 = (mn[i] - o[i]) * inv;
				double t2 = (mx[i] - o[i]) * inv;
				if (t1 > t2) {
					double tmp = t1; t1 = t2; t2 = tmp;
				}
				tMin = Math.max(tMin, t1);
				tMax = Math.min(tMax, t2);
				if (tMin > tMax) return -1.0;
			}
		}
		return tMin >= 0.0 && tMin <= maxDist ? tMin : -1.0;
	}
}
