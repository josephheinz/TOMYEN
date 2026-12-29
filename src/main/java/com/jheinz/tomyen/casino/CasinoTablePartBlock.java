package com.jheinz.tomyen.casino;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Companion block occupying the other 5 tiles of a 3x2 diegetic Casino Table.
 * Routes all right-clicks (with exact sub-block hit coordinates) and breaks straight to the master table block!
 */
public class CasinoTablePartBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty PART_X = IntegerProperty.create("part_x", 0, 2);
	public static final IntegerProperty PART_Z = IntegerProperty.create("part_z", 0, 1);
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);

	public CasinoTablePartBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.SOUTH)
				.setValue(PART_X, 1)
				.setValue(PART_Z, 0));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	public static BlockPos masterPos(BlockPos pos, BlockState state) {
		return TableCoords.masterFromPart(pos, state.getValue(FACING), state.getValue(PART_X), state.getValue(PART_Z));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		return forwardInteract(state, level, pos, player, stack, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return forwardInteract(state, level, pos, player, ItemStack.EMPTY, hit);
	}

	private static InteractionResult forwardInteract(BlockState state, Level level, BlockPos pos, Player player,
			ItemStack stack, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos master = masterPos(pos, state);
		if (level.getBlockEntity(master) instanceof DiegeticTableBlockEntity table) {
			double[] uv = TableCoords.worldToTable(master, state.getValue(FACING), hit.getLocation());
			table.onTableInteract(sp, stack, uv[0], uv[1]);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel sl) {
			BlockPos master = masterPos(pos, state);
			BlockState ms = sl.getBlockState(master);
			if (ms.getBlock() instanceof AbstractCasinoTableBlock tableBlock) {
				tableBlock.destroyWholeTable(sl, master, ms, !player.isCreative());
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART_X, PART_Z);
	}
}
