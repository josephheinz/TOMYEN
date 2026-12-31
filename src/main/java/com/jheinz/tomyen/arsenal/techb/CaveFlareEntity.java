package com.jheinz.tomyen.arsenal.techb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/** Glowing amber signal flare launched by {@link CaveFlareLauncherItem}. Sticks to walls, ceilings, or floors. */
public class CaveFlareEntity extends ThrowableItemProjectile {
	private static final DustParticleOptions AMBER_TRAIL = new DustParticleOptions(0xFFAA22, 1.15f);

	public CaveFlareEntity(EntityType<? extends CaveFlareEntity> type, Level level) {
		super(type, level);
	}

	public CaveFlareEntity(Level level, LivingEntity shooter) {
		super(TechWeaponsB.CAVE_FLARE, shooter, level, new ItemStack(Items.BLAZE_POWDER));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.BLAZE_POWDER;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.022;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0.0, -0.01, 0.0);
			level().addParticle(AMBER_TRAIL, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
		} else if (tickCount > 160) {
			discard();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (level() instanceof ServerLevel serverLevel) {
			Direction face = result.getDirection();
			BlockPos placePos = result.getBlockPos().relative(face);
			if (serverLevel.isInWorldBounds(placePos) && serverLevel.getBlockState(placePos).canBeReplaced()
					&& serverLevel.getFluidState(placePos).isEmpty()) {
				BlockState flare = TechWeaponsB.STICKY_FLARE.defaultBlockState()
						.setValue(StickyFlareBlock.FACING, face)
						.setValue(StickyFlareBlock.STAGE, 0);
				serverLevel.setBlock(placePos, flare, Block.UPDATE_ALL);
				serverLevel.scheduleTick(placePos, TechWeaponsB.STICKY_FLARE, StickyFlareBlock.STAGE_TICKS);
				serverLevel.playSound(null, placePos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.65f, 1.45f);
				serverLevel.sendParticles(ParticleTypes.LAVA, placePos.getX() + 0.5, placePos.getY() + 0.5, placePos.getZ() + 0.5,
						8, 0.15, 0.15, 0.15, 0.04);
			}
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (level() instanceof ServerLevel serverLevel) {
			Entity target = result.getEntity();
			target.igniteForSeconds(5.0f);
			target.hurtServer(serverLevel, serverLevel.damageSources().onFire(), 4.0f);
			serverLevel.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(),
					14, 0.3, 0.3, 0.3, 0.06);
			serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
					SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
			discard();
		}
	}
}
