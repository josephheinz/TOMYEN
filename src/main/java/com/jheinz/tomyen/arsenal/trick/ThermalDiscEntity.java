package com.jheinz.tomyen.arsenal.trick;

import java.util.HashMap;
import java.util.Map;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Boomerang superheated sawblade thrown by the {@link ThermalSawDiscItem}.
 * Slices through multiple targets outbound, curves smoothly back to the thrower,
 * and catching it on return superheats the disc up to Tier 3 for blazing bonus damage!
 */
public class ThermalDiscEntity extends Projectile {
	private static final int OUTBOUND_TICKS = 14;
	private static final int MAX_LIFETIME_TICKS = 85;
	private static final double OUTBOUND_SPEED = 1.65;
	private static final double RETURN_SPEED = 1.55;
	private static final double CATCH_RADIUS = 2.25;

	private static final EntityDataAccessor<Integer> DATA_HEAT =
			SynchedEntityData.defineId(ThermalDiscEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_RETURNING =
			SynchedEntityData.defineId(ThermalDiscEntity.class, EntityDataSerializers.BOOLEAN);

	private final Map<Integer, Integer> recentHits = new HashMap<>();

	public ThermalDiscEntity(EntityType<? extends ThermalDiscEntity> type, Level level) {
		super(type, level);
	}

	public ThermalDiscEntity(Level level, Player owner, int heatTier) {
		this(TrickWeapons.THERMAL_DISC, level);
		this.setOwner(owner);
		this.entityData.set(DATA_HEAT, Math.clamp(heatTier, 0, ThermalSawDiscItem.MAX_HEAT));
		Vec3 eye = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		this.setPos(eye.x + look.x * 0.6, eye.y - 0.15 + look.y * 0.6, eye.z + look.z * 0.6);
		this.setDeltaMovement(look.scale(OUTBOUND_SPEED));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_HEAT, 0);
		builder.define(DATA_RETURNING, false);
	}

	public int heatTier() {
		return this.entityData.get(DATA_HEAT);
	}

	public boolean isReturning() {
		return this.entityData.get(DATA_RETURNING);
	}

	public @Nullable Player player() {
		return getOwner() instanceof Player p && p.isAlive() && p.level() == level() ? p : null;
	}

	@Override
	public void tick() {
		super.tick();
		Player owner = player();
		if (level() instanceof ServerLevel sl) {
			if (owner == null || tickCount > MAX_LIFETIME_TICKS) {
				discard();
				return;
			}

			int heat = heatTier();
			if (!isReturning() && tickCount >= OUTBOUND_TICKS) {
				this.entityData.set(DATA_RETURNING, true);
				sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.55f, 1.55f + heat * 0.12f);
			}

			Vec3 pos = position();
			Vec3 vel = getDeltaMovement();

			if (isReturning()) {
				Vec3 target = owner.position().add(0.0, owner.getBbHeight() * 0.55, 0.0);
				Vec3 toOwner = target.subtract(pos);
				double dist = toOwner.length();
				if (dist <= CATCH_RADIUS) {
					ThermalSawDiscItem.onCatchDisc(sl, owner, heat);
					discard();
					return;
				}
				Vec3 desired = toOwner.scale(RETURN_SPEED / dist);
				vel = vel.lerp(desired, 0.36);
				setDeltaMovement(vel);
				setPos(pos.add(vel));
			} else {
				// Outbound: check solid block collision; bounce into return curve if hitting a wall!
				Vec3 next = pos.add(vel);
				BlockHitResult bhr = sl.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
				if (bhr.getType() == HitResult.Type.BLOCK) {
					this.entityData.set(DATA_RETURNING, true);
					setDeltaMovement(vel.scale(-0.45).add(0.0, 0.18, 0.0));
					sl.playSound(null, bhr.getLocation().x, bhr.getLocation().y, bhr.getLocation().z,
							SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6f, 1.7f);
					sl.sendParticles(ParticleTypes.LAVA, bhr.getLocation().x, bhr.getLocation().y, bhr.getLocation().z,
							6, 0.15, 0.15, 0.15, 0.08);
				} else {
					setPos(next);
					setDeltaMovement(vel.scale(0.95));
				}
			}

			// Slice through every enemy along the spinning sawblade's path!
			AABB hitBox = getBoundingBox().inflate(0.55);
			float dmg = 7.0f + heat * 3.0f;
			for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, hitBox,
					e -> e != owner && e.isAlive() && !e.isSpectator())) {
				int lastHit = recentHits.getOrDefault(mob.getId(), -99);
				if (tickCount - lastHit < 6) {
					continue;
				}
				recentHits.put(mob.getId(), tickCount);
				mob.hurtServer(sl, sl.damageSources().playerAttack(owner), dmg);
				if (heat >= 1) {
					mob.igniteForSeconds(2 + heat * 2);
				}
				sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.85f, 1.35f + heat * 0.1f);
				sl.sendParticles(heat >= 2 ? ParticleTypes.FLAME : ParticleTypes.CRIT,
						mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 6 + heat * 3, 0.25, 0.25, 0.25, 0.08);
			}

			// Whirring sound & thermal trail particles
			if (tickCount % 5 == 0) {
				sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.25f, 1.85f);
			}
			sl.sendParticles(heat >= 1 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
					getX(), getY() + 0.1, getZ(), 1 + heat, 0.18, 0.04, 0.18, 0.02);
		} else {
			setPos(position().add(getDeltaMovement()));
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
