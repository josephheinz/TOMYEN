package com.jheinz.tomyen.boss.matriarch;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pressurized abyssal water-sludge orb fired in a 3-bolt fan by the {@link DreadCatfishMatriarch}.
 * Cuts swiftly through air and water, splashing on impact to deal damage and inflict brief
 * Slowness, Blindness, and Mining Fatigue I.
 */
public class AbyssalBrineProjectile extends ThrowableItemProjectile {
	private static final double SPLASH_RADIUS = 1.85;
	private static final float DIRECT_DAMAGE = 7.5f;
	private static final float SPLASH_DAMAGE = 5.0f;
	private static final int MAX_AGE = 100;
	private static final DustParticleOptions CYAN_DUST = new DustParticleOptions(0x32ECFA, 1.15f);
	private static final DustParticleOptions SLUDGE_DUST = new DustParticleOptions(0x3A5834, 1.0f);

	public AbyssalBrineProjectile(EntityType<? extends AbyssalBrineProjectile> type, Level level) {
		super(type, level);
	}

	public AbyssalBrineProjectile(Level level, LivingEntity shooter) {
		super(MatriarchBoss.ABYSSAL_BRINE, shooter, level, new ItemStack(Items.PRISMARINE_CRYSTALS));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.PRISMARINE_CRYSTALS;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.025;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof DreadCatfishMatriarch) && super.canHitEntity(entity);
	}

	@Override
	public void tick() {
		Vec3 prevVel = getDeltaMovement();
		super.tick();
		if (tickCount > MAX_AGE) {
			discard();
			return;
		}
		// Pressurized jet resists water drag so underwater volleys remain fast and threatening.
		if (isInWater() && prevVel.lengthSqr() > 0.04) {
			setDeltaMovement(prevVel.scale(0.985).add(0.0, -0.01, 0.0));
		}
		if (level().isClientSide() && !isRemoved()) {
			level().addParticle(CYAN_DUST, getX(), getY() + 0.15, getZ(), 0.0, 0.0, 0.0);
			if (tickCount % 2 == 0) {
				level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH,
						getX(), getY() + 0.15, getZ(), 0.0, 0.02, 0.0);
			}
		}
	}

	@Override
	public void handleEntityEvent(@EntityEvent.Value byte id) {
		if (id == EntityEvent.DEATH) {
			for (int i = 0; i < 18; i++) {
				level().addParticle(ParticleTypes.SPLASH, getX(), getY() + 0.2, getZ(),
						random.nextGaussian() * 0.24, 0.1 + random.nextFloat() * 0.2, random.nextGaussian() * 0.24);
			}
			for (int i = 0; i < 10; i++) {
				level().addParticle(i % 2 == 0 ? CYAN_DUST : SLUDGE_DUST,
						getX() + random.nextGaussian() * 0.25, getY() + 0.2 + random.nextGaussian() * 0.2,
						getZ() + random.nextGaussian() * 0.25, 0.0, 0.03, 0.0);
			}
			level().addParticle(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.2, getZ(), 0.0, 0.04, 0.0);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 at = result.getLocation();
		Entity owner = getOwner();
		Entity direct = result instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
		DamageSource source = damageSources().thrown(this, owner);

		if (direct instanceof LivingEntity victim && victim.isAlive() && !(victim instanceof DreadCatfishMatriarch)) {
			if (victim.hurtServer(level, source, DIRECT_DAMAGE)) {
				applyBrineEffects(victim, owner);
			}
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SPLASH_RADIUS),
				e -> e.isAlive() && e != direct && !(e instanceof DreadCatfishMatriarch)
						&& e.distanceToSqr(at) <= SPLASH_RADIUS * SPLASH_RADIUS)) {
			double dist = Math.sqrt(victim.distanceToSqr(at));
			float falloff = (float) Math.max(0.4, 1.0 - dist / (SPLASH_RADIUS + 0.5));
			if (victim.hurtServer(level, source, SPLASH_DAMAGE * falloff)) {
				applyBrineEffects(victim, owner);
			}
		}

		level.broadcastEntityEvent(this, EntityEvent.DEATH);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH, SoundSource.HOSTILE,
				1.1f, 0.85f + random.nextFloat() * 0.25f);
		discard();
	}

	private static void applyBrineEffects(LivingEntity victim, Entity owner) {
		victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), owner);
		victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0), owner);
		victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 100, 0), owner);
	}
}
