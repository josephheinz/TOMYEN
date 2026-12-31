package com.jheinz.tomyen.arsenal.trick;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Spinning Casino Chip flipped mid-air by the {@link CoinTossPistolItem}.
 * Shooting near it triggers an auto-ricocheting golden crit beam scaled by chip denomination.
 */
public class TossedCoinEntity extends Projectile {
	private static final int MAX_LIFETIME_TICKS = 60;
	private static final double GRAVITY = 0.032;

	private static final EntityDataAccessor<Integer> DATA_VALUE =
			SynchedEntityData.defineId(TossedCoinEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_COLOR =
			SynchedEntityData.defineId(TossedCoinEntity.class, EntityDataSerializers.INT);

	private boolean consumed;

	public TossedCoinEntity(EntityType<? extends TossedCoinEntity> type, Level level) {
		super(type, level);
	}

	public TossedCoinEntity(Level level, LivingEntity owner, int chipValue, int colorRgb) {
		this(TrickWeapons.TOSSED_COIN, level);
		this.setOwner(owner);
		this.entityData.set(DATA_VALUE, Math.max(1, chipValue));
		this.entityData.set(DATA_COLOR, colorRgb);
		Vec3 eye = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		this.setPos(eye.x + look.x * 0.45, eye.y - 0.12, eye.z + look.z * 0.45);
		// Generous, readable upward arc inheriting player horizontal velocity so it stays right in the crosshair
		Vec3 horiz = new Vec3(look.x, 0.0, look.z);
		if (horiz.lengthSqr() > 1.0e-5) {
			horiz = horiz.normalize().scale(0.32);
		}
		Vec3 vel = owner.getDeltaMovement().multiply(0.85, 0.25, 0.85)
				.add(horiz.x, 0.50 + Math.max(0.0, look.y * 0.18), horiz.z);
		this.setDeltaMovement(vel);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_VALUE, 1);
		builder.define(DATA_COLOR, 0xF5C842);
	}

	public int chipValue() {
		return this.entityData.get(DATA_VALUE);
	}

	public int colorRgb() {
		return this.entityData.get(DATA_COLOR);
	}

	public float damageMultiplier() {
		int v = chipValue();
		if (v >= 500) return 4.0f;
		if (v >= 100) return 3.5f;
		if (v >= 25) return 2.5f;
		if (v >= 5) return 2.0f;
		return 1.5f;
	}

	public boolean tryConsume() {
		if (consumed || !isAlive()) {
			return false;
		}
		consumed = true;
		discard();
		return true;
	}

	@Override
	public void tick() {
		super.tick();
		if (tickCount > MAX_LIFETIME_TICKS) {
			discard();
			return;
		}

		Vec3 pos = position();
		Vec3 vel = getDeltaMovement();
		HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (hit.getType() == HitResult.Type.BLOCK) {
			BlockHitResult bhr = (BlockHitResult) hit;
			if (level() instanceof ServerLevel sl) {
				sl.playSound(null, bhr.getLocation().x, bhr.getLocation().y, bhr.getLocation().z,
						SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.45f, 1.8f);
			}
			discard();
			return;
		}

		setPos(pos.add(vel));
		setDeltaMovement(vel.x * 0.99, vel.y - GRAVITY, vel.z * 0.99);

		if (level() instanceof ServerLevel sl && tickCount % 2 == 0) {
			sl.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.15, getZ(), 1, 0.06, 0.06, 0.06, 0.01);
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
