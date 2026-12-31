package com.jheinz.tomyen.arsenal.trick;

import java.util.Comparator;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Homing spectral soul wisp unleashed by the {@link GraveHarvesterScytheItem}.
 */
public class SoulWispProjectileEntity extends Projectile {
	private static final int MAX_LIFETIME_TICKS = 70;
	private static final double SPEED = 0.85;
	private static final double SEEK_RANGE = 22.0;

	private int targetId = -1;

	public SoulWispProjectileEntity(EntityType<? extends SoulWispProjectileEntity> type, Level level) {
		super(type, level);
	}

	public SoulWispProjectileEntity(Level level, Player owner, Vec3 startPos, Vec3 initialDir) {
		this(TrickWeapons.SOUL_WISP, level);
		this.setOwner(owner);
		this.setPos(startPos.x, startPos.y, startPos.z);
		this.setDeltaMovement(initialDir.normalize().scale(SPEED * 0.8));
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
	}

	private @Nullable LivingEntity findTarget(ServerLevel sl, Entity owner) {
		if (targetId >= 0) {
			Entity existing = sl.getEntity(targetId);
			if (existing instanceof LivingEntity le && le.isAlive() && le.distanceTo(this) <= SEEK_RANGE + 4.0) {
				return le;
			}
			targetId = -1;
		}
		AABB box = getBoundingBox().inflate(SEEK_RANGE);
		LivingEntity best = sl.getEntitiesOfClass(LivingEntity.class, box,
						e -> e != owner && e.isAlive() && !e.isSpectator() && e instanceof Enemy)
				.stream()
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
				.orElse(null);
		if (best == null) {
			best = sl.getEntitiesOfClass(LivingEntity.class, box,
							e -> e != owner && !(e instanceof Player) && e.isAlive() && !e.isSpectator())
					.stream()
					.min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
					.orElse(null);
		}
		if (best != null) {
			targetId = best.getId();
		}
		return best;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel sl) {
			if (tickCount > MAX_LIFETIME_TICKS) {
				discard();
				return;
			}
			Entity owner = getOwner();
			LivingEntity target = tickCount >= 3 ? findTarget(sl, owner) : null;
			Vec3 vel = getDeltaMovement();
			if (target != null) {
				Vec3 toTarget = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(position());
				if (toTarget.lengthSqr() > 1.0e-5) {
					vel = vel.lerp(toTarget.normalize().scale(SPEED), 0.24);
					setDeltaMovement(vel);
				}
			}

			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (hit.getType() == HitResult.Type.ENTITY) {
				onHitEntity((EntityHitResult) hit);
				return;
			} else if (hit.getType() == HitResult.Type.BLOCK) {
				sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.05);
				discard();
				return;
			}

			setPos(position().add(vel));
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 2, 0.06, 0.06, 0.06, 0.01);
			if (tickCount % 4 == 0) {
				sl.sendParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 1, 0.04, 0.04, 0.04, 0.02);
			}
		} else {
			setPos(position().add(getDeltaMovement()));
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator();
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (level() instanceof ServerLevel sl && hit.getEntity() instanceof LivingEntity mob) {
			Entity owner = getOwner();
			mob.hurtServer(sl, sl.damageSources().indirectMagic(this, owner), 7.5f);
			sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.9f, 1.45f);
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 12, 0.3, 0.3, 0.3, 0.08);
		}
		discard();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
