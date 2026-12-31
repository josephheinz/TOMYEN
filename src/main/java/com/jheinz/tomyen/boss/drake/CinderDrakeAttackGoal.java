package com.jheinz.tomyen.boss.drake;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Combat AI state machine for the {@link AncientCinderDrake}, driving all 3 readable, telegraphed attacks:
 * <ol>
 * <li><b>Molten Jaw Snap &amp; Tail Sweep</b> (close range: bite in front, 360° knockback tail sweep when flanked/crowded)</li>
 * <li><b>Cinder Breath Cone</b> (mid/long range: 20-tick neck rear-back roar telegraph, then 5 swept fireball bolts + flame cone)</li>
 * <li><b>Wing-Gust Dive Slam</b> (Phase 2 &lt;50% HP: violent ~4-block hover + wing-gust pushback, 16-tick lock-on pause, then fiery molten crater slam)</li>
 * </ol>
 */
class CinderDrakeAttackGoal extends Goal {
	private enum Phase {
		APPROACH,
		JAW_SNAP,
		TAIL_SWEEP,
		BREATH_CHARGE,
		BREATH_FIRE,
		DIVE_HOVER,
		DIVE_SLAM
	}

	private static final double MELEE_RANGE = 4.6;
	private static final double BREATH_MIN_RANGE = 5.5;
	private static final double BREATH_MAX_RANGE = 26.0;
	private static final double DIVE_MAX_RANGE = 24.0;

	private final AncientCinderDrake drake;
	private Phase phase = Phase.APPROACH;
	private int elapsed;
	private int meleeCooldown;
	private int tailCooldown;
	private int breathCooldown;
	private int diveCooldown;
	private int repathTicks;

	// Dive Slam flight state
	private double hoverTargetY;
	private Vec3 diveTargetPos = Vec3.ZERO;
	private boolean diveImpacted;

	CinderDrakeAttackGoal(AncientCinderDrake drake) {
		this.drake = drake;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return drake.isValidTarget(drake.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return phase != Phase.APPROACH || drake.isValidTarget(drake.getTarget());
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		phase = Phase.APPROACH;
		elapsed = 0;
		meleeCooldown = 6;
		tailCooldown = 40;
		breathCooldown = 55 + drake.getRandom().nextInt(40);
		diveCooldown = 80;
		repathTicks = 0;
		drake.setAggressive(true);
	}

	@Override
	public void stop() {
		phase = Phase.APPROACH;
		drake.setNoGravity(false);
		drake.setAction(AncientCinderDrake.ACTION_IDLE, 0);
		drake.getNavigation().stop();
		drake.setAggressive(false);
	}

	@Override
	public void tick() {
		LivingEntity target = drake.getTarget();
		ServerLevel level = getServerLevel(drake);

		meleeCooldown = Math.max(0, meleeCooldown - 1);
		tailCooldown = Math.max(0, tailCooldown - 1);
		breathCooldown = Math.max(0, breathCooldown - 1);
		diveCooldown = Math.max(0, diveCooldown - 1);

		if (phase != Phase.APPROACH && phase != Phase.DIVE_HOVER && phase != Phase.DIVE_SLAM) {
			drake.getNavigation().stop();
			if (target != null && phase != Phase.TAIL_SWEEP) {
				faceToward(target.position().subtract(drake.position()), 0.28f);
				drake.getLookControl().setLookAt(target, 35.0f, 35.0f);
			}
		}

		switch (phase) {
			case APPROACH -> tickApproach(level, target);
			case JAW_SNAP -> tickJawSnap(level, target);
			case TAIL_SWEEP -> tickTailSweep(level);
			case BREATH_CHARGE -> tickBreathCharge(level, target);
			case BREATH_FIRE -> tickBreathFire(level, target);
			case DIVE_HOVER -> tickDiveHover(level, target);
			case DIVE_SLAM -> tickDiveSlam(level);
		}
	}

	private void tickApproach(ServerLevel level, @Nullable LivingEntity target) {
		if (target == null) {
			return;
		}
		drake.getLookControl().setLookAt(target, 35.0f, 35.0f);
		double dist = drake.distanceTo(target);
		boolean sees = drake.getSensing().hasLineOfSight(target);

		// Phase 2 signature attack: Wing-Gust Dive Slam
		if (drake.isEnraged() && diveCooldown <= 0 && sees && dist <= DIVE_MAX_RANGE && drake.onGround()) {
			beginDiveHover(level, target);
			return;
		}

		// Close range: Molten Jaw Snap in front, or 360 Tail Sweep if flanked/behind or crowded
		if (dist <= MELEE_RANGE) {
			Vec3 toTarget = target.position().subtract(drake.position());
			Vec3 flatToTarget = new Vec3(toTarget.x, 0.0, toTarget.z);
			float yawRad = drake.yBodyRot * Mth.DEG_TO_RAD;
			Vec3 forward = new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad));
			double dot = flatToTarget.lengthSqr() > 1.0E-4 ? flatToTarget.normalize().dot(forward) : 1.0;

			int nearbyPlayers = level.getEntitiesOfClass(Player.class,
					drake.getBoundingBox().inflate(AncientCinderDrake.TAIL_SWEEP_RADIUS),
					drake::isValidTarget).size();

			if (tailCooldown <= 0 && (dot < 0.35 || nearbyPlayers >= 2 || (meleeCooldown <= 0 && drake.getRandom().nextInt(4) == 0))) {
				beginPhase(Phase.TAIL_SWEEP, AncientCinderDrake.ACTION_TAIL_SWEEP);
				return;
			}
			if (meleeCooldown <= 0) {
				beginPhase(Phase.JAW_SNAP, AncientCinderDrake.ACTION_JAW_SNAP);
				return;
			}
		}

