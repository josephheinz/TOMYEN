package com.jheinz.tomyen.arsenal.techa;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Pressurized icy-cyan cryo-foam glob fired by the {@link CryoFoamCannonItem}. Chills and rapidly encases targets in
 * {@link TechWeaponsA#CRYO_FROZEN}; splashes frosty foam on blocks and puts out fire.
 */
public class CryoFoamEntity extends ThrowableItemProjectile {
	private static final int LIFETIME = 34;
	private static final float DIRECT_DAMAGE = 2.5f;
	private static final int CHILL_TICKS = 75;
	private static final int FROZEN_DURATION = 120;
	private static final DustParticleOptions FOAM_DUST = new DustParticleOptions(0x7DF5ED, 1.15f);

	public CryoFoamEntity(EntityType<? extends CryoFoamEntity> type, Level level) {
		super(type, level);
	}

	public CryoFoamEntity(Level level, LivingEntity shooter, Vec3 pos) {
		super(TechWeaponsA.CRYO_FOAM, pos.x, pos.y, pos.z, level, Items.SNOWBALL.getDefaultInstance());
		setOwner(shooter);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.SNOWBALL;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.025;
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved()) {
			return;
		}
		if (level().isClientSide()) {
			Vec3 p = position();
			level().addParticle(FOAM_DUST, p.x, p.y, p.z, 0.0, 0.01, 0.0);
			if (random.nextInt(2) == 0) {
				level().addParticle(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 0.0, 0.02, 0.0);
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
		if (hit instanceof LivingEntity target && TechWeaponsA.canDamage(getOwner(), target)) {
			target.hurtServer(level, level.damageSources().freeze(), DIRECT_DAMAGE);
			if (target.isOnFire()) {
				target.extinguishFire();
			}
			boolean alreadyChilled = target.hasEffect(MobEffects.SLOWNESS) || target.getTicksFrozen() >= 70;
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 2), getOwner());
			if (target.canFreeze()) {
				int next = Math.min(target.getTicksRequiredToFreeze() + 50, Math.max(0, target.getTicksFrozen()) + CHILL_TICKS);
				target.setTicksFrozen(next);
			}
			if (alreadyChilled || !target.canFreeze()) {
				boolean newlyFrozen = !target.hasEffect(TechWeaponsA.CRYO_FROZEN);
				target.addEffect(new MobEffectInstance(TechWeaponsA.CRYO_FROZEN, FROZEN_DURATION, 0), getOwner());
				if (newlyFrozen) {
					level.playSound(null, target.getX(), target.getY(0.5), target.getZ(),
							SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 0.9f, 1.45f);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
							target.getX(), target.getY(0.5), target.getZ(), 14, 0.35, 0.45, 0.35, 0.08);
				}
			}
			level.sendParticles(FOAM_DUST, result.getLocation().x, result.getLocation().y, result.getLocation().z,
					8, 0.25, 0.25, 0.25, 0.04);
			level.sendParticles(ParticleTypes.SNOWFLAKE, result.getLocation().x, result.getLocation().y, result.getLocation().z,
					6, 0.25, 0.25, 0.25, 0.05);
		}
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 at = result.getLocation();
		BlockPos pos = result.getBlockPos();
		BlockPos above = pos.relative(result.getDirection());
		if (level.getBlockState(above).is(Blocks.FIRE) || level.getBlockState(above).is(Blocks.SOUL_FIRE)) {
			level.removeBlock(above, false);
		}
		// Small frosty splash zone chills mobs standing right at impact
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(1.8), e -> TechWeaponsA.canDamage(getOwner(), e))) {
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), getOwner());
			if (mob.canFreeze()) {
				mob.setTicksFrozen(Math.min(mob.getTicksRequiredToFreeze() + 30, mob.getTicksFrozen() + 45));
			}
		}
		level.sendParticles(FOAM_DUST, at.x, at.y + 0.05, at.z, 10, 0.35, 0.15, 0.35, 0.04);
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.1, at.z, 6, 0.35, 0.15, 0.35, 0.03);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 0.45f, 1.4f);
		discard();
	}
}
