package com.jheinz.tomyen.casino;

import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Deterministic 3D rigid-body physics simulator for two Vegas Craps dice inside the 3x2 mahogany tub.
 *
 * <p>Both server (authoritative roll outcome, resting position, bounce sound ticks) and client
 * (smooth {@code partialTick}-interpolated 3D rendering) run this exact simulation from {@code rollSeed}
 * and the dice's starting positions — guaranteeing that the face that physically lands upright on the felt
 * is 100% identical to the scored Craps roll!
 *
 * <p>Local die face mapping (authentic opposite faces sum to 7):
 * {@code +Y = 1, -Y = 6, +Z = 2, -Z = 5, +X = 3, -X = 4}.
 */
public final class CrapsDicePhysics {
	public static final int SIM_TICKS = 48; // 2.4 seconds total
	private static final int SUBSTEPS = 4;
	private static final float DT = 1.0f / (20.0f * SUBSTEPS);

	public static final float DIE_HALF = 0.050f;
	public static final float FLOOR_Y = TableCoords.SURFACE_Y + DIE_HALF + 0.004f;

	// Inner mahogany tub wall boundaries in table space (u in [0,3], v in [0,2])
	public static final float MIN_U = 0.14f;
	public static final float MAX_U = 2.86f;
	public static final float MIN_V = 0.14f;
	public static final float MAX_V = 1.86f;

	public static final float DEFAULT_U1 = 2.34f, DEFAULT_V1 = 0.38f;
	public static final float DEFAULT_U2 = 2.58f, DEFAULT_V2 = 0.44f;

	private static final Vector3f WORLD_UP = new Vector3f(0.0f, 1.0f, 0.0f);
	private static final Vector3f[] FACE_NORMALS = {
			new Vector3f(0, 1, 0),   // 1
			new Vector3f(0, 0, 1),   // 2
			new Vector3f(1, 0, 0),   // 3
			new Vector3f(-1, 0, 0),  // 4
			new Vector3f(0, 0, -1),  // 5
			new Vector3f(0, -1, 0)   // 6
	};

	public record DiePose(float u, float y, float v, Quaternionf rot) {
	}

	public record Frame(DiePose d1, DiePose d2) {
	}

	public record Outcome(int die1, int die2, float endU1, float endV1, float endU2, float endV2, boolean[] bounceTicks) {
	}

	private static final class Body {
		float u, y, v;
		float vu, vy, vv;
		float wx, wy, wz;
		final Quaternionf q = new Quaternionf();
	}

	private CrapsDicePhysics() {
	}

	/** Creates a clean resting orientation with {@code topFace} (1..6) flat on top and yaw {@code yawDeg}. */
	public static Quaternionf flatOrientation(int topFace, float yawDeg) {
		Quaternionf q = new Quaternionf();
		q.rotateY((float) Math.toRadians(yawDeg));
		switch (topFace) {
			case 1 -> {} // +Y already up
			case 6 -> q.rotateX((float) Math.PI);
			case 2 -> q.rotateX((float) (-Math.PI * 0.5)); // +Z -> +Y
			case 5 -> q.rotateX((float) (Math.PI * 0.5));  // -Z -> +Y
			case 3 -> q.rotateZ((float) (Math.PI * 0.5));  // +X -> +Y
			case 4 -> q.rotateZ((float) (-Math.PI * 0.5)); // -X -> +Y
			default -> {}
		}
		return q;
	}

	/** Runs the full deterministic physics roll and returns the authoritative settled faces, positions, and clack ticks. */
	public static Outcome simulateOutcome(long seed, float sU1, float sV1, float sU2, float sV2) {
		Body[] bodies = initBodies(seed, sU1, sV1, sU2, sV2);
		boolean[] bounces = new boolean[SIM_TICKS + 1];
		for (int tick = 1; tick <= SIM_TICKS; tick++) {
			boolean hit = stepTick(bodies, tick);
			bounces[tick] = hit;
		}
		int f1 = readTopFace(bodies[0].q);
		int f2 = readTopFace(bodies[1].q);
		return new Outcome(f1, f2, bodies[0].u, bodies[0].v, bodies[1].u, bodies[1].v, bounces);
	}

