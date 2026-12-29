package com.jheinz.tomyen.casino;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Continuous coordinate mapping for 3x2 diegetic Casino Tables!
 * <ul>
 *   <li>{@code facing}: direction the table faces toward the player standing at the front rail.</li>
 *   <li>{@code u in [0, 3]}: left-to-right across the 3-block-wide table from the player's view.</li>
 *   <li>{@code v in [0, 2]}: front-to-back across the 2-block-deep table ({@code v=0} player rail, {@code v=2} back/dealer edge).</li>
 *   <li>Master block sits at {@code (partX = 0, partZ = 0)} (front-left corner).</li>
 * </ul>
 */
public final class TableCoords {
	public static final int WIDTH = 3;
	public static final int DEPTH = 2;
	/** Tabletop felt height in block units (14 / 16 = 0.875). */
	public static final float SURFACE_Y = 0.875f;

	private TableCoords() {
	}

	public static Direction rightOf(Direction facing) {
		return facing.getCounterClockWise();
	}

	public static Direction backOf(Direction facing) {
		return facing.getOpposite();
	}

	/** BlockPos of part {@code (px, pz)} given the master block at {@code (0, 0)}. */
	public static BlockPos partPos(BlockPos master, Direction facing, int px, int pz) {
		Direction right = rightOf(facing);
		Direction back = backOf(facing);
		return master.relative(right, px).relative(back, pz);
	}

	/** Recovers the master {@link BlockPos} from a part block at {@code (px, pz)}. */
	public static BlockPos masterFromPart(BlockPos partPos, Direction facing, int px, int pz) {
		Direction right = rightOf(facing);
		Direction back = backOf(facing);
		return partPos.relative(right, -px).relative(back, -pz);
	}

	/** World-space (u, v) coordinates on the 3x2 table from a hit position {@code hitLoc} (clamped to tabletop). */
	public static double[] worldToTable(BlockPos master, Direction facing, Vec3 hitLoc) {
		double[] raw = worldToTableUnclamped(master, facing, hitLoc);
		return new double[] {Math.max(0.0, Math.min(WIDTH, raw[0])), Math.max(0.0, Math.min(DEPTH, raw[1]))};
	}

	/** Unclamped world-space (u, v) coordinates relative to the table frame (used for 3D eye-ray intersection!). */
	public static double[] worldToTableUnclamped(BlockPos master, Direction facing, Vec3 worldPos) {
		Direction right = rightOf(facing);
		Direction back = backOf(facing);
		int rx = right.getStepX(), rz = right.getStepZ();
		int bx = back.getStepX(), bz = back.getStepZ();
		double originX = master.getX() + (rx < 0 || bx < 0 ? 1.0 : 0.0);
		double originZ = master.getZ() + (rz < 0 || bz < 0 ? 1.0 : 0.0);
		double dx = worldPos.x - originX;
		double dz = worldPos.z - originZ;
		return new double[] {dx * rx + dz * rz, dx * bx + dz * bz};
	}

	/** Master-block-local (x, z) coordinates for a given table-space {@code (u, v)}. */
	public static float[] tableToLocal(Direction facing, float u, float v) {
		Direction right = rightOf(facing);
		Direction back = backOf(facing);
		int rx = right.getStepX(), rz = right.getStepZ();
		int bx = back.getStepX(), bz = back.getStepZ();
		float ox = (rx < 0 || bx < 0) ? 1.0f : 0.0f;
		float oz = (rz < 0 || bz < 0) ? 1.0f : 0.0f;
		return new float[] {ox + u * rx + v * bx, oz + u * rz + v * bz};
	}

	/** World-space center Vec3 for a table-space {@code (u, y, v)} point. */
	public static Vec3 tableToWorld(BlockPos master, Direction facing, double u, double y, double v) {
		float[] loc = tableToLocal(facing, (float) u, (float) v);
		return new Vec3(master.getX() + loc[0], master.getY() + y, master.getZ() + loc[1]);
	}
}
