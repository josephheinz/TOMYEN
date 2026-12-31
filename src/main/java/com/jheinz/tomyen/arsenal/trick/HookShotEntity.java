package com.jheinz.tomyen.arsenal.trick;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Chain-hook projectile fired by the {@link DualModeHookShooterItem}.
 * <ul>
 *   <li><b>Yank Mode</b> ({@code grapple == false}): grabs hit mobs and yanks them straight to point-blank in front of the user with a brief stun.</li>
 *   <li><b>Grapple Mode</b> ({@code grapple == true}): latches onto mobs, bosses, fliers, or blocks and reels the user straight into them with a momentum slam.</li>
 * </ul>
 */
public class HookShotEntity extends Projectile {
	public static final double SPEED = 2.45;
	public static final double MAX_RANGE = 28.0;
	private static final int MAX_REEL_TICKS = 75;
	private static final double ARRIVED_BLOCK = 2.0;
	private static final double ARRIVED_ENTITY = 2.4;

	private static final EntityDataAccessor<Boolean> DATA_GRAPPLE =
			SynchedEntityData.defineId(HookShotEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_LATCHED =
			SynchedEntityData.defineId(HookShotEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_LATCHED_ENTITY =
			SynchedEntityData.defineId(HookShotEntity.class, EntityDataSerializers.INT);

	private int reelTicks;

	public HookShotEntity(EntityType<? extends HookShotEntity> type, Level level) {
		super(type, level);
	}

	public HookShotEntity(Level level, Player owner, boolean grappleMode) {
		this(TrickWeapons.HOOK_SHOT, level);
		this.setOwner(owner);
		this.entityData.set(DATA_GRAPPLE, grappleMode);
		Vec3 eye = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		this.setPos(eye.x + look.x * 0.6, eye.y - 0.1 + look.y * 0.6, eye.z + look.z * 0.6);
		this.setDeltaMovement(look.scale(SPEED));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_GRAPPLE, false);
		builder.define(DATA_LATCHED, false);
		builder.define(DATA_LATCHED_ENTITY, -1);
	}

	public boolean isGrappleMode() {
		return this.entityData.get(DATA_GRAPPLE);
	}

	public boolean isLatched() {
		return this.entityData.get(DATA_LATCHED);
	}

	public @Nullable Player player() {
		return getOwner() instanceof Player p && p.isAlive() && p.level() == level() ? p : null;
	}

	private @Nullable Entity latchedEntity() {
		int id = this.entityData.get(DATA_LATCHED_ENTITY);
		return id >= 0 ? level().getEntity(id) : null;
	}

	@Override
	public void tick() {
		super.tick();
		Player owner = player();
		if (!level().isClientSide() && owner == null) {
			discard();
			return;
		}

		if (isLatched()) {
			Entity target = latchedEntity();
			if (target != null && target.isAlive()) {
				setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
			}
			if (level() instanceof ServerLevel sl && owner != null) {
				reelOwner(sl, owner, target);
			}
			return;
		}

		Vec3 pos = position();
		Vec3 vel = getDeltaMovement();
		HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (hit.getType() == HitResult.Type.ENTITY) {
			onHitEntity((EntityHitResult) hit);
			return;
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			onHitBlock((BlockHitResult) hit);
			return;
		}

		setPos(pos.add(vel));
		setDeltaMovement(vel.x, vel.y - 0.008, vel.z);

		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(isGrappleMode() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME,
					getX(), getY(), getZ(), 1, 0.03, 0.03, 0.03, 0.01);
			if (owner != null && distanceTo(owner) > MAX_RANGE) {
				discard();
			}
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner()
				&& entity instanceof LivingEntity
				&& entity.isAlive()
				&& !entity.isSpectator()
				&& entity.isPickable();
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		Player owner = player();
		if (!(level() instanceof ServerLevel sl) || owner == null) {
			discard();
			return;
		}
		if (!(hit.getEntity() instanceof LivingEntity mob)) {
			discard();
			return;
		}

		if (!isGrappleMode()) {
			// YANK MODE: Roadhog chain-hook! Bite damage + brief stun + yank straight to point-blank!
			mob.hurtServer(sl, sl.damageSources().playerAttack(owner), 5.0f);
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 3));
			mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 35, 1));

			Vec3 look = owner.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0.0, look.z);
			if (flat.lengthSqr() > 1.0e-5) {
				flat = flat.normalize();
			}
			Vec3 dest = owner.position().add(flat.scale(2.1)).add(0.0, 0.45, 0.0);
			Vec3 pull = dest.subtract(mob.position());
			double dist = pull.length();
			double speed = Math.min(2.1, Math.max(0.85, dist * 0.24));
			Vec3 dir = dist > 1.0e-4 ? pull.scale(1.0 / dist) : Vec3.ZERO;
			mob.setDeltaMovement(dir.x * speed, Math.max(0.32, dir.y * speed + 0.18), dir.z * speed);
			mob.syncVelocity = true;

			sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 1.55f);
			sl.sendParticles(ParticleTypes.LAVA, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 10, 0.3, 0.3, 0.3, 0.06);
			TrickWeapons.sendBeam(sl, owner, owner.getEyePosition().add(0, -0.2, 0),
					mob.position().add(0, mob.getBbHeight() * 0.5, 0), 0xFF5522, 0.07f, 240);
			discard();
		} else {
			// GRAPPLE MODE: Doom meathook! Latch onto mob/boss/flier and reel player straight in!
			mob.hurtServer(sl, sl.damageSources().playerAttack(owner), 3.0f);
			this.entityData.set(DATA_LATCHED_ENTITY, mob.getId());
			this.entityData.set(DATA_LATCHED, true);
			setDeltaMovement(Vec3.ZERO);
			setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.55, mob.getZ());
			sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 1.4f);
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 12, 0.25, 0.25, 0.25, 0.1);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		Player owner = player();
		if (!(level() instanceof ServerLevel sl) || owner == null) {
			discard();
			return;
		}
		if (!isGrappleMode()) {
			// Yank mode clangs off blocks and retracts immediately
			sl.playSound(null, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z,
					SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.7f, 1.4f);
			sl.sendParticles(ParticleTypes.CRIT, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 6, 0.1, 0.1, 0.1, 0.08);
			discard();
			return;
		}
		// Grapple mode latches onto blocks too!
		Vec3 at = hit.getLocation();
		setPos(at.x, at.y, at.z);
		setDeltaMovement(Vec3.ZERO);
		this.entityData.set(DATA_LATCHED, true);
		sl.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0f, 1.35f);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.08);
	}

	private void reelOwner(ServerLevel sl, Player owner, @Nullable Entity target) {
		if (owner.isShiftKeyDown() || owner.isPassenger() || ++reelTicks > MAX_REEL_TICKS || distanceTo(owner) > MAX_RANGE + 10.0) {
			discard();
			return;
		}
		if (this.entityData.get(DATA_LATCHED_ENTITY) >= 0 && (target == null || !target.isAlive())) {
			discard();
			return;
		}

		Vec3 dest = position();
		Vec3 from = owner.position().add(0.0, owner.getBbHeight() * 0.5, 0.0);
		Vec3 to = dest.subtract(from);
		double dist = to.length();
		double arriveDist = target != null ? ARRIVED_ENTITY : ARRIVED_BLOCK;

		if (dist <= arriveDist) {
			if (target instanceof LivingEntity mob) {
				// Momentum Slam on arrival!
				mob.hurtServer(sl, sl.damageSources().playerAttack(owner), 8.5f);
				Vec3 push = to.lengthSqr() > 1.0e-4 ? to.normalize() : owner.getLookAngle();
				mob.push(push.x * 0.85, 0.35, push.z * 0.85);
				// Shockwave to adjacent mobs
				AABB box = mob.getBoundingBox().inflate(2.2);
				for (LivingEntity extra : sl.getEntitiesOfClass(LivingEntity.class, box,
						e -> e != owner && e != mob && e.isAlive())) {
					extra.hurtServer(sl, sl.damageSources().playerAttack(owner), 5.0f);
				}
				// Satisfying aerial vault-hop off the slammed enemy so you don't get stuck inside its hitbox
				owner.setDeltaMovement(owner.getDeltaMovement().x * 0.35, 0.52, owner.getDeltaMovement().z * 0.35);
				owner.syncVelocity = true;
				owner.resetFallDistance();
				sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.0f, 1.15f);
				sl.sendParticles(ParticleTypes.EXPLOSION, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 1, 0, 0, 0, 0);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 18, 0.5, 0.4, 0.5, 0.14);
			} else {
				// Block grapple arrival: crisp upward mantle pop!
				owner.setDeltaMovement(owner.getDeltaMovement().x * 0.5, Math.max(0.45, owner.getDeltaMovement().y), owner.getDeltaMovement().z * 0.5);
				owner.syncVelocity = true;
				owner.resetFallDistance();
			}
			discard();
			return;
		}

		double speed = Math.min(1.45, 0.72 + dist * 0.055);
		Vec3 motion = owner.getDeltaMovement().lerp(to.scale(speed / dist), 0.6).add(0.0, 0.075, 0.0);
		owner.setDeltaMovement(motion);
		owner.syncVelocity = true;
		owner.resetFallDistance();

		if (reelTicks % 3 == 0) {
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, owner.getX(), owner.getY() + 0.6, owner.getZ(), 2, 0.2, 0.2, 0.2, 0.03);
			sl.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.4f, 1.65f);
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
