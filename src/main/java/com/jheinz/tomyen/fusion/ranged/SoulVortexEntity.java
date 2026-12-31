package com.jheinz.tomyen.fusion.ranged;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.soul.Souls;

/**
 * Howling Wraith Vortex launched by Shift+Right-Clicking {@link SoulGaleItem}. Tears forward pulling nearby mobs into
 * a swirling spectral whirlwind, shredding them with ghostly wind before detonating in a burst of cyan soul fire!
 */
public class SoulVortexEntity extends ThrowableItemProjectile {
	public static final double SPEED = 0.68;
	private static final int MAX_LIFETIME = 62;
	private static final double BASE_PULL_RADIUS = 5.5;
	private static final double EMPOWERED_PULL_RADIUS = 7.2;
	private static final double BASE_BLAST_RADIUS = 4.8;
	private static final double EMPOWERED_BLAST_RADIUS = 6.2;
	private static final float BASE_BLAST_DAMAGE = 10.0f;
	private static final float EMPOWERED_BLAST_DAMAGE = 16.0f;

	private static final EntityDataAccessor<Boolean> DATA_EMPOWERED = SynchedEntityData.defineId(
			SoulVortexEntity.class, EntityDataSerializers.BOOLEAN);

	public SoulVortexEntity(EntityType<? extends SoulVortexEntity> type, Level level) {
		super(type, level);
	}

	public SoulVortexEntity(Level level, LivingEntity shooter, Vec3 muzzle, boolean empowered) {
		super(RangedFusions.SOUL_VORTEX, muzzle.x, muzzle.y, muzzle.z, level, new ItemStack(Souls.SOUL_CHARGE));
		setOwner(shooter);
		entityData.set(DATA_EMPOWERED, empowered);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_EMPOWERED, false);
	}

	public boolean isEmpowered() {
		return entityData.get(DATA_EMPOWERED);
	}

	public void launch(Vec3 velocity) {
		setDeltaMovement(velocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Souls.SOUL_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected float getAirDrag() {
		return 0.99f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		// Vortex passes through mobs while pulling & shredding them; only blocks stop it!
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved()) {
			return;
		}
		boolean empowered = isEmpowered();
		if (level().isClientSide()) {
			double r = empowered ? 1.15 : 0.85;
			for (int i = 0; i < (empowered ? 5 : 3); i++) {
				double angle = tickCount * 0.65 + i * (Math.PI * 2.0 / 5.0);
				double ox = Math.cos(angle) * r;
				double oz = Math.sin(angle) * r;
				double oy = (level().getRandom().nextDouble() - 0.5) * 1.1;
				level().addParticle(i == 0 ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME,
						getX() + ox, getY() + 0.5 + oy, getZ() + oz,
						-oz * 0.14, 0.04, ox * 0.14);
			}
			return;
		}

		ServerLevel serverLevel = (ServerLevel) level();
		Entity owner = getOwner();
		double pullRadius = empowered ? EMPOWERED_PULL_RADIUS : BASE_PULL_RADIUS;
		Vec3 center = position().add(0.0, 0.5, 0.0);
		boolean shredTick = (tickCount % 6) == 0;
		DamageSource magicSrc = owner instanceof Player player
				? serverLevel.damageSources().indirectMagic(this, player)
				: serverLevel.damageSources().magic();

		for (LivingEntity mob : serverLevel.getEntitiesOfClass(LivingEntity.class,
				new AABB(center, center).inflate(pullRadius), e -> RangedFusions.canDamage(owner, e))) {
			Vec3 toCenter = center.subtract(mob.getBoundingBox().getCenter());
			double dist = toCenter.length();
			if (dist > pullRadius || dist < 0.05) {
				continue;
			}
			double resist = 1.0 - Math.min(0.8, mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			double strength = (empowered ? 0.24 : 0.17) * (1.0 - 0.45 * (dist / pullRadius)) * resist;
			// Spiral tangential swirl + inward pull!
			Vec3 inward = toCenter.scale(1.0 / dist);
			Vec3 tangent = new Vec3(-inward.z, 0.0, inward.x);
			Vec3 pull = inward.scale(strength).add(tangent.scale(strength * 0.45)).add(0.0, 0.04 * resist, 0.0);
			mob.setDeltaMovement(mob.getDeltaMovement().scale(0.72).add(pull));
			mob.needsSync = true;

			if (shredTick && dist < pullRadius * 0.8) {
				boolean aliveBefore = mob.isAlive();
				mob.hurtServer(serverLevel, magicSrc, empowered ? 2.8f : 1.8f);
				if (aliveBefore && !mob.isAlive() && owner instanceof Player player) {
					SoulGaleItem.harvestSouls(serverLevel, player, ItemStack.EMPTY, 2, mob.position());
				}
			}
		}

		if (tickCount % 12 == 0) {
			serverLevel.playSound(null, getX(), getY(), getZ(),
					SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.9f, 0.75f);
		}
		if (tickCount >= MAX_LIFETIME) {
			detonate(serverLevel);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel serverLevel) {
			detonate(serverLevel);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		// Handled by continuous pull & shred + final detonation
	}

	private void detonate(ServerLevel level) {
		boolean empowered = isEmpowered();
		double radius = empowered ? EMPOWERED_BLAST_RADIUS : BASE_BLAST_RADIUS;
		float damage = empowered ? EMPOWERED_BLAST_DAMAGE : BASE_BLAST_DAMAGE;
		Vec3 at = position().add(0.0, 0.5, 0.0);
		Entity owner = getOwner();
		DamageSource src = owner instanceof Player player
				? level.damageSources().indirectMagic(this, player)
				: level.damageSources().magic();

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(radius), e -> RangedFusions.canDamage(owner, e))) {
			double dist = mob.getBoundingBox().getCenter().distanceTo(at);
			if (dist > radius) {
				continue;
			}
			float falloff = (float) Math.max(0.45, 1.0 - (dist / radius) * 0.55);
			boolean aliveBefore = mob.isAlive();
			mob.setInvulnerableTime(0);
			mob.hurtServer(level, src, damage * falloff);
			Vec3 out = mob.getBoundingBox().getCenter().subtract(at);
			Vec3 horiz = new Vec3(out.x, 0.0, out.z);
			if (horiz.lengthSqr() > 1.0e-4) {
				horiz = horiz.normalize().scale(empowered ? 0.9 : 0.6);
				mob.push(horiz.x, 0.45, horiz.z);
				mob.needsSync = true;
			}
			if (aliveBefore && !mob.isAlive() && owner instanceof Player player) {
				SoulGaleItem.harvestSouls(level, player, ItemStack.EMPTY, empowered ? 2 : 1, mob.position());
			}
		}

		level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, empowered ? 48 : 30, 1.1, 0.9, 1.1, 0.22);
		level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, empowered ? 26 : 16, 1.0, 0.8, 1.0, 0.14);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.35f, 0.65f);
		level.playSound(null, at.x, at.y, at.z, Souls.SOUL_WAIL, SoundSource.PLAYERS, 1.25f, 0.7f);
		discard();
	}
}
