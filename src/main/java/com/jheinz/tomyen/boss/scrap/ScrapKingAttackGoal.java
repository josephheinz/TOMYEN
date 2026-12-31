package com.jheinz.tomyen.boss.scrap;

import java.util.EnumSet;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Combat AI state machine for {@link ScrapKing}:
 * <ul>
 * <li><b>Mallet Smash</b> (melee &le; 4.0 blocks): 16-tick overhead windup + furnace flare &rarr; slam shockwave &rarr;
 * 12-tick recovery.</li>
 * <li><b>Furnace Cinder Lob</b> (ranged 4.5&ndash;22 blocks): 18-tick furnace flare &rarr; 3 arcing slag bolts &rarr;
 * 10-tick recovery.</li>
 * <li><b>Scrap Spin (Phase 2 &lt;50% HP)</b> (within 7.5 blocks): 18-tick whirring windup &rarr; 24-tick 360° spinning
 * mallet advance &rarr; 36-tick dizzy overheat punish window.</li>
 * </ul>
 */
class ScrapKingAttackGoal extends Goal {
	private static final double SMASH_RANGE = 4.0;
	private static final double CINDER_MIN_RANGE = 4.5;
	private static final double CINDER_MAX_RANGE = 22.0;
	private static final double SPIN_TRIGGER_RANGE = 7.5;

	private final ScrapKing king;
	private int stateTimer;
	private int smashCooldown;
	private int cinderCooldown;
	private int spinCooldown;
	private int repathTicks;

	ScrapKingAttackGoal(ScrapKing king) {
		this.king = king;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return king.validTarget(king.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return king.getAttackState() != ScrapKing.STATE_IDLE || king.validTarget(king.getTarget());
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		stateTimer = 0;
		repathTicks = 0;
		smashCooldown = 10;
		cinderCooldown = 50 + king.getRandom().nextInt(30);
		spinCooldown = 40;
		king.setAggressive(true);
		king.setAttackState(ScrapKing.STATE_IDLE);
	}

	@Override
	public void stop() {
		stateTimer = 0;
		king.setAttackState(ScrapKing.STATE_IDLE);
		king.getNavigation().stop();
		king.setAggressive(false);
	}

	@Override
	public void tick() {
		ServerLevel level = getServerLevel(king);
		LivingEntity target = king.getTarget();

		if (smashCooldown > 0) {
			smashCooldown--;
		}
		if (cinderCooldown > 0) {
			cinderCooldown--;
		}
		if (spinCooldown > 0) {
			spinCooldown--;
		}

		byte state = king.getAttackState();
		if (state == ScrapKing.STATE_IDLE) {
			tickApproach(target);
			return;
		}

		stateTimer++;
		king.setAnimTimer(stateTimer);

		switch (state) {
			case ScrapKing.STATE_MALLET_SMASH -> tickMalletSmash(level, target);
			case ScrapKing.STATE_CINDER_LOB -> tickCinderLob(level, target);
			case ScrapKing.STATE_SCRAP_SPIN_WINDUP -> tickSpinWindup(level, target);
			case ScrapKing.STATE_SCRAP_SPIN -> tickSpinActive(level, target);
			case ScrapKing.STATE_DIZZY -> tickDizzy(level);
			default -> enterState(ScrapKing.STATE_IDLE);
		}
	}

	private void tickApproach(LivingEntity target) {
		if (!king.validTarget(target)) {
			return;
		}
		king.getLookControl().setLookAt(target, 30.0f, 30.0f);
		double dist = king.distanceTo(target);
		boolean sees = king.getSensing().hasLineOfSight(target);

		// Phase 2 signature: Scrap Spin when below 50% HP and within medium range
		if (king.isPhaseTwo() && spinCooldown <= 0 && dist <= SPIN_TRIGGER_RANGE && sees) {
			enterState(ScrapKing.STATE_SCRAP_SPIN_WINDUP);
			king.playSound(SoundEvents.GRINDSTONE_USE, 1.5f, 0.72f);
			return;
		}

		// Close range: Mallet Smash
		if (smashCooldown <= 0 && dist <= SMASH_RANGE) {
			enterState(ScrapKing.STATE_MALLET_SMASH);
			king.playSound(SoundEvents.PISTON_EXTEND, 1.3f, 0.65f);
			return;
		}

		// Mid / long range: Furnace Cinder Lob
		if (cinderCooldown <= 0 && sees && dist >= CINDER_MIN_RANGE && dist <= CINDER_MAX_RANGE) {
			enterState(ScrapKing.STATE_CINDER_LOB);
			king.playSound(SoundEvents.FURNACE_FIRE_CRACKLE, 1.6f, 0.85f);
			king.playSound(SoundEvents.BLAZE_AMBIENT, 1.1f, 0.75f);
			return;
		}

		// Lumbering march toward target
		if (dist > 2.4 && --repathTicks <= 0) {
			repathTicks = 5 + king.getRandom().nextInt(5);
			king.getNavigation().moveTo(target, king.isPhaseTwo() ? 1.12 : 1.0);
		}
	}

	private void tickMalletSmash(ServerLevel level, LivingEntity target) {
		king.getNavigation().stop();
		// Track target during early windup, lock facing just before slam so player can sidestep!
		if (target != null && stateTimer <= ScrapKing.SMASH_WINDUP_TICKS - 4) {
			faceTarget(target);
		}
		if (stateTimer <= ScrapKing.SMASH_WINDUP_TICKS && stateTimer % 3 == 0) {
			king.furnaceTelegraphParticles(level);
		}
		if (stateTimer == ScrapKing.SMASH_WINDUP_TICKS) {
			king.performMalletSmash(level);
		}
		if (stateTimer >= ScrapKing.SMASH_TOTAL_TICKS) {
			smashCooldown = king.isPhaseTwo() ? 22 + king.getRandom().nextInt(10) : 28 + king.getRandom().nextInt(12);
			enterState(ScrapKing.STATE_IDLE);
		}
	}

	private void tickCinderLob(ServerLevel level, LivingEntity target) {
		king.getNavigation().stop();
		if (target != null && stateTimer <= ScrapKing.CINDER_WINDUP_TICKS) {
			faceTarget(target);
		}
		if (stateTimer <= ScrapKing.CINDER_WINDUP_TICKS && stateTimer % 2 == 0) {
			king.furnaceTelegraphParticles(level);
		}
		if (stateTimer == ScrapKing.CINDER_WINDUP_TICKS) {
			king.performCinderLob(level, target);
		}
		if (stateTimer >= ScrapKing.CINDER_TOTAL_TICKS) {
			cinderCooldown = king.isPhaseTwo() ? 65 + king.getRandom().nextInt(30) : 80 + king.getRandom().nextInt(35);
			enterState(ScrapKing.STATE_IDLE);
		}
	}

	private void tickSpinWindup(ServerLevel level, LivingEntity target) {
		king.getNavigation().stop();
		if (target != null) {
			faceTarget(target);
		}
		if (stateTimer % 4 == 0) {
			king.furnaceTelegraphParticles(level);
			level.sendParticles(ParticleTypes.CRIT, king.getX(), king.getY() + 1.2, king.getZ(), 5, 0.7, 0.3, 0.7, 0.12);
		}
		if (stateTimer == 9) {
			king.playSound(SoundEvents.GRINDSTONE_USE, 1.5f, 0.95f);
		}
		if (stateTimer >= ScrapKing.SPIN_WINDUP_TICKS) {
			enterState(ScrapKing.STATE_SCRAP_SPIN);
			king.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.4f, 0.75f);
		}
	}

