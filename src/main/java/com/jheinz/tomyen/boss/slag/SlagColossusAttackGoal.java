package com.jheinz.tomyen.boss.slag;

import java.util.EnumSet;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Combat AI state machine for {@link SlagColossus}.
 *
 * <p>Cycles cleanly between heavy melee club-fist blows and its 3 signature telegraphed boss attacks:
 * <ol>
 *   <li><b>Seismic Fist Slam</b> (close/mid range, 20-tick overhead windup -> 5-block seismic tremor)</li>
 *   <li><b>Crude Oil Glob Toss</b> (mid/long range, non-griefing burning crude-oil splash puddle)</li>
 *   <li><b>Molten Overpressure</b> (Phase 2 &lt;50% HP, 24-tick white-hot hunch -> radial ember burst + 5s speed surge)</li>
 * </ol>
 */
class SlagColossusAttackGoal extends Goal {
	private static final double MELEE_RANGE = 3.2;
	private static final double SLAM_TRIGGER_RANGE = 5.2;
	private static final double OIL_TOSS_MIN_RANGE = 4.5;
	private static final double OIL_TOSS_MAX_RANGE = 22.0;

	private final SlagColossus boss;
	private int meleeCooldown;
	private int slamCooldown;
	private int tossCooldown;
	private int overpressureCooldown;
	private int repathTicks;

	SlagColossusAttackGoal(SlagColossus boss) {
		this.boss = boss;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return boss.isValidTarget(boss.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return boss.getAttackState() != SlagColossus.STATE_IDLE || boss.isValidTarget(boss.getTarget());
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		meleeCooldown = 0;
		slamCooldown = 50;
		tossCooldown = 35;
		overpressureCooldown = 0;
		repathTicks = 0;
		boss.setAggressive(true);
	}

	@Override
	public void stop() {
		boss.setAttackState(SlagColossus.STATE_IDLE);
		boss.getNavigation().stop();
		boss.setAggressive(false);
	}

	@Override
	public void tick() {
		LivingEntity target = boss.getTarget();
		ServerLevel level = getServerLevel(boss);

		meleeCooldown = Math.max(0, meleeCooldown - 1);
		slamCooldown = Math.max(0, slamCooldown - 1);
		tossCooldown = Math.max(0, tossCooldown - 1);
		overpressureCooldown = Math.max(0, overpressureCooldown - 1);

		byte state = boss.getAttackState();
		if (state != SlagColossus.STATE_IDLE) {
			boss.getNavigation().stop();
			if (target != null) {
				faceToward(target.position().subtract(boss.position()));
				boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
			}
			int elapsed = boss.getAnimTimer() + 1;
			boss.setAnimTimer(elapsed);

			switch (state) {
				case SlagColossus.STATE_MELEE -> tickMelee(level, target, elapsed);
				case SlagColossus.STATE_SEISMIC_SLAM -> tickSeismicSlam(level, elapsed);
				case SlagColossus.STATE_OIL_TOSS -> tickOilToss(level, target, elapsed);
				case SlagColossus.STATE_OVERPRESSURE -> tickOverpressure(level, elapsed);
				default -> boss.setAttackState(SlagColossus.STATE_IDLE);
			}
			return;
		}

		if (!boss.isValidTarget(target)) {
			return;
		}

		boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
		double dist = boss.distanceTo(target);
		boolean sees = boss.getSensing().hasLineOfSight(target);

		// Priority 1: Phase 2 Molten Overpressure (<50% HP) — triggers immediately once on Phase 2 entry, then on cooldown!
		if (boss.isPhaseTwo() && !boss.isSurged() && (!boss.hasTriggeredPhaseTwo() || overpressureCooldown <= 0)) {
			boss.markPhaseTwoTriggered();
			boss.setAttackState(SlagColossus.STATE_OVERPRESSURE);
			boss.getNavigation().stop();
			level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
					SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.4f, 0.55f);
			return;
		}

		// Priority 2: Seismic Fist Slam when target is inside tremor range
		if (slamCooldown <= 0 && dist <= SLAM_TRIGGER_RANGE) {
			boss.setAttackState(SlagColossus.STATE_SEISMIC_SLAM);
			boss.getNavigation().stop();
			level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
					SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.1f, 0.55f);
			return;
		}

