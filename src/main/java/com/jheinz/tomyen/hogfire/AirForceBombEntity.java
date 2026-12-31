package com.jheinz.tomyen.hogfire;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Red-and-white TNT/milk-canister aerial bomb dropped from a Cow Carpet Bomber's belly bomb bay.
 * Emits a dramatic pitch-dropping cow-moo whistle as it plummets and detonates on impact with a massive
 * non-griefing ({@link Level.ExplosionInteraction#NONE}) AoE shockwave, fire, smoke, and milk-cloud burst.
 */
public class AirForceBombEntity extends ThrowableItemProjectile {
	private static final int MAX_LIFETIME = 160;
	private static final float BASE_DAMAGE = 16.0f;
	private static final float UPGRADED_DAMAGE = 22.0f;
	private static final double BASE_RADIUS = 6.5;
	private static final double UPGRADED_RADIUS = 8.2;

	private boolean upgraded;

	public AirForceBombEntity(EntityType<? extends AirForceBombEntity> type, Level level) {
		super(type, level);
	}

	public AirForceBombEntity(Level level, LivingEntity pilot, Vec3 dropPos, Vec3 initialVelocity, boolean upgraded) {
		super(Hogfires.AIR_FORCE_BOMB, dropPos.x, dropPos.y, dropPos.z, level, new ItemStack(Items.TNT));
		setOwner(pilot);
		this.upgraded = upgraded;
		setDeltaMovement(initialVelocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Items.TNT;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.055;
	}

	@Override
	protected float getAirDrag() {
		return 0.992f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 180.0 * 180.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		Entity owner = getOwner();
		if (entity == owner) {
			return false;
		}
		if (owner != null && entity.hasPassenger(owner)) {
			return false;
		}
		return !(entity instanceof AirForceBombEntity) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		Vec3 before = position();
		super.tick();
		if (isRemoved()) {
			return;
		}

		if (level().isClientSide()) {
			Vec3 mid = before.lerp(position(), 0.5);
			level().addParticle(ParticleTypes.SMOKE, mid.x, mid.y + 0.25, mid.z, 0.0, 0.02, 0.0);
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.FLAME, position().x, position().y + 0.3, position().z, 0.0, 0.01, 0.0);
			}
			return;
		}

		// Dramatic falling cow-moo whistle descending in pitch as it plummets!
		if (tickCount == 1) {
			SoundEvent moo = SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).ambientSound().value();
			level().playSound(null, getX(), getY(), getZ(), moo, SoundSource.NEUTRAL, 1.3f, 1.75f);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.TNT_PRIMED, SoundSource.NEUTRAL, 0.9f, 1.25f);
		} else if (tickCount % 8 == 0 && tickCount <= 40) {
			float pitch = Math.max(0.55f, 1.65f - tickCount * 0.028f);
			SoundEvent moo = SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC).ambientSound().value();
			level().playSound(null, getX(), getY(), getZ(), moo, SoundSource.NEUTRAL, 1.15f, pitch);
		}

		if (tickCount > MAX_LIFETIME) {
			detonate(position());
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!level().isClientSide()) {
			detonate(hit.getLocation());
		}
	}

	private void detonate(Vec3 at) {
		if (level() instanceof ServerLevel serverLevel) {
			double radius = upgraded ? UPGRADED_RADIUS : BASE_RADIUS;
			float maxDamage = upgraded ? UPGRADED_DAMAGE : BASE_DAMAGE;
			Entity owner = getOwner();

			// Non-griefing explosion event for visuals/sound, zero block destruction.
			serverLevel.explode(this, at.x, at.y, at.z, 0.0f, false, Level.ExplosionInteraction.NONE);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 2.2f, 0.85f);

			// Dramatic shockwave particles: explosion core + fiery ring + milk-white cloud shockwave!
			serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.4, at.z, upgraded ? 3 : 2, 0.6, 0.4, 0.6, 0.0);
			serverLevel.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.5, at.z, upgraded ? 48 : 32, 1.4, 0.6, 1.4, 0.16);
			serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 30, 1.6, 0.8, 1.6, 0.08);
			serverLevel.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.4, at.z, 26, 2.0, 0.35, 2.0, 0.12);

			// Massive AoE blast damage with smooth distance falloff, sparing pilot & own aircraft.
			DamageSource source = serverLevel.damageSources().explosion(this, owner);
			AABB box = new AABB(at.x - radius, at.y - radius, at.z - radius, at.x + radius, at.y + radius, at.z + radius);
			for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, box)) {
				if (target == owner) {
					continue;
				}
				if (owner != null && target.hasPassenger(owner)) {
					continue;
				}
				double dist = target.getBoundingBox().getCenter().distanceTo(at);
				if (dist > radius) {
					continue;
				}
				float falloff = (float) Math.max(0.25, 1.0 - (dist / radius) * 0.72);
				target.hurtServer(serverLevel, source, maxDamage * falloff);
				if (upgraded) {
					target.igniteForSeconds(4.0f);
				}
				Vec3 push = target.position().subtract(at);
				double len = push.horizontalDistance();
				Vec3 dir = len > 1.0e-4 ? new Vec3(push.x / len, 0.0, push.z / len) : Vec3.ZERO;
				target.setDeltaMovement(target.getDeltaMovement().add(dir.scale(0.85 * falloff).add(0.0, 0.45 * falloff, 0.0)));
			}
		}
		discard();
	}
}
