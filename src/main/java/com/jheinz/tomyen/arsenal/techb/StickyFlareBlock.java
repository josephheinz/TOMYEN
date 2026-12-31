package com.jheinz.tomyen.arsenal.techb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sticky light-level-15 amber flare attached to any cave wall, floor, or ceiling.
 * Emits cozy falling ember sparks and burns for 3 minutes (4 stages x 900 ticks = 3,600 ticks) before extinguishing!
 */
public class StickyFlareBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
	/** 900 ticks x 4 stages = 3,600 ticks (3 full minutes). */
	public static final int STAGE_TICKS = 900;

	private static final VoxelShape SHAPE_UP = Block.box(5.0, 0.0, 5.0, 11.0, 9.5, 11.0);
	private static final VoxelShape SHAPE_DOWN = Block.box(5.0, 6.5, 5.0, 11.0, 16.0, 11.0);
	private static final VoxelShape SHAPE_NORTH = Block.box(5.0, 5.0, 6.5, 11.0, 11.0, 16.0);
	private static final VoxelShape SHAPE_SOUTH = Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 9.5);
	private static final VoxelShape SHAPE_WEST = Block.box(6.5, 5.0, 5.0, 16.0, 11.0, 11.0);
	private static final VoxelShape SHAPE_EAST = Block.box(0.0, 5.0, 5.0, 9.5, 11.0, 11.0);
	private static final DustParticleOptions EMBER = new DustParticleOptions(0xFFAE33, 0.9f);

	public StickyFlareBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(STAGE, 0));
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
			level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					8, 0.15, 0.15, 0.15, 0.02);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35f, 1.8f);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		Direction facing = state.getValue(FACING);
		double cx = pos.getX() + 0.5 - facing.getStepX() * 0.08;
		double cy = pos.getY() + 0.5 - facing.getStepY() * 0.08;
		double cz = pos.getZ() + 0.5 - facing.getStepZ() * 0.08;
		level.addParticle(ParticleTypes.FLAME, cx, cy, cz, 0.0, 0.01, 0.0);
		if (random.nextInt(2) == 0) {
			level.addParticle(EMBER, cx + (random.nextDouble() - 0.5) * 0.18, cy, cz + (random.nextDouble() - 0.5) * 0.18,
					(random.nextDouble() - 0.5) * 0.02, -0.04, (random.nextDouble() - 0.5) * 0.02);
		}
		if (random.nextInt(8) == 0) {
			level.addParticle(ParticleTypes.LAVA, cx, cy, cz, 0.0, -0.02, 0.0);
		}
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (direction == state.getValue(FACING).getOpposite() && neighborState.isAir()) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case DOWN -> SHAPE_DOWN;
			case NORTH -> SHAPE_NORTH;
			case SOUTH -> SHAPE_SOUTH;
			case WEST -> SHAPE_WEST;
			case EAST -> SHAPE_EAST;
			default -> SHAPE_UP;
		};
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STAGE);
	}
}