	/** Evaluates smoothly interpolated 3D poses for both dice at fractional tick {@code timeTicks in [0, SIM_TICKS]}. */
	public static Frame sampleAtTime(long seed, float sU1, float sV1, float sU2, float sV2, float timeTicks) {
		float clamped = Math.max(0.0f, Math.min(SIM_TICKS, timeTicks));
		int whole = (int) Math.floor(clamped);
		float alpha = clamped - whole;

		Body[] bodies = initBodies(seed, sU1, sV1, sU2, sV2);
		for (int tick = 1; tick <= whole; tick++) {
			stepTick(bodies, tick);
		}
		DiePose p1a = snapshot(bodies[0]);
		DiePose p2a = snapshot(bodies[1]);
		if (alpha <= 1e-4f || whole >= SIM_TICKS) {
			return new Frame(p1a, p2a);
		}
		stepTick(bodies, whole + 1);
		DiePose p1b = snapshot(bodies[0]);
		DiePose p2b = snapshot(bodies[1]);
		return new Frame(lerp(p1a, p1b, alpha), lerp(p2a, p2b, alpha));
	}

	private static Body[] initBodies(long seed, float sU1, float sV1, float sU2, float sV2) {
		Random rng = new Random(seed);
		Body b1 = new Body();
		Body b2 = new Body();

		// Start cleanly at the dice's resting coordinates (clamped inside tub)
		b1.u = clamp(sU1, MIN_U + 0.08f, MAX_U - 0.08f);
		b1.v = clamp(sV1, MIN_V + 0.08f, MAX_V - 0.08f);
		b1.y = FLOOR_Y + 0.14f;

		b2.u = clamp(sU2, MIN_U + 0.08f, MAX_U - 0.08f);
		b2.v = clamp(sV2, MIN_V + 0.08f, MAX_V - 0.08f);
		b2.y = FLOOR_Y + 0.18f;

		// Ensure slight separation on launch so they don't start overlapping
		float du = b2.u - b1.u;
		float dv = b2.v - b1.v;
		if (du * du + dv * dv < 0.015f) {
			b2.u = clamp(b1.u + 0.14f, MIN_U + 0.08f, MAX_U - 0.08f);
		}

		// Throw dynamically ACROSS the table toward the opposite mahogany wall!
		float meanU = (b1.u + b2.u) * 0.5f;
		float dirU = meanU > 1.5f ? -1.0f : 1.0f;
		float meanV = (b1.v + b2.v) * 0.5f;
		float dirV = meanV < 1.0f ? 1.0f : -1.0f;

		float baseSpeedU = (2.15f + rng.nextFloat() * 1.15f) * dirU;
		float baseSpeedV = (0.75f + rng.nextFloat() * 1.15f) * dirV;

		b1.vu = baseSpeedU + (rng.nextFloat() - 0.5f) * 0.45f;
		b1.vv = baseSpeedV + (rng.nextFloat() - 0.5f) * 0.50f;
		b1.vy = 1.20f + rng.nextFloat() * 0.55f;

		b2.vu = baseSpeedU + (rng.nextFloat() - 0.5f) * 0.55f;
		b2.vv = baseSpeedV + (rng.nextFloat() - 0.5f) * 0.55f;
		b2.vy = 1.30f + rng.nextFloat() * 0.60f;

		// Uniformly random starting 3D orientations (ensures 100% fair uniform 1..6 probability!)
		randomUnitQuat(rng, b1.q);
		randomUnitQuat(rng, b2.q);

		// Lively tumbling spin
		b1.wx = (rng.nextFloat() * 2.0f - 1.0f) * 20.0f;
		b1.wy = (rng.nextFloat() * 2.0f - 1.0f) * 16.0f;
		b1.wz = (rng.nextFloat() * 2.0f - 1.0f) * 20.0f;

		b2.wx = (rng.nextFloat() * 2.0f - 1.0f) * 22.0f;
		b2.wy = (rng.nextFloat() * 2.0f - 1.0f) * 18.0f;
		b2.wz = (rng.nextFloat() * 2.0f - 1.0f) * 22.0f;

		return new Body[] {b1, b2};
	}

