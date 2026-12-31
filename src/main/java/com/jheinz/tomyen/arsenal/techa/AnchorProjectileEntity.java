package com.jheinz.tomyen.arsenal.techa;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Heavy barbed iron ship-anchor harpoon launched by {@link AnchorCannonItem}. Trails chain particles in flight; on hit
 * it deals heavy impact damage (extra vs airborne foes) and pins the target to the ground for 4 seconds
 * ({@link TechWeaponsA#ANCHORED}).
 */
public class AnchorProjectileEntity extends ThrowableItemProjectile {
	private static final int LIFETIME = 100;
	private static final float IMPACT_DAMAGE = 14.0f;
	private static final float AIRBORNE_BONUS = 4.0f;
	private static final int PIN_TICKS = 80; // 4 seconds
	private static final DustParticleOptions CHAIN_DUST = new DustParticleOptions(0x474F5C, 1.05f);
	private static final DustParticleOptions BRONZE_DUST = new DustParticleOptions(0xA8835E, 0.9f);

	public AnchorProjectileEntity(EntityType<? extends AnchorProjectileEntity> type, Level level) {
		super(type, level);
	}

	public AnchorProjectileEntity(Level level, LivingEntity shooter, Vec3 muzzle) {
		super(TechWeaponsA.ANCHOR_PROJECTILE, muzzle.x, muzzle.y, muzzle.z, level, Items.IRON_CHAIN.getDefaultInstance());
		setOwner(shooter);
	}

	public void launch(Vec3 velocity) {
		setDeltaMovement(velocity);
		updateRotation();
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected Item getDefaultItem() {
		return Items.IRON_CHAIN;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.045;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 144.0 * 144.0;
	}

	@Override
	public void tick() {
		Vec3 prev = position();
		super.tick();
		if (isRemoved()) {
			return;
		}
		if (level().isClientSide()) {
			Vec3 curr = position();
			for (int i = 0; i < 4; i++) {
				Vec3 p = prev.lerp(curr, i / 4.0);
				level().addParticle(CHAIN_DUST, p.x, p.y, p.z, 0.0, -0.02, 0.0);
				if (i == 2) {
					level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0.0, 0.0, 0.0);
				}
			}
			// Draw faint trailing chain links stretching slightly back toward the shooter
			Entity owner = getOwner();
			if (owner != null && tickCount <= 18) {
				Vec3 fromOwner = owner.getEyePosition().add(0.0, -0.25, 0.0);
				double dist = curr.distanceTo(fromOwner);
				if (dist > 1.0 && dist < 36.0) {
					int links = Math.min(10, (int) (dist * 0.6));
					for (int k = 1; k <= links; k++) {
						double t = k / (double) (links + 1);
						Vec3 lp = fromOwner.lerp(curr, t);
						double sag = Math.sin(t * Math.PI) * Math.min(1.2, dist * 0.06);
						level().addParticle(CHAIN_DUST, lp.x, lp.y - sag, lp.z, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		if (tickCount > LIFETIME) {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity hit = result.getEntity();
		Entity owner = getOwner();
		DamageSource src = owner instanceof Player player
				? level.damageSources().playerAttack(player)
				: level.damageSources().thrown(this, owner);

		if (hit instanceof LivingEntity target && TechWeaponsA.canDamage(owner, target)) {
			boolean airborne = !target.onGround();
			float dmg = IMPACT_DAMAGE + (airborne ? AIRBORNE_BONUS : 0.0f);
			target.hurtServer(level, src, dmg);
			target.addEffect(new MobEffectInstance(TechWeaponsA.ANCHORED, PIN_TICKS, 0), owner);
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PIN_TICKS, 4), owner);

			// Immediate downward ground-pin slam!
			target.setDeltaMovement(0.0, airborne ? -0.85 : -0.25, 0.0);
			target.needsSync = true;

			impactEffects(level, result.getLocation(), src, target);
		}
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Entity owner = getOwner();
		DamageSource src = owner instanceof Player player
				? level.damageSources().playerAttack(player)
				: level.damageSources().thrown(this, owner);
		impactEffects(level, result.getLocation(), src, null);
		discard();
	}

	private void impactEffects(ServerLevel level, Vec3 at, DamageSource src, LivingEntity primary) {
		Entity owner = getOwner();
		double radius = 2.6;
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(radius), e -> e != primary && TechWeaponsA.canDamage(owner, e))) {
			if (mob.position().distanceToSqr(at) <= radius * radius) {
				mob.hurtServer(level, src, 4.5f);
				mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), owner);
			}
		}
		level.sendParticles(CHAIN_DUST, at.x, at.y + 0.15, at.z, 20, 0.45, 0.3, 0.45, 0.08);
		level.sendParticles(BRONZE_DUST, at.x, at.y + 0.15, at.z, 12, 0.35, 0.25, 0.35, 0.06);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.2, at.z, 14, 0.4, 0.3, 0.4, 0.2);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.75f, 0.65f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2f, 0.75f);
	}
}
