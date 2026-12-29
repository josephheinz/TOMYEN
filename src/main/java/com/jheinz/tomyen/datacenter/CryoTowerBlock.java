package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Era-3 industrial Cryo Cooling Tower: delivers +400 base cooling (+600 if touching Packed/Blue Ice) and vents
 * frosty cryo-steam plumes when cooling an active Data Center cluster.
 */
public class CryoTowerBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

	public static final int BASE_COOLING = 400;
	public static final int ICE_BOOSTED_COOLING = 600;

	public CryoTowerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
	}

	public static int coolingAt(Level level, BlockPos pos) {
		for (Direction dir : Direction.values()) {
			BlockState ns = level.getBlockState(pos.relative(dir));
			if (ns.is(Blocks.BLUE_ICE) || ns.is(Blocks.PACKED_ICE)) {
				return ICE_BOOSTED_COOLING;
			}
		}
		return BASE_COOLING;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ACTIVE)) {
			return;
		}
		if (random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.CLOUD,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.35,
					pos.getY() + 1.45,
					pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.35,
					0.0, 0.08, 0.0);
		}
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SNOWFLAKE,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
					pos.getY() + 0.8 + random.nextDouble() * 0.5,
					pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
					0.0, -0.02, 0.0);
		}
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, ACTIVE);
	}
}
