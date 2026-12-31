package com.jheinz.tomyen.arsenal.techa;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Curving homing micro-missile fired in salvos by {@link SmartLockSwarmPodItem}. Arcs upward & outward during its
 * brief boost phase, then locks hard onto its assigned target and dives in for a crisp non-griefing micro-explosion.
 */
public class SwarmMissileEntity extends ThrowableItemProjectile {
	private static final int ARC_TICKS = 6;
	private static final int LIFETIME = 110;
	private static final double BASE_SPEED = 0.85;
	private static final double MAX_SPEED = 1.95;
	private static final double ACCEL = 0.14;
	private static final double MAX_TURN_DEG = 19.0;
	private static final double PROXIMITY = 1.15;
	private static final float DIRECT_DAMAGE = 7.0f;
	private static final float SPLASH_DAMAGE = 4.5f;
	private static final double SPLASH_RADIUS = 2.6;
	private static final DustParticleOptions EXHAUST_RED = new DustParticleOptions(0xFF4A38, 0.8f);

	private @Nullable UUID targetId;

	public SwarmMissileEntity(EntityType<? extends SwarmMissileEntity> type, Level level) {
		super(type, level);
	}

	public SwarmMissileEntity(Level level, LivingEntity shooter, Vec3 muzzle, @Nullable LivingEntity target) {
		super(TechWeaponsA.SWARM_MISSILE, muzzle.x, muzzle.y, muzzle.z, level, Items.FIREWORK_ROCKET.getDefaultInstance());
		setOwner(shooter);
		this.targetId = target != null ? target.getUUID() : null;
	}

	public void launch(Vec3 velocity) {
		setDeltaMovement(velocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIREWORK_ROCKET;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected float getAirDrag() {
		return 1.0f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return !(entity == getOwner() && tickCount < 10) && !(entity instanceof SwarmMissileEntity) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		Vec3 before = position();
		if (level() instanceof ServerLevel server) {
			LivingEntity target = resolveTarget(server);
			Vec3 vel = getDeltaMovement();
			double speed = Math.max(BASE_SPEED, vel.length());
			if (tickCount >= ARC_TICKS) {
				speed = Math.min(MAX_SPEED, speed + ACCEL);
				if (target != null && target.isAlive() && !target.isRemoved()) {
					Vec3 heading = vel.lengthSqr() > 1.0e-5 ? vel.normalize() : new Vec3(0.0, 1.0, 0.0);
					Vec3 aimPos = target.getBoundingBox().getCenter();
					Vec3 wanted = aimPos.subtract(position()).normalize();
					double dot = Math.max(-1.0, Math.min(1.0, heading.dot(wanted)));
					double angle = Math.acos(dot);
					double maxRad = Math.toRadians(MAX_TURN_DEG);
					Vec3 nextDir = wanted;
					if (angle > maxRad && angle > 1.0e-4) {
						double t = maxRad / angle;
						double sinA = Math.sin(angle);
						nextDir = heading.scale(Math.sin((1.0 - t) * angle))
								.add(wanted.scale(Math.sin(t * angle)))
								.scale(1.0 / sinA)
								.normalize();
					}
					setDeltaMovement(nextDir.scale(speed));
					needsSync = true;
				} else if (vel.lengthSqr() > 1.0e-5) {
					setDeltaMovement(vel.normalize().scale(speed));
				}
			}
		}

		super.tick();
		if (isRemoved()) {
			return;
		}

		if (level().isClientSide()) {
			Vec3 now = position();
			for (int i = 0; i < 3; i++) {
				Vec3 p = before.lerp(now, i / 3.0);
				level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0.0, 0.01, 0.0);
				if (i == 1) {
					level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0.0, 0.0, 0.0);
					level().addParticle(EXHAUST_RED, p.x, p.y, p.z, 0.0, 0.0, 0.0);
				}
			}
			return;
		}

		ServerLevel server = (ServerLevel) level();
		LivingEntity target = resolveTarget(server);
		if (tickCount > LIFETIME || (tickCount >= ARC_TICKS && target != null
				&& target.getBoundingBox().inflate(PROXIMITY).contains(position()))) {
			detonate(server, position(), target);
		}
	}

	private @Nullable LivingEntity resolveTarget(ServerLevel level) {
		if (targetId == null) {
			return null;
		}
		Entity e = level.getEntity(targetId);
		return e instanceof LivingEntity living ? living : null;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server) {
			detonate(server, hit.getLocation(), resolveTarget(server));
		}
	}

	private void detonate(ServerLevel level, Vec3 at, @Nullable LivingEntity directTarget) {
		Entity owner = getOwner();
		DamageSource src = owner instanceof Player player
				? level.damageSources().playerAttack(player)
				: level.damageSources().explosion(this, owner);

		if (directTarget != null && directTarget.isAlive()
				&& directTarget.getBoundingBox().inflate(1.6).contains(at)
				&& TechWeaponsA.canDamage(owner, directTarget)) {
			// Clear brief i-frames so multi-missile salvos on a single boss deal full punch!
			directTarget.setInvulnerableTime(0);
			directTarget.hurtServer(level, src, DIRECT_DAMAGE);
		}

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(SPLASH_RADIUS), e -> TechWeaponsA.canDamage(owner, e))) {
			if (mob == directTarget) {
				continue;
			}
			double dist = mob.getBoundingBox().getCenter().distanceTo(at);
			if (dist <= SPLASH_RADIUS) {
				float falloff = (float) Math.max(0.35, 1.0 - dist / SPLASH_RADIUS);
				mob.setInvulnerableTime(0);
				mob.hurtServer(level, src, SPLASH_DAMAGE * falloff);
			}
		}

		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.0);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.12);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 8, 0.25, 0.25, 0.25, 0.06);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 0.95f, 1.15f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.45f, 1.45f);
		discard();
	}
}
