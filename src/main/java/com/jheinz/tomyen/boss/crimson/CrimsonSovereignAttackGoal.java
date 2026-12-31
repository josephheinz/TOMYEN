package com.jheinz.tomyen.boss.crimson;

import java.util.EnumSet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Hovering combat controller for The Crimson Sovereign:
 * smoothly orbits and tracks its target while executing three clearly telegraphed attacks:
 * Blood Sigil Barrage, Bat-Swarm Blink + Crimson Claw Slash, and Phase 2 Sanguine Nova.
 */
class CrimsonSovereignAttackGoal extends Goal {
	private final CrimsonSovereign boss;

	private byte activeAction = CrimsonSovereign.ACTION_IDLE;
	private int actionTick;
	private int globalCooldown = 30;
	private int barrageCooldown;
	private int blinkCooldown = 40;
	private int novaCooldown = 20;
	private int orbitDir = 1;
	private int orbitSwitchTimer = 60;

	CrimsonSovereignAttackGoal(CrimsonSovereign boss) {
		this.boss = boss;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return boss.isValidTarget(boss.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return activeAction != CrimsonSovereign.ACTION_IDLE || boss.isValidTarget(boss.getTarget());
	}

	@Override
	public void stop() {
		activeAction = CrimsonSovereign.ACTION_IDLE;
		actionTick = 0;
		boss.setActionState(CrimsonSovereign.ACTION_IDLE, 0);
		boss.setDesiredHoverHeight(1.65);
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (!(boss.level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity target = boss.getTarget();
		if (target != null && target.isAlive()) {
			boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
			faceTarget(target);
		}

		if (globalCooldown > 0) globalCooldown--;
		if (barrageCooldown > 0) barrageCooldown--;
		if (blinkCooldown > 0) blinkCooldown--;
		if (novaCooldown > 0) novaCooldown--;
		if (--orbitSwitchTimer <= 0) {
			orbitSwitchTimer = 60 + boss.getRandom().nextInt(60);
			orbitDir = -orbitDir;
		}

		// Currently performing an active telegraphed attack
		if (activeAction != CrimsonSovereign.ACTION_IDLE) {
			tickActiveAction(level, target);
			return;
		}

		if (!boss.isValidTarget(target)) {
			return;
		}

		// Smoothly orbit & maintain mid-range hover distance (6..11 blocks)
		steerHoverOrbit(target);

		if (globalCooldown > 0) {
			return;
		}

		double distSq = boss.distanceToSqr(target);
		boolean phase2 = boss.isPhase2();

		// Priority 1 (Phase 2): Sanguine Nova when off cooldown and within 12 blocks
		if (phase2 && novaCooldown == 0 && distSq <= 12.0 * 12.0) {
			startAction(CrimsonSovereign.ACTION_NOVA_CHARGE);
			novaCooldown = 200;
			globalCooldown = 24;
			return;
		}

		// Priority 2: Bat-Swarm Blink + Claw Slash (works great at close-to-mid range 3..16 blocks)
		if (blinkCooldown == 0 && distSq >= 3.0 * 3.0 && distSq <= 18.0 * 18.0) {
			startAction(CrimsonSovereign.ACTION_BLINK_WINDUP);
			blinkCooldown = phase2 ? 115 : 145;
			globalCooldown = 20;
			return;
		}

		// Priority 3: Blood Sigil Barrage (range 4..28 blocks)
		if (barrageCooldown == 0 && distSq <= 28.0 * 28.0) {
			startAction(CrimsonSovereign.ACTION_BARRAGE_CHARGE);
			barrageCooldown = phase2 ? 62 : 82;
			globalCooldown = 18;
			return;
		}

		// Fallback close-range claw slash if target rushes into melee range
		if (distSq <= 3.4 * 3.4) {
			startAction(CrimsonSovereign.ACTION_CLAW_SLASH);
			globalCooldown = 24;
		}
	}

	private void startAction(byte action) {
		activeAction = action;
		actionTick = 0;
		boss.setActionState(action, 0);
	}

	private void tickActiveAction(ServerLevel level, LivingEntity target) {
		actionTick++;
		boss.setActionState(activeAction, actionTick);

		switch (activeAction) {
			case CrimsonSovereign.ACTION_BARRAGE_CHARGE -> {
				boss.setDesiredHoverHeight(1.9);
				boss.emitBarrageTelegraph(level, actionTick);
				if (actionTick >= CrimsonSovereign.BARRAGE_CHARGE_TICKS) {
					if (boss.isValidTarget(target)) {
						boss.fireBloodSigilBarrage(level, target);
					}
					startAction(CrimsonSovereign.ACTION_BARRAGE_FIRE);
				}
			}
			case CrimsonSovereign.ACTION_BARRAGE_FIRE -> {
				if (actionTick >= CrimsonSovereign.BARRAGE_FIRE_TICKS) {
					finishAction();
				}
			}
			case CrimsonSovereign.ACTION_BLINK_WINDUP -> {
				boss.setDesiredHoverHeight(1.5);
				if (actionTick >= CrimsonSovereign.BLINK_WINDUP_TICKS) {
					if (boss.isValidTarget(target)) {
						boss.performBatSwarmBlink(level, target);
						startAction(CrimsonSovereign.ACTION_CLAW_SLASH);
					} else {
						finishAction();
					}
				}
			}
			case CrimsonSovereign.ACTION_CLAW_SLASH -> {
				boss.setDesiredHoverHeight(1.25);
				if (actionTick == CrimsonSovereign.CLAW_HIT_TICK) {
					boss.executeCrimsonClawSlash(level);
				}
				if (actionTick >= CrimsonSovereign.CLAW_SLASH_TICKS) {
					finishAction();
				}
			}
			case CrimsonSovereign.ACTION_NOVA_CHARGE -> {
				boss.setDesiredHoverHeight(2.85);
				// Drift gently toward target during charge
				if (target != null && target.isAlive()) {
					Vec3 delta = new Vec3(target.getX() - boss.getX(), 0.0, target.getZ() - boss.getZ());
					if (delta.lengthSqr() > 4.0) {
						Vec3 step = delta.normalize().scale(0.08);
						Vec3 vel = boss.getDeltaMovement();
						boss.setDeltaMovement(vel.x * 0.8 + step.x, vel.y, vel.z * 0.8 + step.z);
					}
				}
				boss.emitNovaWarningRing(level, actionTick);
				if (actionTick >= CrimsonSovereign.NOVA_CHARGE_TICKS) {
					boss.detonateSanguineNova(level);
					startAction(CrimsonSovereign.ACTION_NOVA_RELEASE);
				}
			}
			case CrimsonSovereign.ACTION_NOVA_RELEASE -> {
				boss.setDesiredHoverHeight(2.0);
				if (actionTick >= CrimsonSovereign.NOVA_RELEASE_TICKS) {
					finishAction();
				}
			}
			default -> finishAction();
		}
	}

	private void finishAction() {
		activeAction = CrimsonSovereign.ACTION_IDLE;
		actionTick = 0;
		boss.setActionState(CrimsonSovereign.ACTION_IDLE, 0);
		boss.setDesiredHoverHeight(1.65);
	}

	private void steerHoverOrbit(LivingEntity target) {
		Vec3 toTarget = new Vec3(target.getX() - boss.getX(), 0.0, target.getZ() - boss.getZ());
		double dist = toTarget.length();
		if (dist < 1.0E-4) {
			return;
		}
		Vec3 radial = toTarget.scale(1.0 / dist);
		Vec3 tangent = new Vec3(-radial.z * orbitDir, 0.0, radial.x * orbitDir);

		double radialWeight;
		if (dist > 10.5) {
			radialWeight = 1.0;
		} else if (dist < 5.5) {
			radialWeight = -0.65;
		} else {
			radialWeight = 0.15;
		}

		double speed = boss.isPhase2() ? 0.28 : 0.23;
		Vec3 move = radial.scale(radialWeight).add(tangent.scale(0.85)).normalize().scale(speed);
		Vec3 vel = boss.getDeltaMovement();
		boss.setDeltaMovement(Mth.lerp(0.22, vel.x, move.x), vel.y, Mth.lerp(0.22, vel.z, move.z));
		boss.setDesiredHoverHeight(1.55 + 0.3 * Mth.sin(boss.tickCount * 0.05f));
	}

	private void faceTarget(LivingEntity target) {
		double dx = target.getX() - boss.getX();
		double dz = target.getZ() - boss.getZ();
		float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
		float yaw = Mth.approachDegrees(boss.getYRot(), desiredYaw, 18.0f);
		boss.setYRot(yaw);
		boss.yBodyRot = yaw;
		boss.yHeadRot = yaw;
	}
}
