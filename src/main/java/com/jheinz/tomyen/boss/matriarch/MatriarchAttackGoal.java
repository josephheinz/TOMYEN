package com.jheinz.tomyen.boss.matriarch;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;

/**
 * Combat AI for the {@link DreadCatfishMatriarch}, orchestrating her 3 readable attacks
 * both underwater and ashore:
 * <ol>
 *   <li><b>Abyssal Jaw Lunge</b>: 14-tick jaw-open cyan-flare windup -&gt; forward snapping lunge bite + knockback.</li>
 *   <li><b>Lure Pulse &amp; Brine Spray</b>: 18-tick bright lantern flash pulling/dazing targets -&gt; 3-bolt brine fan.</li>
 *   <li><b>Maelstrom Surge (Phase 2 &lt;50% HP)</b>: 24-tick spinning vortex -&gt; 6-block upward shockwave.</li>
 * </ol>
 */
public class MatriarchAttackGoal extends Goal {
	private static final float LUNGE_BITE_DAMAGE = 14.0f;
	private static final DustParticleOptions CYAN_DUST = new DustParticleOptions(0x46F8FF, 1.4f);

	private final DreadCatfishMatriarch boss;
	private int lungeCooldown = 25;
	private int brineCooldown = 45;
	private int maelstromCooldown = 40;
	private int pathDelay = 0;
	private Vec3 lungeDir = Vec3.ZERO;
	private boolean lungeHit = false;
	private boolean lurePulled = false;

	public MatriarchAttackGoal(DreadCatfishMatriarch boss) {
		this.boss = boss;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return boss.liveTarget() != null;
	}

	@Override
	public boolean canContinueToUse() {
		return boss.liveTarget() != null || boss.attackState() != DreadCatfishMatriarch.STATE_IDLE;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		pathDelay = 0;
	}

	@Override
	public void stop() {
		boss.setAttackState(DreadCatfishMatriarch.STATE_IDLE);
		boss.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (lungeCooldown > 0) {
			lungeCooldown--;
		}
		if (brineCooldown > 0) {
			brineCooldown--;
		}
		if (maelstromCooldown > 0) {
			maelstromCooldown--;
		}
		if (!(boss.level() instanceof ServerLevel level)) {
			return;
		}
		LivingEntity target = boss.liveTarget();
		byte state = boss.attackState();

		switch (state) {
			case DreadCatfishMatriarch.STATE_JAW_WINDUP -> tickJawWindup(level, target);
			case DreadCatfishMatriarch.STATE_JAW_LUNGE -> tickJawLunge(level, target);
			case DreadCatfishMatriarch.STATE_LURE_PULSE -> tickLurePulse(level, target);
			case DreadCatfishMatriarch.STATE_LURE_RECOVER -> tickLureRecover();
			case DreadCatfishMatriarch.STATE_MAELSTROM -> tickMaelstrom(level);
			default -> tickChaseAndChoose(target);
		}
	}

