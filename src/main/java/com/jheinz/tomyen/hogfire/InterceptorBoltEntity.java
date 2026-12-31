package com.jheinz.tomyen.hogfire;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModDamageTypes;

/**
 * High-velocity feathered brass piercing dart fired in rapid twin bursts by the Chicken Interceptor's wing-mounted
 * dart cannons. Pierces targets and deals +50% air-to-air bonus damage against flying mobs (Phantoms, Drone Hornets,
 * Skullcranes, Crows, Ghasts, Dragons, etc.).
 */
public class InterceptorBoltEntity extends ThrowableItemProjectile {
	private static final int MAX_LIFETIME = 48;
	private static final float BASE_DAMAGE = 7.5f;
	private static final float UPGRADED_DAMAGE = 9.0f;
	private static final float AIR_TO_AIR_MULTIPLIER = 1.5f;

	private int pierceLeft = 2;
	private boolean upgraded;
	private final Set<UUID> struck = new HashSet<>();

	public InterceptorBoltEntity(EntityType<? extends InterceptorBoltEntity> type, Level level) {
		super(type, level);
	}

	public InterceptorBoltEntity(Level level, LivingEntity pilot, Vec3 muzzle, Vec3 velocity, boolean upgraded) {
		super(Hogfires.INTERCEPTOR_BOLT, muzzle.x, muzzle.y, muzzle.z, level, new ItemStack(Items.FEATHER));
		setOwner(pilot);
		this.upgraded = upgraded;
		this.pierceLeft = upgraded ? 3 : 2;
		setDeltaMovement(velocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FEATHER;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.006;
	}

	@Override
	protected float getAirDrag() {
		return 0.996f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		Entity owner = getOwner();
		if (entity == owner || struck.contains(entity.getUUID())) {
			return false;
		}
		if (owner != null && entity.hasPassenger(owner)) {
			return false;
		}
		return !(entity instanceof InterceptorBoltEntity) && super.canHitEntity(entity);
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
			level().addParticle(ParticleTypes.CLOUD, mid.x, mid.y, mid.z, 0.0, 0.0, 0.0);
			if (tickCount % 2 == 0) {
				level().addParticle(ParticleTypes.ELECTRIC_SPARK, position().x, position().y, position().z, 0.0, 0.0, 0.0);
			}
			return;
		}

		if (tickCount > MAX_LIFETIME) {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Entity target = hit.getEntity();
		if (struck.contains(target.getUUID())) {
			return;
		}
		struck.add(target.getUUID());

		boolean airToAir = AirForceRole.isFlyingTarget(target);
		float damage = (upgraded ? UPGRADED_DAMAGE : BASE_DAMAGE) * (airToAir ? AIR_TO_AIR_MULTIPLIER : 1.0f);
		Entity owner = getOwner();
		DamageSource src = new DamageSource(
				serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.BULLET),
				this, owner);

		target.setInvulnerableTime(0);
		target.hurtServer(serverLevel, src, damage);

		Vec3 at = hit.getLocation();
		if (airToAir) {
			serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.22);
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.14);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.75f, 1.55f);
		} else {
			serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.15, 0.15, 0.15, 0.12);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.5f, 1.4f);
		}

		pierceLeft--;
		if (pierceLeft <= 0) {
			discard();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel serverLevel) {
			Vec3 at = hit.getLocation();
			serverLevel.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 3, 0.08, 0.08, 0.08, 0.02);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.NEUTRAL, 0.35f, 1.6f);
		}
		discard();
	}
}
