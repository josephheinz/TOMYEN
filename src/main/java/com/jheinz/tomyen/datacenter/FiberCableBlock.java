package com.jheinz.tomyen.datacenter;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Slim glowing fiber-optic conduit that dynamically connects (like redstone / conduits) to neighboring cables and
 * Data Center blocks in all 6 directions. Lights up bright cyan when carrying compute, or red-orange when hot.
 */
public class FiberCableBlock extends Block {
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
	public static final BooleanProperty HOT = BooleanProperty.create("hot");
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
	public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
	public static final BooleanProperty EAST = BlockStateProperties.EAST;
	public static final BooleanProperty WEST = BlockStateProperties.WEST;
	public static final BooleanProperty UP = BlockStateProperties.UP;
	public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

	private static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = Map.of(
			Direction.NORTH, NORTH,
			Direction.SOUTH, SOUTH,
			Direction.EAST, EAST,
			Direction.WEST, WEST,
			Direction.UP, UP,
			Direction.DOWN, DOWN);

	private static final VoxelShape HUB_SHAPE = Block.box(4.8, 0.0, 4.8, 11.2, 4.0, 11.2);
	private static final VoxelShape NORTH_SHAPE = Block.box(5.0, 0.0, 0.0, 11.0, 3.6, 5.0);
	private static final VoxelShape SOUTH_SHAPE = Block.box(5.0, 0.0, 11.0, 11.0, 3.6, 16.0);
	private static final VoxelShape WEST_SHAPE = Block.box(0.0, 0.0, 5.0, 5.0, 3.6, 11.0);
	private static final VoxelShape EAST_SHAPE = Block.box(11.0, 0.0, 5.0, 16.0, 3.6, 11.0);
	private static final VoxelShape UP_SHAPE = Block.box(5.0, 3.6, 5.0, 11.0, 16.0, 11.0);

	public FiberCableBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(ACTIVE, false)
				.setValue(HOT, false)
				.setValue(NORTH, false)
				.setValue(SOUTH, false)
				.setValue(EAST, false)
				.setValue(WEST, false)
				.setValue(UP, false)
				.setValue(DOWN, false));
	}

	public static boolean canConnect(BlockState state) {
		return state.is(DataCenters.FIBER_CABLE)
				|| state.is(DataCenters.SERVER_RACK)
				|| state.is(DataCenters.CLUSTER_TERMINAL)
				|| state.is(DataCenters.LIQUID_CHILLER)
				|| state.is(DataCenters.CRYO_TOWER)
				|| state.is(DataCenters.QUANTUM_CRYO_CORE)
				|| state.is(DataCenters.CLUSTER_UPLINK)
				|| state.is(DataCenters.OVERCLOCK_SWITCH)
				|| state.is(DataCenters.SLOP_MILL)
				|| state.is(DataCenters.AI_KIOSK)
				|| state.is(DataCenters.VC_TERMINAL)
				|| state.is(DataCenters.BRAINROT_TOWER)
				|| state.is(DataCenters.AI_SYNTHESIZER)
				|| state.is(DataCenters.STORAGE_CORE)
				|| state.is(DataCenters.AI_TURRET)
				|| state.is(DataCenters.AUTO_FABRICATOR)
				|| state.is(DataCenters.ENCHANT_SYNTHESIZER)
				|| state.is(DataCenters.WORLD_CONTROLLER)
				|| state.is(DataCenters.TRANSMUTATION_TABLE)
				|| state.is(DataCenters.FIBER_POWER_GENERATOR)
				|| state.is(DataCenters.REFORGE_ANVIL);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockGetter level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		return defaultBlockState()
				.setValue(NORTH, canConnect(level.getBlockState(pos.north())))
				.setValue(SOUTH, canConnect(level.getBlockState(pos.south())))
				.setValue(EAST, canConnect(level.getBlockState(pos.east())))
				.setValue(WEST, canConnect(level.getBlockState(pos.west())))
				.setValue(UP, canConnect(level.getBlockState(pos.above())))
				.setValue(DOWN, canConnect(level.getBlockState(pos.below())));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		BooleanProperty prop = PROPERTY_BY_DIRECTION.get(direction);
		if (prop != null) {
			return state.setValue(prop, canConnect(neighbourState));
		}
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = HUB_SHAPE;
		if (state.getValue(NORTH)) shape = Shapes.or(shape, NORTH_SHAPE);
		if (state.getValue(SOUTH)) shape = Shapes.or(shape, SOUTH_SHAPE);
		if (state.getValue(WEST)) shape = Shapes.or(shape, WEST_SHAPE);
		if (state.getValue(EAST)) shape = Shapes.or(shape, EAST_SHAPE);
		if (state.getValue(UP)) shape = Shapes.or(shape, UP_SHAPE);
		return shape;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE, HOT, NORTH, SOUTH, EAST, WEST, UP, DOWN);
	}
}
