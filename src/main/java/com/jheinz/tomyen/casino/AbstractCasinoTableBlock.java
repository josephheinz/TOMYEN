package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared 3x2 multi-block master base for Roulette, Blackjack, and Craps tables.
 * Places 5 companion {@link CasinoTablePartBlock} blocks across its 3x2 footprint, renders cleanly through its
 * {@link net.minecraft.client.renderer.blockentity.BlockEntityRenderer}, and routes exact (u, v) surface clicks!
 */
public abstract class AbstractCasinoTableBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);

	protected AbstractCasinoTableBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		Level level = context.getLevel();
		BlockPos master = context.getClickedPos();
		for (int px = 0; px < TableCoords.WIDTH; px++) {
			for (int pz = 0; pz < TableCoords.DEPTH; pz++) {
				if (px == 0 && pz == 0) continue;
				BlockPos p = TableCoords.partPos(master, facing, px, pz);
				if (!level.getBlockState(p).canBeReplaced(context)) {
					if (context.getPlayer() instanceof ServerPlayer sp) {
						sp.sendOverlayMessage(Component.literal("Need a clear 3x2 area for this casino table!")
								.withStyle(ChatFormatting.RED));
					}
					return null;
				}
			}
		}
		return defaultBlockState().setValue(FACING, facing);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level.isClientSide()) return;
		Direction facing = state.getValue(FACING);
		for (int px = 0; px < TableCoords.WIDTH; px++) {
			for (int pz = 0; pz < TableCoords.DEPTH; pz++) {
				if (px == 0 && pz == 0) continue;
				BlockPos p = TableCoords.partPos(pos, facing, px, pz);
				level.setBlock(p, Casinos.TABLE_PART.defaultBlockState()
						.setValue(CasinoTablePartBlock.FACING, facing)
						.setValue(CasinoTablePartBlock.PART_X, px)
						.setValue(CasinoTablePartBlock.PART_Z, pz), Block.UPDATE_ALL);
			}
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (level.getBlockEntity(pos) instanceof DiegeticTableBlockEntity table) {
			double[] uv = TableCoords.worldToTable(pos, state.getValue(FACING), hit.getLocation());
			table.onTableInteract(sp, stack, uv[0], uv[1]);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (level.getBlockEntity(pos) instanceof DiegeticTableBlockEntity table) {
			double[] uv = TableCoords.worldToTable(pos, state.getValue(FACING), hit.getLocation());
			table.onTableInteract(sp, ItemStack.EMPTY, uv[0], uv[1]);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel sl) {
			destroyWholeTable(sl, pos, state, !player.isCreative());
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	public void destroyWholeTable(ServerLevel level, BlockPos master, BlockState masterState, boolean dropTableItem) {
		if (level.getBlockEntity(master) instanceof DiegeticTableBlockEntity table) {
			table.refundAllChips(level, master);
		}
		Direction facing = masterState.getValue(FACING);
		for (int px = 0; px < TableCoords.WIDTH; px++) {
			for (int pz = 0; pz < TableCoords.DEPTH; pz++) {
				BlockPos p = TableCoords.partPos(master, facing, px, pz);
				if (p.equals(master)) continue;
				if (level.getBlockState(p).is(Casinos.TABLE_PART)) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		level.setBlock(master, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		if (dropTableItem) {
			Containers.dropItemStack(level, master.getX() + 0.5, master.getY() + 0.5, master.getZ() + 0.5,
					new ItemStack(this.asItem()));
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}
}
