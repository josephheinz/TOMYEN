package com.jheinz.tomyen.boss.overlord;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Combat AI state machine for the {@link SkullcraneOverlord}.
 *
 * <p>Cycles cleanly between approaching on its caterpillar treads and its 3 readable telegraphed attacks:
 * <ul>
 *   <li><b>Twin Servo Claw Slam</b> when target is within {@value SkullcraneOverlord#CLAW_SLAM_REACH} blocks;</li>
 *   <li><b>Optic Red-Laser Sweep</b> (20-tick targeting charge + 3-shot crimson laser burst) at mid-to-long range;</li>
 *   <li><b>Overdrive Siren Barrage</b> (Phase 2 &lt;50% HP): siren alarm + exhaust steam + summons up to 2 Skullcrane
 *       drones (capped at 3 nearby) + high-speed tread charge.</li>
 * </ul>
 */
class OverlordAttackGoal extends Goal {
	private enum Phase { APPROACH, CLAW_SLAM, LASER_CHARGE, LASER_FIRE, OVERDRIVE }

	private final SkullcraneOverlord overlord;
	private Phase phase = Phase.APPROACH;
	private int elapsed;
	private int clawCooldown;
	private int laserCooldown;
	private int overdriveCooldown;
	private int repathTicks;
	private final Set<UUID> rammedThisCharge = new HashSet<>();

	OverlordAttackGoal(SkullcraneOverlord overlord) {
		this.overlord = overlord;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return overlord.isValidTarget(overlord.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return phase != Phase.APPROACH || overlord.isValidTarget(overlord.getTarget());
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		phase = Phase.APPROACH;
		elapsed = 0;
		clawCooldown = 10;
		laserCooldown = 45;
		overdriveCooldown = 30;
		repathTicks = 0;
		overlord.setAggressive(true);
		overlord.setAttackState(SkullcraneOverlord.STATE_IDLE, 0);
	}

	@Override
	public void stop() {
		phase = Phase.APPROACH;
		elapsed = 0;
		rammedThisCharge.clear();
		overlord.setAttackState(SkullcraneOverlord.STATE_IDLE, 0);
		overlord.getNavigation().stop();
		overlord.setAggressive(false);
	}

	@Override
	public void tick() {
		LivingEntity target = overlord.getTarget();
		ServerLevel level = getServerLevel(overlord);
		clawCooldown = Math.max(0, clawCooldown - 1);
		laserCooldown = Math.max(0, laserCooldown - 1);
		overdriveCooldown = Math.max(0, overdriveCooldown - 1);

		if (phase != Phase.APPROACH) {
			overlord.getNavigation().stop();
			if (target != null) {
				float turnRate = phase == Phase.OVERDRIVE && elapsed >= SkullcraneOverlord.OVERDRIVE_CHARGE_START ? 0.14f : 0.32f;
				faceToward(target.position().subtract(overlord.position()), turnRate);
				overlord.getLookControl().setLookAt(target, 30.0f, 30.0f);
			}
		}

		switch (phase) {
			case APPROACH -> tickApproach(level, target);
			case CLAW_SLAM -> tickClawSlam(level);
			case LASER_CHARGE -> tickLaserCharge(level, target);
			case LASER_FIRE -> tickLaserFire(level, target);
			case OVERDRIVE -> tickOverdrive(level, target);
		}
	}

	private void tickApproach(ServerLevel level, LivingEntity target) {
		if (!overlord.isValidTarget(target)) {
			return;
		}
		overlord.getLookControl().setLookAt(target, 30.0f, 30.0f);
		double dist = overlord.distanceTo(target);
		boolean sees = overlord.getSensing().hasLineOfSight(target);

		// Immediate Overdrive Siren Barrage when dropping below 50% HP, or periodically in Phase 2
		if (overlord.consumePhaseTwoBurstTrigger()
				|| (overlord.isPhaseTwo() && overdriveCooldown <= 0 && dist <= 22.0)) {
			begin(Phase.OVERDRIVE, SkullcraneOverlord.STATE_OVERDRIVE_BARRAGE);
			rammedThisCharge.clear();
			return;
		}

		// Close range: Twin Servo Claw Slam
		if (clawCooldown <= 0 && dist <= SkullcraneOverlord.CLAW_SLAM_REACH) {
			begin(Phase.CLAW_SLAM, SkullcraneOverlord.STATE_CLAW_SLAM);
			overlord.playSound(SoundEvents.PISTON_EXTEND, 1.0f, 0.72f);
			return;
		}

		// Mid-to-long range: Optic Red-Laser Sweep
		if (laserCooldown <= 0 && sees && dist >= SkullcraneOverlord.LASER_MIN_RANGE && dist <= SkullcraneOverlord.LASER_MAX_RANGE) {
			begin(Phase.LASER_CHARGE, SkullcraneOverlord.STATE_LASER_CHARGE);
			return;
		}

		// Advance on caterpillar treads
		if (--repathTicks <= 0) {
			repathTicks = 5 + overlord.getRandom().nextInt(5);
			double speedMod = overlord.isPhaseTwo() ? 1.25 : 1.05;
			overlord.getNavigation().moveTo(target, speedMod);
		}
	}

	private void tickClawSlam(ServerLevel level) {
		overlord.setAnimTimer(elapsed);
		if (elapsed == SkullcraneOverlord.CLAW_SLAM_HIT_TICK) {
			overlord.performClawSlam(level);
		}
		elapsed++;
		if (elapsed >= SkullcraneOverlord.CLAW_SLAM_TICKS) {
			returnToIdle();
			clawCooldown = overlord.isPhaseTwo() ? 22 : 32;
		}
	}

	private void tickLaserCharge(ServerLevel level, LivingEntity target) {
		overlord.setAnimTimer(elapsed);
		overlord.emitLaserChargeBeam(level, target, elapsed);
		elapsed++;
		if (elapsed >= SkullcraneOverlord.LASER_CHARGE_TICKS) {
			begin(Phase.LASER_FIRE, SkullcraneOverlord.STATE_LASER_FIRE);
		}
	}

	private void tickLaserFire(ServerLevel level, LivingEntity target) {
		overlord.setAnimTimer(elapsed);
		// 3-shot sweeping crimson laser burst at ticks 2, 8, and 14
		if (elapsed == 2) {
			overlord.fireLaserShot(level, target, -5.0f);
		} else if (elapsed == 8) {
			overlord.fireLaserShot(level, target, 0.0f);
		} else if (elapsed == 14) {
			overlord.fireLaserShot(level, target, 5.0f);
		}
		elapsed++;
		if (elapsed >= SkullcraneOverlord.LASER_FIRE_TICKS) {
			returnToIdle();
			laserCooldown = overlord.isPhaseTwo() ? 75 : 105;
		}
	}

	private void tickOverdrive(ServerLevel level, LivingEntity target) {
		overlord.setAnimTimer(elapsed);
		if (elapsed < SkullcraneOverlord.OVERDRIVE_CHARGE_START) {
			overlord.emitOverdriveSirenPulse(level, elapsed);
			if (elapsed == SkullcraneOverlord.OVERDRIVE_SUMMON_TICK) {
				overlord.summonDroneReinforcements(level, target);
			}
		} else if (elapsed < SkullcraneOverlord.OVERDRIVE_CHARGE_END) {
			overlord.performOverdriveChargeStep(level, target, rammedThisCharge);
		}
		elapsed++;
		if (elapsed >= SkullcraneOverlord.OVERDRIVE_TICKS) {
			rammedThisCharge.clear();
			returnToIdle();
			overdriveCooldown = 190 + overlord.getRandom().nextInt(60);
			clawCooldown = Math.max(clawCooldown, 14);
		}
	}

	private void begin(Phase next, byte syncedState) {
		phase = next;
		elapsed = 0;
		overlord.setAttackState(syncedState, 0);
		overlord.getNavigation().stop();
	}

	private void returnToIdle() {
		phase = Phase.APPROACH;
		elapsed = 0;
		overlord.setAttackState(SkullcraneOverlord.STATE_IDLE, 0);
	}

	private void faceToward(Vec3 delta, float rate) {
		if (delta.horizontalDistanceSqr() < 1.0E-6) {
			return;
		}
		float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0f;
		overlord.setYRot(Mth.rotLerp(rate, overlord.getYRot(), yaw));
		overlord.yBodyRot = overlord.getYRot();
		overlord.yHeadRot = overlord.getYRot();
	}
}
