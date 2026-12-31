package com.jheinz.tomyen.arsenal.techb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Pressurized foam glob fired by {@link PlatformFoamGunItem}. Expands into a 3x3 horizontal bouncy/climbable
 * {@link FoamPlatformBlock} ledge on impact with any cave wall, floor, or ceiling.
 */
public class FoamGlobEntity extends ThrowableItemProjectile {
	private static final DustParticleOptions FOAM_DUST = new DustParticleOptions(0xF5B53D, 1.3f);

	public FoamGlobEntity(EntityType<? extends FoamGlobEntity> type, Level level) {
		super(type, level);
	}

	public FoamGlobEntity(Level level, LivingEntity shooter) {
		super(TechWeaponsB.FOAM_GLOB, shooter, level, new ItemStack(Items.HONEYCOMB));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.HONEYCOMB;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.038;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			level().addParticle(FOAM_DUST, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
		} else if (tickCount > 140) {
			discard();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (level() instanceof ServerLevel serverLevel) {
			Direction face = result.getDirection();
			BlockPos anchor = result.getBlockPos().relative(face);
			// When hitting a wall, shift center 1 block outward from the wall so a full 3x3 ledge projects out cleanly!
			if (face.getAxis().isHorizontal()) {
				BlockPos shifted = anchor.relative(face);
				if (canPlaceFoam(serverLevel, shifted)) {
					anchor = shifted;
				}
			}
			expandPlatform(serverLevel, anchor);
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (level() instanceof ServerLevel serverLevel) {
			Entity target = result.getEntity();
			if (target instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), getOwner());
				living.push(getDeltaMovement().x * 0.4, 0.25, getDeltaMovement().z * 0.4);
			}
			expandPlatform(serverLevel, target.blockPosition().below());
			discard();
		}
	}

	private static void expandPlatform(ServerLevel level, BlockPos center) {
		BlockState foam = TechWeaponsB.FOAM_PLATFORM.defaultBlockState();
		int placed = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos pos = center.offset(dx, 0, dz);
				if (canPlaceFoam(level, pos)) {
					level.setBlock(pos, foam, Block.UPDATE_ALL);
					level.scheduleTick(pos, TechWeaponsB.FOAM_PLATFORM, FoamPlatformBlock.STAGE_TICKS);
					level.sendParticles(FOAM_DUST, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
							6, 0.35, 0.25, 0.35, 0.03);
					placed++;
				}
			}
		}
		if (placed > 0) {
			level.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
					10, 0.9, 0.2, 0.9, 0.03);
			level.playSound(null, center, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 1.0f, 1.15f);
			level.playSound(null, center, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 1.3f);
		}
	}

	private static boolean canPlaceFoam(ServerLevel level, BlockPos pos) {
		if (!level.isInWorldBounds(pos)) {
			return false;
		}
		BlockState existing = level.getBlockState(pos);
		return existing.isAir() || existing.canBeReplaced();
	}
}
