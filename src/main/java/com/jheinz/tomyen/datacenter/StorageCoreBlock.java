package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Smart Storage Core: indexes every chest & barrel within radius (scaling with your Data Center's Model Tier) into
 * one browsable, paged, one-click deposit/withdraw terminal. Sneak-right-click to deposit matching items instantly!
 */
public class StorageCoreBlock extends BaseEntityBlock {
	public static final BooleanProperty ONLINE = BooleanProperty.create("online");

	public StorageCoreBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(ONLINE, false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StorageCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, DataCenters.STORAGE_CORE_ENTITY, StorageCoreBlockEntity::serverTick) : null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			if (stack.is(DataCenters.DATA_LINKER) || stack.is(DataCenters.COMPUTE_DRONE_ITEM)
					|| stack.is(DataCenters.DRONE_CONTROLLER)) {
				ClusterPos storageLink = new ClusterPos(level.dimension(), pos.immutable());
				stack.set(DataCenters.LINKED_STORAGE, storageLink);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.4f);
				serverPlayer.sendOverlayMessage(Component.literal("Linked " + stack.getHoverName().getString()
						+ " -> Storage Core @ " + pos.toShortString()).withStyle(ChatFormatting.AQUA));
				return InteractionResult.SUCCESS;
			}
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
				&& level.getBlockEntity(pos) instanceof StorageCoreBlockEntity core) {
			if (!core.isOnline()) {
				serverPlayer.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.offline")
						.withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
			if (serverPlayer.isShiftKeyDown()) {
				int moved = core.depositMatching(serverPlayer);
				serverPlayer.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.storage_sorted", moved)
						.withStyle(ChatFormatting.AQUA));
			} else {
				serverPlayer.openMenu((MenuProvider) core);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ONLINE);
	}
}