	private void tickChaseAndChoose(@Nullable LivingEntity target) {
		if (target == null) {
			return;
		}
		double distSq = boss.distanceToSqr(target);
		double dist = Math.sqrt(distSq);

		// 1. Phase 2 Maelstrom Surge when enemies are nearby
		if (boss.isPhase2() && maelstromCooldown <= 0 && dist <= 6.8) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_MAELSTROM);
			boss.getNavigation().stop();
			boss.playSound(GiantCatfishes.ROAR, 2.5f, 0.72f);
			boss.playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.8f, 0.8f);
			maelstromCooldown = 140 + boss.getRandom().nextInt(40);
			return;
		}

		// 2. Abyssal Jaw Lunge at close-to-mid range
		if (lungeCooldown <= 0 && dist <= 8.5 && boss.hasLineOfSight(target)) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_JAW_WINDUP);
			boss.getNavigation().stop();
			lungeHit = false;
			boss.playSound(GiantCatfishes.ROAR, 2.2f, 0.82f);
			lungeCooldown = (boss.isPhase2() ? 46 : 62) + boss.getRandom().nextInt(24);
			return;
		}

		// 3. Lure Pulse & Brine Spray at mid-to-long range (anti-cheese on riverbanks too!)
		if (brineCooldown <= 0 && dist >= 4.2 && dist <= 28.0 && boss.hasLineOfSight(target)) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_LURE_PULSE);
			boss.getNavigation().stop();
			lurePulled = false;
			boss.playSound(SoundEvents.GUARDIAN_AMBIENT, 2.0f, 0.7f);
			brineCooldown = (boss.isPhase2() ? 78 : 100) + boss.getRandom().nextInt(30);
			return;
		}

		// Relentlessly pursue in water OR ashore
		if (--pathDelay <= 0) {
			pathDelay = 8;
			boss.getNavigation().moveTo(target, boss.isInWater() ? 1.45 : 1.15);
		}
		turnToward(target.position(), 14.0f);
		if (boss.isInWater() && boss.getNavigation().isDone()) {
			Vec3 to = target.position().subtract(boss.position());
			if (to.lengthSqr() > 1.0E-4) {
				Vec3 dir = to.normalize();
				boss.setDeltaMovement(boss.getDeltaMovement().add(dir.x * 0.055, Mth.clamp(dir.y * 0.04, -0.03, 0.06), dir.z * 0.055));
			}
		}
	}

	/** 14-tick jaw-open & cyan lantern flare windup before snapping forward. */
	private void tickJawWindup(ServerLevel level, @Nullable LivingEntity target) {
		boss.advanceAnimTimer();
		int timer = boss.animTimer();
		boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75));
		if (target != null) {
			turnToward(target.position(), 18.0f);
		}
		if (timer % 2 == 0) {
			Vec3 lure = boss.lanternPosition();
			level.sendParticles(CYAN_DUST, lure.x, lure.y, lure.z, 5, 0.25, 0.25, 0.25, 0.04);
		}
		if (timer >= DreadCatfishMatriarch.JAW_WINDUP_TICKS) {
			Vec3 aim = target != null
					? target.position().add(0.0, target.getBbHeight() * 0.3, 0.0).subtract(boss.position())
					: boss.forward();
			lungeDir = aim.lengthSqr() < 1.0E-4 ? boss.forward() : aim.normalize();
			lungeDir = new Vec3(lungeDir.x, boss.isInWater() ? Mth.clamp(lungeDir.y, -0.35, 0.45) : 0.22, lungeDir.z).normalize();
			boss.setAttackState(DreadCatfishMatriarch.STATE_JAW_LUNGE);
			boss.playSound(GiantCatfishes.SPLASH, 2.2f, 0.85f);
		}
	}

	/** 14-tick forward surge snapping jaws shut with heavy bite + knockback. */
	private void tickJawLunge(ServerLevel level, @Nullable LivingEntity target) {
		boss.advanceAnimTimer();
		int timer = boss.animTimer();
		if (timer <= 9) {
			double speed = boss.isInWater() ? 0.92 : 0.68;
			double vy = boss.isInWater() ? lungeDir.y * speed : (timer <= 2 ? 0.26 : boss.getDeltaMovement().y);
			boss.setDeltaMovement(lungeDir.x * speed, vy, lungeDir.z * speed);
			boss.needsSync = true;
			turnToward(boss.position().add(lungeDir), 28.0f);
		} else {
			boss.setDeltaMovement(boss.getDeltaMovement().scale(0.8));
		}

		boss.capsizeBoats(2.5, 0.95);
		if (!lungeHit && timer >= 3 && timer <= 10) {
			Vec3 mouth = boss.mouthPosition();
			AABB biteBox = new AABB(mouth, mouth).inflate(1.65, 1.3, 1.65);
			DamageSource source = boss.damageSources().mobAttack(boss);
			for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, biteBox,
					e -> e != boss && e.isAlive() && !(e instanceof DreadCatfishMatriarch)
							&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
				lungeHit = true;
				if (hit.hurtServer(level, source, LUNGE_BITE_DAMAGE)) {
					hit.knockback(1.65, -lungeDir.x, -lungeDir.z, source, LUNGE_BITE_DAMAGE);
					hit.setDeltaMovement(hit.getDeltaMovement().add(0.0, 0.32, 0.0));
					hit.needsSync = true;
				}
				boss.playSound(GiantCatfishes.BITE, 2.2f, 0.72f);
				level.sendParticles(ParticleTypes.SPLASH, hit.getX(), hit.getY(0.5), hit.getZ(), 28, 0.5, 0.4, 0.5, 0.25);
			}
		}

		if (timer >= DreadCatfishMatriarch.JAW_LUNGE_TICKS) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_IDLE);
		}
	}

	/** 18-tick cyan lantern flare pulling/dazing targets, then unleashing 3-bolt brine fan. */
	private void tickLurePulse(ServerLevel level, @Nullable LivingEntity target) {
		boss.advanceAnimTimer();
		int timer = boss.animTimer();
		boss.setDeltaMovement(boss.getDeltaMovement().scale(0.8));
		if (target != null) {
			turnToward(target.position(), 18.0f);
		}
		Vec3 lure = boss.lanternPosition();
		level.sendParticles(CYAN_DUST, lure.x, lure.y, lure.z, 6, 0.3, 0.3, 0.3, 0.03);

		if (!lurePulled && timer == 10) {
			lurePulled = true;
			boss.triggerLurePulse(level);
		}
		if (timer >= DreadCatfishMatriarch.LURE_PULSE_TICKS) {
			boss.fireBrineFan(level, target);
			boss.setAttackState(DreadCatfishMatriarch.STATE_LURE_RECOVER);
		}
	}

	private void tickLureRecover() {
		boss.advanceAnimTimer();
		boss.setDeltaMovement(boss.getDeltaMovement().scale(0.85));
		if (boss.animTimer() >= DreadCatfishMatriarch.LURE_RECOVER_TICKS) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_IDLE);
		}
	}

	/** 24-tick Phase 2 spinning vortex that detonates a 6-block bubble/splash shockwave at tick 18. */
	private void tickMaelstrom(ServerLevel level) {
		boss.advanceAnimTimer();
		int timer = boss.animTimer();
		boss.setDeltaMovement(boss.getDeltaMovement().multiply(0.7, 0.85, 0.7));

		// Swirling vortex particle spiral before detonation
		if (timer < DreadCatfishMatriarch.MAELSTROM_BURST_TICK) {
			float angle = timer * 0.9f;
			double radius = 3.2 - (timer / (double) DreadCatfishMatriarch.MAELSTROM_BURST_TICK) * 1.4;
			for (int arm = 0; arm < 3; arm++) {
				float a = angle + arm * (Mth.TWO_PI / 3.0f);
				double px = boss.getX() + Mth.cos(a) * radius;
				double pz = boss.getZ() + Mth.sin(a) * radius;
				level.sendParticles(ParticleTypes.SPLASH, px, boss.getY() + 0.6, pz, 3, 0.15, 0.2, 0.15, 0.15);
				level.sendParticles(CYAN_DUST, px, boss.getY() + 0.9, pz, 1, 0.1, 0.1, 0.1, 0.02);
			}
		} else if (timer == DreadCatfishMatriarch.MAELSTROM_BURST_TICK) {
			boss.detonateMaelstrom(level);
		}

		if (timer >= DreadCatfishMatriarch.MAELSTROM_TICKS) {
			boss.setAttackState(DreadCatfishMatriarch.STATE_IDLE);
		}
	}

	private void turnToward(Vec3 pos, float maxStepDeg) {
		float yaw = (float) (Mth.atan2(pos.z - boss.getZ(), pos.x - boss.getX()) * Mth.RAD_TO_DEG) - 90.0f;
		boss.setYRot(Mth.approachDegrees(boss.getYRot(), yaw, maxStepDeg));
		boss.yBodyRot = boss.getYRot();
		boss.yHeadRot = boss.getYRot();
	}
}
