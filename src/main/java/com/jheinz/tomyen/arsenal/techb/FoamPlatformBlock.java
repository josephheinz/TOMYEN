package com.jheinz.tomyen.arsenal.techb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Temporary glowing warm amber-gold bouncy &amp; climbable foam platform created by {@link PlatformFoamGunItem}.
 * Listed in {@code minecraft:climbable} so players can climb all four sides like a scaffolding/vine ledge,
 * negates fall damage and bounces like slime, and dissolves harmlessly after ~45 seconds (4 x 225 ticks).
 */
public class FoamPlatformBlock extends Block {
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
	/** 225 ticks per stage x 4 stages = 900 ticks (45 seconds). */
	public static final int STAGE_TICKS = 225;
	private static final DustParticleOptions FOAM_FIZZ = new DustParticleOptions(0xFFD878, 0.9f);

	public FoamPlatformBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this)) {
			level.scheduleTick(pos, this, STAGE_TICKS);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int stage = state.getValue(STAGE);
		if (stage < 3) {
			level.setBlock(pos, state.setValue(STAGE, stage + 1), Block.UPDATE_CLIENTS);
			level.scheduleTick(pos, this, STAGE_TICKS);
		} else {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			level.sendParticles(FOAM_FIZZ, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					8, 0.35, 0.35, 0.35, 0.04);
			level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.45f, 1.35f);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int stage = state.getValue(STAGE);
		if (stage >= 2 && random.nextInt(stage == 3 ? 3 : 8) == 0) {
			level.addParticle(FOAM_FIZZ,
					pos.getX() + random.nextDouble(),
					pos.getY() + 1.05,
					pos.getZ() + random.nextDouble(),
					0.0, 0.04, 0.0);
		}
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
		if (!entity.isSuppressingBounce()) {
			entity.causeFallDamage(fallDistance, 0.0f, level.damageSources().fall());
		} else {
			super.fallOn(level, state, pos, entity, fallDistance);
		}
	}

	@Override
	public float getBounceRestitution() {
		return 0.85f;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE);
	}
}
