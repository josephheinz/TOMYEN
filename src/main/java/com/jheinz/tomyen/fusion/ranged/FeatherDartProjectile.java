package com.jheinz.tomyen.fusion.ranged;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModDamageTypes;
import com.jheinz.tomyen.crow.Crows;
import com.jheinz.tomyen.shrimp.Shrimps;

/**
 * Curving, homing crow-feather cavitation dart fired by {@link FeatherDusterItem}. Subtly curves toward the locked
 * hostile (or acquires one in a narrow forward cone), flies silently without gravity drop, and pops on impact with a
 * cavitation snap + black crow-feather burst!
 */
public class FeatherDartProjectile extends ThrowableItemProjectile {
	private static final int MAX_LIFETIME = 48;
	private static final double CRUISE_SPEED = 2.35;
	private static final double MAX_TURN_DEG = 9.0;
	private static final double REACQUIRE_RANGE = 14.0;
	private static final double REACQUIRE_COS = Math.cos(Math.toRadians(22.0));
	private static final float BASE_DAMAGE = 6.5f;
	private static final float WET_CAVITATION_BONUS = 2.5f;
	private static final DustParticleOptions CROW_FEATHER = new DustParticleOptions(0x1E2438, 0.85f);
	private static final DustParticleOptions CAVITATION_POP = new DustParticleOptions(0xA6F2FF, 0.75f);

	private @Nullable UUID targetId;

	public FeatherDartProjectile(EntityType<? extends FeatherDartProjectile> type, Level level) {
		super(type, level);
	}

	public FeatherDartProjectile(Level level, LivingEntity shooter, Vec3 muzzle, @Nullable LivingEntity target) {
		super(RangedFusions.FEATHER_DART, muzzle.x, muzzle.y, muzzle.z, level, new ItemStack(Crows.CROW_FEATHER));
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
		return Crows.CROW_FEATHER;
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
		return distance < 140.0 * 140.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof FeatherDartProjectile) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		Vec3 before = position();
		if (level() instanceof ServerLevel serverLevel) {
			Vec3 vel = getDeltaMovement();
			if (vel.lengthSqr() > 1.0e-5) {
				Vec3 heading = vel.normalize();
				LivingEntity target = resolveTarget(serverLevel, heading);
				if (target != null && target.isAlive() && !target.isRemoved()) {
					Vec3 wanted = target.getBoundingBox().getCenter().subtract(position()).normalize();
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
					setDeltaMovement(nextDir.scale(CRUISE_SPEED));
					needsSync = true;
				}
			}
		}

		super.tick();
		if (isRemoved()) {
			return;
		}

		if (level().isClientSide()) {
			Vec3 mid = before.lerp(position(), 0.5);
			level().addParticle(CROW_FEATHER, mid.x, mid.y, mid.z, 0.0, 0.0, 0.0);
			if (isInWater()) {
				level().addParticle(ParticleTypes.BUBBLE, mid.x, mid.y, mid.z, 0.0, 0.02, 0.0);
			}
			return;
		}

		if (tickCount > MAX_LIFETIME) {
			discard();
		}
	}

	private @Nullable LivingEntity resolveTarget(ServerLevel level, Vec3 heading) {
		Entity owner = getOwner();
		if (targetId != null) {
			Entity e = level.getEntity(targetId);
			if (e instanceof LivingEntity living && living.isAlive() && RangedFusions.canDamage(owner, living)) {
				return living;
			}
			targetId = null;
		}
		// Opportunistically curve toward a hostile in a tight forward cone
		Vec3 pos = position();
		AABB box = new AABB(pos, pos.add(heading.scale(REACQUIRE_RANGE))).inflate(4.0);
		LivingEntity best = null;
		double bestDot = REACQUIRE_COS;
		for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e instanceof Enemy && RangedFusions.canDamage(owner, e))) {
			Vec3 to = cand.getBoundingBox().getCenter().subtract(pos);
			double d = to.length();
			if (d < 0.8 || d > REACQUIRE_RANGE) {
				continue;
			}
			double dot = to.scale(1.0 / d).dot(heading);
			if (dot > bestDot) {
				bestDot = dot;
				best = cand;
			}
		}
		if (best != null) {
			targetId = best.getUUID();
		}
		return best;
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Entity target = hit.getEntity();
		Entity owner = getOwner();
		if (target instanceof LivingEntity living && !RangedFusions.canDamage(owner, living)) {
			discard();
			return;
		}

		boolean wet = target.isInWaterOrRain() || isInWater();
		float dmg = BASE_DAMAGE + (wet ? WET_CAVITATION_BONUS : 0.0f);
		DamageSource src = new DamageSource(
				serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.BULLET),
				this, owner);

		// Allow crisp rapid-fire follow-up darts to register cleanly
		target.setInvulnerableTime(0);
		target.hurtServer(serverLevel, src, dmg);

		Vec3 at = hit.getLocation();
		// Mini cavitation snap + black crow-feather particle burst!
		serverLevel.sendParticles(CROW_FEATHER, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.08);
		serverLevel.sendParticles(CAVITATION_POP, at.x, at.y, at.z, 8, 0.18, 0.18, 0.18, 0.05);
		serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.06);
		if (wet) {
			serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.16);
		}
		serverLevel.playSound(null, at.x, at.y, at.z, Shrimps.SNAP, SoundSource.PLAYERS, 0.55f, 1.45f);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 0.65f, 1.35f);
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel serverLevel) {
			Vec3 at = hit.getLocation();
			serverLevel.sendParticles(CROW_FEATHER, at.x, at.y, at.z, 6, 0.12, 0.12, 0.12, 0.04);
			serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.03);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 0.35f, 1.6f);
		}
		discard();
	}
}
