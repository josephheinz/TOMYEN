package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import com.jheinz.tomyen.neuralink.NeuralinkItem;

/**
 * The brain of a Data Center: aggregates every nearby/wired Server Rack, Liquid Chiller and Overclock Switch, runs
 * streamlined Model Tier (1..5) training, triggers the Emergency Kill-Switch, and links wearables/drones.
 */
public class ClusterTerminalBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty ONLINE = BooleanProperty.create("online");
	public static final BooleanProperty ALERT = BooleanProperty.create("alert");

	public ClusterTerminalBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(ONLINE, false)
				.setValue(ALERT, false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ClusterTerminalBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, DataCenters.CLUSTER_TERMINAL_ENTITY, ClusterTerminalBlockEntity::serverTick) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && placer instanceof ServerPlayer player
				&& level.getBlockEntity(pos) instanceof ClusterTerminalBlockEntity terminal) {
			terminal.setOwner(player.getUUID());
			ClusterRegistry.setPrimary(player.getUUID(), new ClusterPos(level.dimension(), pos.immutable()));
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (stack.is(DataCenters.ENCRYPTED_DATA_DRIVE)) {
			if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
					&& level.getBlockEntity(pos) instanceof ClusterTerminalBlockEntity terminal) {
				EncryptedDriveLoot.decryptAt((ServerLevel) level, pos, serverPlayer, stack, terminal);
			}
			return InteractionResult.SUCCESS;
		}
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			ClusterPos link = new ClusterPos(level.dimension(), pos.immutable());
			if (stack.is(DataCenters.DATA_LINKER) || stack.is(DataCenters.DEEPFAKE_MASK)
					|| stack.is(DataCenters.COMPUTE_DRONE_ITEM) || stack.is(DataCenters.ORBITAL_SCANNER)
					|| stack.is(DataCenters.NEURAL_COPILOT) || stack.is(DataCenters.DRONE_CONTROLLER)
					|| stack.getItem() instanceof NeuralinkItem) {
				stack.set(DataCenters.LINKED_TERMINAL, link);
				ClusterRegistry.setPrimary(serverPlayer.getUUID(), link);
				serverPlayer.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.linked",
						stack.getHoverName(), pos.toShortString()).withStyle(ChatFormatting.AQUA));
				return InteractionResult.SUCCESS;
			}
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ClusterTerminalBlockEntity terminal) {
			player.openMenu((MenuProvider) terminal);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		ClusterRegistry.unregister(level, pos);
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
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
		builder.add(FACING, ONLINE, ALERT);
	}
}