		// Priority 3: Heavy melee club-fist smash
		if (meleeCooldown <= 0 && dist <= MELEE_RANGE) {
			boss.setAttackState(SlagColossus.STATE_MELEE);
			boss.getNavigation().stop();
			return;
		}

		// Priority 4: Crude Oil Glob Toss at mid/long range
		if (tossCooldown <= 0 && sees && dist >= OIL_TOSS_MIN_RANGE && dist <= OIL_TOSS_MAX_RANGE) {
			boss.setAttackState(SlagColossus.STATE_OIL_TOSS);
			boss.getNavigation().stop();
			return;
		}

		// Approach relentlessly (faster when Phase 2 Overpressure speed surge is active!)
		if (--repathTicks <= 0) {
			repathTicks = 4 + boss.getRandom().nextInt(5);
			double speedScale = boss.isSurged() ? 1.25 : 1.05;
			boss.getNavigation().moveTo(target, speedScale);
		}
	}

	private void tickMelee(ServerLevel level, LivingEntity target, int elapsed) {
		if (elapsed == SlagColossus.MELEE_HIT_TICK) {
			boss.performMeleeHit(level, target);
		}
		if (elapsed >= SlagColossus.MELEE_TICKS) {
			boss.setAttackState(SlagColossus.STATE_IDLE);
			meleeCooldown = boss.isSurged() ? 8 : 14;
		}
	}

	private void tickSeismicSlam(ServerLevel level, int elapsed) {
		if (elapsed < SlagColossus.SLAM_WINDUP_TICKS && elapsed % 4 == 0) {
			// Fissures flare during the 20-tick overhead fist raise
			level.sendParticles(ParticleTypes.LAVA, boss.getX(), boss.getY() + 1.9, boss.getZ(), 4, 0.7, 0.5, 0.7, 0.06);
		}
		if (elapsed == SlagColossus.SLAM_WINDUP_TICKS) {
			boss.executeSeismicSlam(level);
		}
		if (elapsed >= SlagColossus.SLAM_TOTAL_TICKS) {
			boss.setAttackState(SlagColossus.STATE_IDLE);
			slamCooldown = (boss.isSurged() ? 85 : 120) + boss.getRandom().nextInt(40);
			meleeCooldown = 10;
		}
	}

	private void tickOilToss(ServerLevel level, LivingEntity target, int elapsed) {
		if (elapsed == SlagColossus.TOSS_RELEASE_TICK && boss.isValidTarget(target)) {
			boss.throwCrudeOilGlob(level, target);
		}
		if (elapsed >= SlagColossus.TOSS_TOTAL_TICKS) {
			boss.setAttackState(SlagColossus.STATE_IDLE);
			tossCooldown = (boss.isPhaseTwo() ? 75 : 100) + boss.getRandom().nextInt(40);
		}
	}

	private void tickOverpressure(ServerLevel level, int elapsed) {
		if (elapsed < SlagColossus.OVERPRESSURE_CHARGE_TICKS && elapsed % 3 == 0) {
			level.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY(0.55), boss.getZ(), 6, 0.85, 0.7, 0.85, 0.05);
			level.sendParticles(ParticleTypes.LAVA, boss.getX(), boss.getY(0.7), boss.getZ(), 3, 0.6, 0.5, 0.6, 0.04);
		}
		if (elapsed == SlagColossus.OVERPRESSURE_CHARGE_TICKS) {
			boss.releaseMoltenOverpressure(level);
		}
		if (elapsed >= SlagColossus.OVERPRESSURE_TOTAL_TICKS) {
			boss.setAttackState(SlagColossus.STATE_IDLE);
			// 5-second surge + ~12-16s cool-down before next Overpressure
			overpressureCooldown = SlagColossus.OVERPRESSURE_SURGE_TICKS + 240 + boss.getRandom().nextInt(80);
			slamCooldown = Math.min(slamCooldown, 35);
		}
	}

	private void faceToward(Vec3 delta) {
		if (delta.horizontalDistanceSqr() < 1.0E-6) {
			return;
		}
		float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0f;
		boss.setYRot(Mth.rotLerp(0.32f, boss.getYRot(), yaw));
		boss.yBodyRot = boss.getYRot();
		boss.yHeadRot = boss.getYRot();
	}
}