	private void tickSpinActive(ServerLevel level, LivingEntity target) {
		// Slowly drift toward target while spinning so player backs away cleanly
		if (target != null && target.isAlive()) {
			Vec3 diff = target.position().subtract(king.position());
			Vec3 flat = new Vec3(diff.x, 0.0, diff.z);
			if (flat.lengthSqr() > 0.25) {
				Vec3 step = flat.normalize().scale(0.15);
				king.setDeltaMovement(step.x, king.getDeltaMovement().y, step.z);
			}
		}
		if (stateTimer == 1 || stateTimer % 6 == 0) {
			king.performSpinSweep(level);
		}
		if (stateTimer >= ScrapKing.SPIN_ACTIVE_TICKS) {
			king.setDeltaMovement(0.0, king.getDeltaMovement().y, 0.0);
			king.playSound(SoundEvents.FIRE_EXTINGUISH, 1.4f, 0.7f);
			enterState(ScrapKing.STATE_DIZZY);
		}
	}

	private void tickDizzy(ServerLevel level) {
		king.getNavigation().stop();
		if (stateTimer % 4 == 0) {
			king.dizzySteamParticles(level);
		}
		if (stateTimer == 18) {
			king.playSound(SoundEvents.FIRE_EXTINGUISH, 0.9f, 0.85f);
		}
		if (stateTimer >= ScrapKing.DIZZY_TICKS) {
			spinCooldown = 140 + king.getRandom().nextInt(50);
			smashCooldown = Math.max(smashCooldown, 14);
			enterState(ScrapKing.STATE_IDLE);
		}
	}

	private void enterState(byte next) {
		stateTimer = 0;
		king.setAttackState(next);
		if (next != ScrapKing.STATE_IDLE) {
			king.getNavigation().stop();
		}
	}

	private void faceTarget(LivingEntity target) {
		Vec3 toward = target.position().subtract(king.position());
		if (toward.horizontalDistanceSqr() < 1.0E-6) {
			return;
		}
		float yaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0f;
		king.setYRot(Mth.rotLerp(0.32f, king.getYRot(), yaw));
		king.yBodyRot = king.getYRot();
		king.yHeadRot = king.getYRot();
		king.getLookControl().setLookAt(target, 30.0f, 30.0f);
	}
}