		// Mid-to-long range: Cinder Breath Cone
		if (breathCooldown <= 0 && sees && dist >= BREATH_MIN_RANGE && dist <= BREATH_MAX_RANGE) {
			beginPhase(Phase.BREATH_CHARGE, AncientCinderDrake.ACTION_BREATH_CHARGE);
			level.playSound(null, drake.getX(), drake.getY(), drake.getZ(),
					SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.2f, 0.85f);
			return;
		}

		// Chase target aggressively
		if (--repathTicks <= 0) {
			repathTicks = 5 + drake.getRandom().nextInt(5);
			double speed = drake.isEnraged() ? 1.25 : 1.12;
			drake.getNavigation().moveTo(target, speed);
		}
	}

	private void tickJawSnap(ServerLevel level, @Nullable LivingEntity target) {
		elapsed++;
		drake.setAnimTimer(elapsed);
		if (elapsed == AncientCinderDrake.JAW_SNAP_HIT_TICK) {
			drake.performJawSnap(level, target);
		}
		if (elapsed >= AncientCinderDrake.JAW_SNAP_TICKS) {
			returnToApproach();
			meleeCooldown = drake.isEnraged() ? 10 : 14;
		}
	}

	private void tickTailSweep(ServerLevel level) {
		elapsed++;
		drake.setAnimTimer(elapsed);
		if (elapsed == AncientCinderDrake.TAIL_SWEEP_HIT_TICK) {
			drake.performTailSweep(level);
		}
		if (elapsed >= AncientCinderDrake.TAIL_SWEEP_TICKS) {
			returnToApproach();
			tailCooldown = drake.isEnraged() ? 55 : 75;
			meleeCooldown = Math.max(meleeCooldown, 12);
		}
	}

	private void tickBreathCharge(ServerLevel level, @Nullable LivingEntity target) {
		elapsed++;
		drake.setAnimTimer(elapsed);
		if (elapsed % 2 == 0) {
			drake.spawnBreathChargeParticles(level);
		}
		if (elapsed >= AncientCinderDrake.BREATH_CHARGE_TICKS) {
			beginPhase(Phase.BREATH_FIRE, AncientCinderDrake.ACTION_BREATH_FIRE);
		}
	}

	private void tickBreathFire(ServerLevel level, @Nullable LivingEntity target) {
		// Fire 5 swept Cinder Fireball bolts + flame cone (ticks 0, 5, 10, 15, 20)
		if (elapsed % 5 == 0 && elapsed < AncientCinderDrake.BREATH_FIRE_TICKS) {
			int sweepIdx = elapsed / 5;
			drake.fireBreathBolt(level, target, sweepIdx);
		}
		elapsed++;
		drake.setAnimTimer(elapsed);
		if (elapsed >= AncientCinderDrake.BREATH_FIRE_TICKS) {
			returnToApproach();
			breathCooldown = (drake.isEnraged() ? 100 : 135) + drake.getRandom().nextInt(45);
		}
	}

	private void beginDiveHover(ServerLevel level, LivingEntity target) {
		beginPhase(Phase.DIVE_HOVER, AncientCinderDrake.ACTION_DIVE_HOVER);
		drake.setNoGravity(true);
		hoverTargetY = drake.getY() + 4.2;
		diveTargetPos = target.position();
		diveImpacted = false;
		drake.performWingGust(level);
	}

	private void tickDiveHover(ServerLevel level, @Nullable LivingEntity target) {
		elapsed++;
		drake.setAnimTimer(elapsed);
		drake.getNavigation().stop();

		if (elapsed % 7 == 0) {
			level.playSound(null, drake.getX(), drake.getY(), drake.getZ(),
					SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 1.8f, 0.85f);
		}

		// Track target smoothly during ascent & first half of hover pause, then lock target point!
		if (target != null && target.isAlive()) {
			faceToward(target.position().subtract(drake.position()), 0.32f);
			drake.getLookControl().setLookAt(target, 40.0f, 40.0f);
			if (elapsed <= AncientCinderDrake.DIVE_ASCENT_TICKS + 10) {
				diveTargetPos = target.position();
			}
		}

		// Ascend to ~4.2 blocks above takeoff, then hover steadily for 16 ticks targeting the player
		double dy = hoverTargetY - drake.getY();
		double vy = elapsed <= AncientCinderDrake.DIVE_ASCENT_TICKS
				? Mth.clamp(dy * 0.25, -0.15, 0.48)
				: Mth.clamp(dy * 0.12, -0.08, 0.08) + Mth.sin(elapsed * 0.5f) * 0.03;
		drake.setDeltaMovement(0.0, vy, 0.0);
		drake.needsSync = true;

		if (elapsed > AncientCinderDrake.DIVE_ASCENT_TICKS) {
			drake.spawnDiveTargetRing(level, diveTargetPos);
		}

		if (elapsed >= AncientCinderDrake.DIVE_HOVER_TICKS) {
			// Launch into rapid dive slam!
			beginPhase(Phase.DIVE_SLAM, AncientCinderDrake.ACTION_DIVE_SLAM);
			drake.setNoGravity(false);
			Vec3 toImpact = diveTargetPos.subtract(drake.position());
			Vec3 horiz = new Vec3(toImpact.x, 0.0, toImpact.z);
			double dist = Math.min(horiz.length(), 16.0);
			Vec3 dir = horiz.lengthSqr() > 1.0E-4 ? horiz.normalize() : Vec3.directionFromRotation(0.0f, drake.yBodyRot);
			double horizSpeed = Mth.clamp(dist * 0.13, 0.45, 1.45);
			drake.setDeltaMovement(dir.x * horizSpeed, -1.15, dir.z * horizSpeed);
			drake.needsSync = true;
			level.playSound(null, drake.getX(), drake.getY(), drake.getZ(),
					SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.2f, 0.68f);
		}
	}

	private void tickDiveSlam(ServerLevel level) {
		elapsed++;
		drake.setAnimTimer(elapsed);

		if (!diveImpacted && (drake.onGround() || elapsed >= 14)) {
			diveImpacted = true;
			drake.setDeltaMovement(Vec3.ZERO);
			drake.performDiveCraterSlam(level);
		}

		if (diveImpacted && elapsed >= 18 || elapsed >= AncientCinderDrake.DIVE_SLAM_MAX_TICKS) {
			if (!diveImpacted) {
				drake.performDiveCraterSlam(level);
			}
			drake.setNoGravity(false);
			returnToApproach();
			diveCooldown = 145 + drake.getRandom().nextInt(65);
			meleeCooldown = 18;
		}
	}

	private void beginPhase(Phase next, byte action) {
		phase = next;
		elapsed = 0;
		drake.setAction(action, 0);
		drake.getNavigation().stop();
	}

	private void returnToApproach() {
		phase = Phase.APPROACH;
		elapsed = 0;
		drake.setAction(AncientCinderDrake.ACTION_IDLE, 0);
	}

	private void faceToward(Vec3 delta, float blend) {
		if (delta.horizontalDistanceSqr() < 1.0E-6) {
			return;
		}
		float targetYaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0f;
		drake.setYRot(Mth.rotLerp(blend, drake.getYRot(), targetYaw));
		drake.yBodyRot = drake.getYRot();
		drake.yHeadRot = drake.getYRot();
	}
}
