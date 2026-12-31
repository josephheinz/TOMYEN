package com.jheinz.tomyen.arsenal.techb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Thrown spy briefcase that unfolds into a {@link DeployedTurretBlock} on landing.
 * If the landing space is blocked, refunds the briefcase cleanly as a dropped item.
 */
public class ThrownBriefcaseEntity extends ThrowableItemProjectile {
	public ThrownBriefcaseEntity(EntityType<? extends ThrownBriefcaseEntity> type, Level level) {
		super(type, level);
	}

	public ThrownBriefcaseEntity(Level level, LivingEntity thrower, ItemStack stack) {
		super(TechWeaponsB.THROWN_BRIEFCASE, thrower, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return TechWeaponsB.TURRET_BRIEFCASE;
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (level() instanceof ServerLevel serverLevel && !isRemoved()) {
			BlockPos target = result.getBlockPos().relative(result.getDirection());
			deployOrRefund(serverLevel, target);
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (level() instanceof ServerLevel serverLevel && !isRemoved()) {
			deployOrRefund(serverLevel, result.getEntity().blockPosition());
			discard();
		}
	}

	private void deployOrRefund(ServerLevel level, BlockPos initialPos) {
		BlockPos deployPos = findSpot(level, initialPos);
		if (deployPos == null) {
			spawnAtLocation(level, new ItemStack(TechWeaponsB.TURRET_BRIEFCASE));
			return;
		}
		Direction facing = getOwner() != null
				? getOwner().getDirection()
				: Direction.fromYRot(Math.toDegrees(Math.atan2(-getDeltaMovement().x, getDeltaMovement().z)));
		BlockState state = TechWeaponsB.DEPLOYED_TURRET.defaultBlockState()
				.setValue(DeployedTurretBlock.FACING, facing)
				.setValue(DeployedTurretBlock.FIRING, false);
		level.setBlock(deployPos, state, Block.UPDATE_ALL);
		if (level.getBlockEntity(deployPos) instanceof DeployedTurretBlockEntity turret && getOwner() != null) {
			turret.setOwnerUuid(getOwner().getUUID());
		}
		level.playSound(null, deployPos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.0f, 1.25f);
		level.playSound(null, deployPos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 1.4f);
		level.sendParticles(ParticleTypes.CLOUD, deployPos.getX() + 0.5, deployPos.getY() + 0.4, deployPos.getZ() + 0.5,
				12, 0.3, 0.25, 0.3, 0.04);
	}

	private static BlockPos findSpot(ServerLevel level, BlockPos base) {
		for (int dy = 0; dy <= 2; dy++) {
			BlockPos p = base.above(dy);
			if (level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty()) {
				// Prefer dropping down 1 block onto solid ground if floating directly above air
				BlockPos below = p.below();
				if (dy == 0 && level.getBlockState(below).canBeReplaced() && level.getFluidState(below).isEmpty()
						&& !level.getBlockState(below.below()).canBeReplaced()) {
					return below;
				}
				return p;
			}
		}
		return null;
	}
}