	private static boolean stepTick(Body[] bodies, int tick) {
		boolean anyHit = false;
		boolean settlePhase = tick >= SIM_TICKS - 14;
		float settleStrength = settlePhase ? (tick - (SIM_TICKS - 14)) / 14.0f : 0.0f;

		for (int s = 0; s < SUBSTEPS; s++) {
			for (Body b : bodies) {
				// Gravity
				b.vy -= 9.8f * DT;

				// Integrate translation
				b.u += b.vu * DT;
				b.y += b.vy * DT;
				b.v += b.vv * DT;

				// Integrate angular velocity into quaternion (note: table z = -v)
				float dqX = 0.5f * DT * (b.wx * b.q.w + b.wy * b.q.z - b.wz * b.q.y);
				float dqY = 0.5f * DT * (b.wy * b.q.w + b.wz * b.q.x - b.wx * b.q.z);
				float dqZ = 0.5f * DT * (b.wz * b.q.w + b.wx * b.q.y - b.wy * b.q.x);
				float dqW = 0.5f * DT * (-b.wx * b.q.x - b.wy * b.q.y - b.wz * b.q.z);
				b.q.set(b.q.x + dqX, b.q.y + dqY, b.q.z + dqZ, b.q.w + dqW).normalize();

				// Felt floor bounce & rolling friction
				if (b.y <= FLOOR_Y) {
					b.y = FLOOR_Y;
					if (b.vy < -0.22f) {
						anyHit = true;
						b.vy = -b.vy * 0.44f;
						b.vu *= 0.84f;
						b.vv *= 0.84f;
						// Rolling spin impulse from felt impact
						b.wx += -b.vv * 3.8f;
						b.wz += -b.vu * 3.8f;
						b.wy *= 0.82f;
					} else {
						b.vy = 0.0f;
						// Rolling & sliding drag on baize felt
						b.vu *= 0.945f;
						b.vv *= 0.945f;
						b.wx *= 0.91f;
						b.wy *= 0.92f;
						b.wz *= 0.91f;
						// Natural rolling coupling while sliding
						b.wx += (-b.vv * 0.8f - b.wx) * 0.06f;
						b.wz += (-b.vu * 0.8f - b.wz) * 0.06f;

						// Gravity restoring torque pulls the cube onto its nearest flat face!
						float speedSq = b.vu * b.vu + b.vv * b.vv;
						if (speedSq < 0.8f || settlePhase) {
							float pull = settlePhase ? (0.14f + 0.55f * settleStrength) : 0.08f;
							nudgeTowardFlatFace(b.q, pull);
						}
					}
				} else {
					// Light air drag
					b.wx *= 0.996f;
					b.wy *= 0.996f;
					b.wz *= 0.996f;
				}

				// 4 inner mahogany tub wall bounces
				if (b.u < MIN_U) {
					b.u = MIN_U;
					if (b.vu < -0.15f) anyHit = true;
					b.vu = Math.abs(b.vu) * 0.62f;
					b.wy += b.vv * 4.0f;
					b.wz = -b.wz * 0.5f;
				} else if (b.u > MAX_U) {
					b.u = MAX_U;
					if (b.vu > 0.15f) anyHit = true;
					b.vu = -Math.abs(b.vu) * 0.62f;
					b.wy -= b.vv * 4.0f;
					b.wz = -b.wz * 0.5f;
				}
				if (b.v < MIN_V) {
					b.v = MIN_V;
					if (b.vv < -0.15f) anyHit = true;
					b.vv = Math.abs(b.vv) * 0.62f;
					b.wy -= b.vu * 4.0f;
					b.wx = -b.wx * 0.5f;
				} else if (b.v > MAX_V) {
					b.v = MAX_V;
					if (b.vv > 0.15f) anyHit = true;
					b.vv = -Math.abs(b.vv) * 0.62f;
					b.wy += b.vu * 4.0f;
					b.wx = -b.wx * 0.5f;
				}

				if (settlePhase) {
					float damp = 1.0f - 0.18f * settleStrength;
					b.vu *= damp;
					b.vv *= damp;
					b.wx *= damp;
					b.wy *= damp;
					b.wz *= damp;
				}
			}

			// Die-to-die elastic collision!
			if (resolvePairCollision(bodies[0], bodies[1])) {
				anyHit = true;
			}
		}

		// Final tick: snap completely flat & still on felt
		if (tick == SIM_TICKS) {
			for (Body b : bodies) {
				b.y = FLOOR_Y;
				b.vu = b.vy = b.vv = 0;
				b.wx = b.wy = b.wz = 0;
				nudgeTowardFlatFace(b.q, 1.0f);
			}
		}
		return anyHit;
	}

