package com.jheinz.tomyen.wyvern;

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
 * Ground + short-hop hybrid combat AI for all four {@link ElementalWyvern} variants.
 *
 * <p>Knuckle-walks aggressively on the ground so melee players can engage cleanly, weaves in occasional short
 * tactical wing-hops to close mid-range gaps, and executes each element's telegraphed signature ability without
 * any block griefing or boss bar clutter.
 */
public class WyvernAttackGoal extends Goal {
	private final ElementalWyvern wyvern;
	private int actionTicks;
	private int meleeCooldown;
	private int hopCooldown = 60;
	private int specialCooldown = 70;
	private int repathTicks;
	private boolean hitExecuted;
	private Vec3 lockedStrikePos = Vec3.ZERO;

	public WyvernAttackGoal(ElementalWyvern wyvern) {
		this.wyvern = wyvern;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return wyvern.isValidTarget(wyvern.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return wyvern.getAction() != ElementalWyvern.ACTION_IDLE || wyvern.isValidTarget(wyvern.getTarget());
	}

	@Override
	public void start() {
		repathTicks = 0;
		meleeCooldown = Math.min(meleeCooldown, 12);
		specialCooldown = Math.max(specialCooldown, 45);
	}

	@Override
	public void stop() {
		wyvern.setAction(ElementalWyvern.ACTION_IDLE, 0);
		wyvern.getNavigation().stop();
		actionTicks = 0;
		hitExecuted = false;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (!(wyvern.level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity target = wyvern.getTarget();
		if (meleeCooldown > 0) meleeCooldown--;
		if (hopCooldown > 0) hopCooldown--;
		if (specialCooldown > 0) specialCooldown--;

		byte action = wyvern.getAction();
		if (action != ElementalWyvern.ACTION_IDLE) {
			tickAction(level, target, action);
			return;
		}

		if (!wyvern.isValidTarget(target)) {
			wyvern.getNavigation().stop();
			return;
		}

		wyvern.getLookControl().setLookAt(target, 30.0f, 30.0f);
		double distSq = wyvern.distanceToSqr(target);
		double dist = Math.sqrt(distSq);
		boolean hasSight = wyvern.getSensing().hasLineOfSight(target);

		// 1) Element-specific signature special when off cooldown
		if (specialCooldown <= 0 && hasSight && canStartSpecial(dist)) {
			startSpecial(level, target);
			return;
		}

		// 2) Close-range knuckle-bite / swipe melee attack
		double meleeRange = wyvern.getElement() == WyvernElement.EARTH ? 3.8 : 3.5;
		if (meleeCooldown <= 0 && dist <= meleeRange) {
			startMelee();
			return;
		}

		// 3) Short tactical wing-hop to close mid-range gaps cleanly on ground
		if (hopCooldown <= 0 && wyvern.onGround() && hasSight && dist >= 5.5 && dist <= 13.0) {
			startWingHop(level, target);
			return;
		}

		// 4) Ground knuckle-walk pursuit
		if (--repathTicks <= 0) {
			repathTicks = dist > 14.0 ? 10 : 5;
			wyvern.getNavigation().moveTo(target, 1.15);
		}
	}

	private boolean canStartSpecial(double dist) {
		return switch (wyvern.getElement()) {
			case EARTH -> dist <= 6.2; // Boulder-tail seismic slam
			case FIRE, ICE -> dist >= 3.2 && dist <= 18.0; // Breath / shard volley
			case LIGHTNING -> dist >= 3.0 && dist <= 17.0; // Telegraphed electric arc-bolt
		};
	}

	private void startMelee() {
		wyvern.getNavigation().stop();
		actionTicks = 0;
		hitExecuted = false;
		wyvern.setAction(ElementalWyvern.ACTION_MELEE, 0);
	}

	private void startWingHop(ServerLevel level, LivingEntity target) {
		wyvern.getNavigation().stop();
		actionTicks = 0;
		hitExecuted = false;
		wyvern.setAction(ElementalWyvern.ACTION_WING_HOP, 0);
		hopCooldown = wyvern.getElement() == WyvernElement.LIGHTNING ? 75 : 105;

		Vec3 toward = target.position().subtract(wyvern.position());
		Vec3 horiz = new Vec3(toward.x, 0.0, toward.z);
		double len = horiz.length();
		Vec3 dir = len > 0.05 ? horiz.scale(1.0 / len) : Vec3.directionFromRotation(0.0f, wyvern.getYRot());
		double leapSpeed = Mth.clamp(len * 0.11, 0.55, 0.95);
		wyvern.setDeltaMovement(dir.x * leapSpeed, 0.62, dir.z * leapSpeed);
		wyvern.needsSync = true;

		level.playSound(null, wyvern.getX(), wyvern.getY(), wyvern.getZ(),
				SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 1.35f, 1.05f);
		level.sendParticles(ParticleTypes.CLOUD, wyvern.getX(), wyvern.getY() + 0.4, wyvern.getZ(),
				10, 0.6, 0.15, 0.6, 0.06);
	}

	private void startSpecial(ServerLevel level, LivingEntity target) {
		wyvern.getNavigation().stop();
		actionTicks = 0;
		hitExecuted = false;
		wyvern.setAction(ElementalWyvern.ACTION_SPECIAL_WINDUP, 0);
		lockedStrikePos = target.position();

		if (wyvern.getElement() == WyvernElement.LIGHTNING) {
			level.playSound(null, lockedStrikePos.x, lockedStrikePos.y, lockedStrikePos.z,
					SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.85f, 1.65f);
		} else if (wyvern.getElement() == WyvernElement.EARTH) {
			level.playSound(null, wyvern.getX(), wyvern.getY(), wyvern.getZ(),
					SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.1f, 0.72f);
		} else {
			level.playSound(null, wyvern.getX(), wyvern.getY(), wyvern.getZ(),
					SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.0f,
					wyvern.getElement() == WyvernElement.ICE ? 1.25f : 0.95f);
		}
	}

	private void tickAction(ServerLevel level, LivingEntity target, byte action) {
		actionTicks++;
		wyvern.setAnimTimer(actionTicks);

		if (target != null && target.isAlive()) {
			wyvern.getLookControl().setLookAt(target, 35.0f, 35.0f);
		}

		switch (action) {
			case ElementalWyvern.ACTION_MELEE -> {
				if (!hitExecuted && actionTicks >= ElementalWyvern.MELEE_HIT_TICK) {
					hitExecuted = true;
					wyvern.performMeleeStrike(level, target);
				}
				if (actionTicks >= ElementalWyvern.MELEE_TICKS) {
					meleeCooldown = wyvern.getElement() == WyvernElement.LIGHTNING ? 16 : 22;
					finishAction();
				}
			}
			case ElementalWyvern.ACTION_WING_HOP -> {
				if (actionTicks > 6 && (wyvern.onGround() || actionTicks >= ElementalWyvern.HOP_MAX_TICKS)) {
					// Earth wyvern gives a small knuckle-thud on hop landing
					if (wyvern.getElement() == WyvernElement.EARTH && wyvern.onGround()) {
						wyvern.spawnLandingDust(level, 12);
					}
					finishAction();
				}
			}
			case ElementalWyvern.ACTION_SPECIAL_WINDUP -> {
				int windupLen = wyvern.specialWindupTicks();
				// Lightning tracks target gently for the first 8 ticks, then locks the ground telegraph cleanly!
				if (wyvern.getElement() == WyvernElement.LIGHTNING && target != null && target.isAlive() && actionTicks <= 8) {
					lockedStrikePos = target.position();
				}
				wyvern.spawnSpecialWindupParticles(level, lockedStrikePos, actionTicks);
				if (actionTicks >= windupLen) {
					actionTicks = 0;
					hitExecuted = false;
					wyvern.setAction(ElementalWyvern.ACTION_SPECIAL_EXEC, 0);
				}
			}
			case ElementalWyvern.ACTION_SPECIAL_EXEC -> {
				switch (wyvern.getElement()) {
					case EARTH -> {
						if (!hitExecuted && actionTicks >= 4) {
							hitExecuted = true;
							wyvern.performEarthSeismicSlam(level);
						}
						if (actionTicks >= 16) {
							specialCooldown = 110;
							finishAction();
						}
					}
					case FIRE, ICE -> {
						if (actionTicks == 2 || actionTicks == 7 || actionTicks == 12) {
							int volleyIndex = (actionTicks - 2) / 5; // 0, 1, 2
							wyvern.fireElementalVolleyBolt(level, target, volleyIndex);
						}
						if (actionTicks >= 18) {
							specialCooldown = 105;
							finishAction();
						}
					}
					case LIGHTNING -> {
						if (!hitExecuted && actionTicks >= 2) {
							hitExecuted = true;
							wyvern.performLightningArcBolt(level, lockedStrikePos);
						}
						if (actionTicks >= 12) {
							specialCooldown = 95;
							finishAction();
						}
					}
				}
			}
			default -> finishAction();
		}
	}

	private void finishAction() {
		wyvern.setAction(ElementalWyvern.ACTION_IDLE, 0);
		actionTicks = 0;
		hitExecuted = false;
	}
}
