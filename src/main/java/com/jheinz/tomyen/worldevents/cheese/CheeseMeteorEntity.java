package com.jheinz.tomyen.worldevents.cheese;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.meteorite.Meteorites;

/**
 * A golden Moon Cheese Meteorite streaking out of the sky: leaves a trail of glowing golden cheese dust,
 * warm embers, and smoke, and carves a fresh Moon Cheese crater with a toasted crust and golden cheese core on impact.
 */
public class CheeseMeteorEntity extends ThrowableProjectile {
	public static final float SPEED = 1.45f;
	public static final float EXPLOSION_POWER = 3.5f;
	public static final int CRATER_RADIUS_MIN = 4;
	public static final int CORE_RADIUS = 3;
	private static final int LIFETIME = 600;
	private static final float WHISTLE_VOLUME = 10.0f;
	private static final DustParticleOptions GOLDEN_DUST = new DustParticleOptions(0xF8D54A, 1.4f);

	private boolean started;

	public CheeseMeteorEntity(EntityType<? extends CheeseMeteorEntity> type, Level level) {
		super(type, level);
	}

	public CheeseMeteorEntity(Level level, Vec3 from, Vec3 to) {
		super(MoonCheese.CHEESE_METEOR, level);
		setPos(from);
		setDeltaMovement(to.subtract(from).normalize().scale(SPEED));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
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
		return distance < 256.0 * 256.0;
	}

	@Override
	public boolean isOnFire() {
		return false;
	}

	@Override
	public void tick() {
		if (!started) {
			started = true;
			if (getDeltaMovement().lengthSqr() < 1.0e-4) {
				setDeltaMovement(0.0, -SPEED, 0.0);
			}
			if (!level().isClientSide()) {
				level().playSound(null, this, Meteorites.METEOR_WHISTLE, SoundSource.AMBIENT, WHISTLE_VOLUME, 1.05f + random.nextFloat() * 0.15f);
			}
		}
		super.tick();
		if (level().isClientSide()) {
			trail();
		} else if (isAlive()) {
			if (isInWater() || isInLava()) {
				impact((ServerLevel) level());
			} else if (tickCount > LIFETIME || getY() < level().getMinY()) {
				discard();
			}
		}
	}

	private void trail() {
		Vec3 motion = getDeltaMovement();
		for (int i = 0; i < 2; i++) {
			double back = i * 0.5;
			level().addAlwaysVisibleParticle(GOLDEN_DUST, true,
					getX() - motion.x * back, getY() + 0.5 - motion.y * back, getZ() - motion.z * back,
					0.0, 0.02, 0.0);
			level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true,
					getX() - motion.x * back, getY() + 0.5 - motion.y * back, getZ() - motion.z * back,
					0.0, 0.0, 0.0);
		}
		level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true,
				getX() - motion.x * 0.75, getY() + 0.5 - motion.y * 0.75, getZ() - motion.z * 0.75,
				0.0, 0.01, 0.0);
		level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true,
				getX() - motion.x, getY() + 0.5 - motion.y, getZ() - motion.z,
				0.0, 0.02, 0.0);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel level && isAlive()) {
			impact(level);
		}
	}

	private void impact(ServerLevel level) {
		Vec3 at = position();
		boolean griefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
		boolean wet = isInWater() || isInLava();
		level.explode(this, at.x, at.y + 0.5, at.z, EXPLOSION_POWER, griefing && !wet, Level.ExplosionInteraction.MOB);
		level.playSound(null, at.x, at.y, at.z, Meteorites.METEOR_IMPACT, SoundSource.AMBIENT, 12.0f, 0.9f + random.nextFloat() * 0.15f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 7.0f, 0.75f);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 50, 2.0, 1.5, 2.0, 0.08);
		level.sendParticles(GOLDEN_DUST, at.x, at.y + 1.2, at.z, 65, 2.4, 1.8, 2.4, 0.08);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, 28, 1.8, 1.2, 1.8, 0.06);
		if (!wet) {
			int x = blockPosition().getX(), z = blockPosition().getZ();
			if (griefing) {
				int crater = CRATER_RADIUS_MIN + random.nextInt(2);
				CheeseMeteoriteGenerator.place(level, random, x, z, crater, CORE_RADIUS, true, Block.UPDATE_ALL);
			} else {
				CheeseMeteoriteGenerator.placeCoreOnly(level, random, x, z, CORE_RADIUS - 1, Block.UPDATE_ALL);
			}
		}
		discard();
	}
}