	private static boolean resolvePairCollision(Body a, Body b) {
		float du = b.u - a.u;
		float dy = b.y - a.y;
		float dv = b.v - a.v;
		float minDist = DIE_HALF * 2.25f;
		float distSq = du * du + dy * dy + dv * dv;
		if (distSq >= minDist * minDist || distSq < 1e-8f) {
			return false;
		}
		float dist = (float) Math.sqrt(distSq);
		float nx = du / dist, ny = dy / dist, nz = dv / dist;
		float overlap = (minDist - dist) * 0.5f;
		a.u = clamp(a.u - nx * overlap, MIN_U, MAX_U);
		a.v = clamp(a.v - nz * overlap, MIN_V, MAX_V);
		b.u = clamp(b.u + nx * overlap, MIN_U, MAX_U);
		b.v = clamp(b.v + nz * overlap, MIN_V, MAX_V);

		float rvu = b.vu - a.vu;
		float rvy = b.vy - a.vy;
		float rvv = b.vv - a.vv;
		float velAlongNormal = rvu * nx + rvy * ny + rvv * nz;
		if (velAlongNormal >= 0.0f) {
			return false;
		}
		float j = -(1.0f + 0.65f) * velAlongNormal * 0.5f;
		a.vu -= j * nx; a.vy -= j * ny; a.vv -= j * nz;
		b.vu += j * nx; b.vy += j * ny; b.vv += j * nz;
		a.wy += j * 6.0f;
		b.wy -= j * 6.0f;
		return Math.abs(velAlongNormal) > 0.25f;
	}

	/** Aligns whichever local cube face is currently pointing most upward toward {@code +Y} by fraction {@code t}. */
	private static void nudgeTowardFlatFace(Quaternionf q, float t) {
		int faceIdx = readTopFace(q) - 1;
		Vector3f curUp = new Vector3f(FACE_NORMALS[faceIdx]).rotate(q).normalize();
		Quaternionf align = new Quaternionf().rotationTo(curUp, WORLD_UP);
		Quaternionf target = new Quaternionf(align).mul(q).normalize();
		if (t >= 0.999f) {
			q.set(target);
		} else {
			q.slerp(target, t).normalize();
		}
	}

	/** Returns the exact pip count (1..6) of the local face currently pointing most upward (+Y). */
	public static int readTopFace(Quaternionf q) {
		int best = 1;
		float bestDot = -2.0f;
		Vector3f tmp = new Vector3f();
		for (int i = 0; i < FACE_NORMALS.length; i++) {
			tmp.set(FACE_NORMALS[i]).rotate(q);
			if (tmp.y > bestDot) {
				bestDot = tmp.y;
				best = i + 1;
			}
		}
		return best;
	}

	/** Shoemake uniform random unit quaternion in SO(3). */
	private static void randomUnitQuat(Random rng, Quaternionf out) {
		double u1 = rng.nextDouble();
		double u2 = rng.nextDouble() * Math.PI * 2.0;
		double u3 = rng.nextDouble() * Math.PI * 2.0;
		double s1 = Math.sqrt(1.0 - u1);
		double s2 = Math.sqrt(u1);
		out.set((float) (s1 * Math.sin(u2)), (float) (s1 * Math.cos(u2)),
				(float) (s2 * Math.sin(u3)), (float) (s2 * Math.cos(u3))).normalize();
	}

	private static DiePose snapshot(Body b) {
		return new DiePose(b.u, b.y, b.v, new Quaternionf(b.q));
	}

	private static DiePose lerp(DiePose a, DiePose b, float t) {
		return new DiePose(
				a.u + (b.u - a.u) * t,
				a.y + (b.y - a.y) * t,
				a.v + (b.v - a.v) * t,
				new Quaternionf(a.rot).slerp(b.rot, t).normalize());
	}

	private static float clamp(float val, float min, float max) {
		return Math.max(min, Math.min(max, val));
	}
}
