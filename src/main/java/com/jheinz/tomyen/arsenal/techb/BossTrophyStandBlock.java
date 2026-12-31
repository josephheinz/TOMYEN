package com.jheinz.tomyen.arsenal.techb;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Boss Trophy Stand: sculpted deepslate, oak &amp; gilded brass pedestal that displays mounted boss drops,
 * mob heads/skulls, or rare trophies rotating gently above the cradle and radiates a base-wide 16-block aura buff!
 */
public class BossTrophyStandBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 13.0, 15.0);

	public BossTrophyStandBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BossTrophyStandBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, TechWeaponsB.BOSS_TROPHY_STAND_ENTITY, BossTrophyStandBlockEntity::serverTick)
				: null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof BossTrophyStandBlockEntity stand)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!BossTrophyStandBlockEntity.isEligibleTrophy(stack)) {
			if (!stand.trophy().isEmpty()) {
				return InteractionResult.TRY_WITH_EMPTY_HAND;
			}
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.tomyen.boss_trophy_stand.not_trophy")
						.withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.SUCCESS;
		}

		if (!level.isClientSide()) {
			ItemStack previous = stand.trophy().copy();
			ItemStack toMount = stack.copyWithCount(1);
			if (!player.hasInfiniteMaterials()) {
				stack.shrink(1);
			}
			stand.setTrophy(toMount);
			if (!previous.isEmpty() && !player.getInventory().add(previous)) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, previous);
			}
			level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.1f);
			level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.55f, 1.45f);
			((ServerLevel) level).sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
					16, 0.25, 0.25, 0.25, 0.04);
			player.sendOverlayMessage(Component.translatable("message.tomyen.boss_trophy_stand.mounted",
					toMount.getHoverName(), stand.auraDescription()).withStyle(ChatFormatting.GOLD));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof BossTrophyStandBlockEntity stand)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack mounted = stand.trophy();
		if (mounted.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.boss_trophy_stand.empty")
					.withStyle(ChatFormatting.GRAY));
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown()) {
			ItemStack taken = mounted.copy();
			stand.setTrophy(ItemStack.EMPTY);
			level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
			if (!player.getInventory().add(taken)) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, taken);
			}
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.85f, 1.1f);
			player.sendOverlayMessage(Component.translatable("message.tomyen.boss_trophy_stand.removed", taken.getHoverName())
					.withStyle(ChatFormatting.YELLOW));
		} else {
			player.sendOverlayMessage(Component.translatable("message.tomyen.boss_trophy_stand.inspect",
					mounted.getHoverName(), stand.auraDescription()).withStyle(ChatFormatting.GOLD));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT) || random.nextInt(4) != 0) {
			return;
		}
		double angle = random.nextDouble() * Math.PI * 2.0;
		double r = 0.25 + random.nextDouble() * 0.15;
		level.addParticle(ParticleTypes.END_ROD,
				pos.getX() + 0.5 + Math.cos(angle) * r,
				pos.getY() + 1.05 + random.nextDouble() * 0.35,
				pos.getZ() + 0.5 + Math.sin(angle) * r,
				0.0, 0.015, 0.0);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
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
		builder.add(FACING, LIT);
	}
}
