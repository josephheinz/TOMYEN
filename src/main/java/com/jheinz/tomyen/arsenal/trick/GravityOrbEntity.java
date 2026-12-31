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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tethered Voidsteel Gravity Orb launched by the {@link GravityWellFlailItem}.
 * Flies forward and anchors hovering in place; while active the wielder can either
 * yank themselves to the orb (Right-Click) or detonate an inward gravity implosion (Shift+Right-Click).
 */
public class GravityOrbEntity extends Projectile {
	private static final int FLY_TICKS_BEFORE_ANCHOR = 11;
	private static final int MAX_LIFETIME_TICKS = 220;
	private static final double MAX_TETHER_DIST = 34.0;
	private static final double IMPLOSION_RADIUS = 7.5;

	private static final EntityDataAccessor<Boolean> DATA_ANCHORED =
			SynchedEntityData.defineId(GravityOrbEntity.class, EntityDataSerializers.BOOLEAN);

	public GravityOrbEntity(EntityType<? extends GravityOrbEntity> type, Level level) {
		super(type, level);
	}

	public GravityOrbEntity(Level level, Player owner) {
		this(TrickWeapons.GRAVITY_ORB, level);
		this.setOwner(owner);
		Vec3 eye = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		this.setPos(eye.x + look.x * 0.7, eye.y - 0.1 + look.y * 0.7, eye.z + look.z * 0.7);
		this.setDeltaMovement(look.scale(1.45));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_ANCHORED, false);
	}

	public boolean isAnchored() {
		return this.entityData.get(DATA_ANCHORED);
	}

	public @Nullable Player player() {
		return getOwner() instanceof Player p && p.isAlive() && p.level() == level() ? p : null;
	}

	private void anchorHere(ServerLevel sl, Vec3 at) {
		setPos(at.x, at.y, at.z);
		setDeltaMovement(Vec3.ZERO);
		this.entityData.set(DATA_ANCHORED, true);
		sl.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.75f, 1.45f);
		sl.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 18, 0.35, 0.35, 0.35, 0.08);
	}

	@Override
	public void tick() {
		super.tick();
		Player owner = player();
		if (level() instanceof ServerLevel sl) {
			if (owner == null || tickCount > MAX_LIFETIME_TICKS || distanceTo(owner) > MAX_TETHER_DIST) {
				discard();
				return;
			}
			if (isAnchored()) {
				if (tickCount % 3 == 0) {
					sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 4, 0.45, 0.45, 0.45, 0.05);
				}
				if (tickCount % 16 == 0) {
					sl.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4f, 0.65f);
				}
				return;
			}

			Vec3 pos = position();
			Vec3 vel = getDeltaMovement();
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (hit.getType() != HitResult.Type.MISS) {
				Vec3 anchorPos = hit.getLocation().subtract(vel.normalize().scale(0.35));
				anchorHere(sl, anchorPos);
				return;
			}
			setPos(pos.add(vel));
			setDeltaMovement(vel.scale(0.95));
			sl.sendParticles(ParticleTypes.PORTAL, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.04);
			if (tickCount >= FLY_TICKS_BEFORE_ANCHOR) {
				anchorHere(sl, position());
			}
		} else if (!isAnchored()) {
			setPos(position().add(getDeltaMovement()));
		}
	}

	/** Yanks the owner swiftly toward this Gravity Orb and resets fall damage. */
	public void yankOwner(ServerLevel sl, Player owner) {
		Vec3 from = owner.position().add(0.0, owner.getBbHeight() * 0.5, 0.0);
		Vec3 to = position().subtract(from);
		double dist = to.length();
		Vec3 dir = dist > 1.0e-4 ? to.scale(1.0 / dist) : owner.getLookAngle();
		double speed = Math.min(2.15, Math.max(1.05, dist * 0.22));
		owner.setDeltaMovement(dir.x * speed, Math.max(0.42, dir.y * speed + 0.22), dir.z * speed);
		owner.syncVelocity = true;
		owner.resetFallDistance();

		sl.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 1.0f, 0.75f);
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.SHULKER_TELEPORT, SoundSource.PLAYERS, 0.85f, 1.25f);
		sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 24, 0.4, 0.4, 0.4, 0.12);
		TrickWeapons.sendBeam(sl, owner, from, position(), 0xB855FF, 0.12f, 320);
		discard();
	}

	/** Detonates an inward void implosion that pulls all nearby enemies to the center & deals void damage. */
	public void detonateImplosion(ServerLevel sl, Player owner) {
		Vec3 center = position();
		AABB box = new AABB(center, center).inflate(IMPLOSION_RADIUS);
		int pulled = 0;
		for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != owner && e.isAlive() && !e.isSpectator())) {
			double dist = mob.position().distanceTo(center);
			if (dist > IMPLOSION_RADIUS) {
				continue;
			}
			Vec3 toCenter = center.subtract(mob.position().add(0.0, mob.getBbHeight() * 0.4, 0.0));
			double d = toCenter.length();
			Vec3 dir = d > 1.0e-4 ? toCenter.scale(1.0 / d) : Vec3.ZERO;
			double pullSpeed = Math.min(1.55, 0.45 + d * 0.18);
			mob.setDeltaMovement(dir.x * pullSpeed, Math.max(0.28, dir.y * pullSpeed + 0.15), dir.z * pullSpeed);
			mob.syncVelocity = true;
			mob.hurtServer(sl, sl.damageSources().indirectMagic(this, owner), 10.0f);
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2));
			pulled++;
		}

		sl.playSound(null, center.x, center.y, center.z, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1.2f, 0.65f);
		sl.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.85f, 1.45f);
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
		sl.sendParticles(ParticleTypes.WITCH, center.x, center.y, center.z, 45, 1.6, 1.2, 1.6, 0.12);
		sl.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 55, 2.0, 1.5, 2.0, 0.25);

		if (pulled > 0 && owner instanceof net.minecraft.server.level.ServerPlayer sp) {
			sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
					"message.tomyen.gravity_well_flail.imploded", pulled)
					.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
		}
		discard();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
