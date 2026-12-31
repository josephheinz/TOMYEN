package com.jheinz.tomyen.wacky.microwave;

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

import com.jheinz.tomyen.wacky.WackyMachines;

/**
 * Countertop Microwave: put ANY item in for a 4-second (80-tick) humming cycle with deliberately chaotic outcomes!
 * <ul>
 *   <li>Metal items spark at 35t and EXPLODE at 60t (safe {@code ExplosionInteraction.NONE} blast + scorched scrap!).</li>
 *   <li>Eggs loudly POP at 50t with a yolk/feather splat!</li>
 *   <li>ANY fish (vanilla or TOMYEN) comes out steaming as {@code tomyen:cursed_fish}!</li>
 *   <li>Cookable raw food cooks rapidly in 4 seconds with a cheerful DING!</li>
 *   <li>Ice/snow melts, water buckets boil, explosives mini-pop, and misc items zap chaotically!</li>
 * </ul>
 */
public class MicrowaveBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");

	private static final VoxelShape SHAPE_NS = Block.box(1.0, 0.0, 2.0, 15.0, 10.5, 14.0);
	private static final VoxelShape SHAPE_EW = Block.box(2.0, 0.0, 1.0, 14.0, 10.5, 15.0);

	public MicrowaveBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MicrowaveBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, WackyMachines.MICROWAVE_ENTITY, MicrowaveBlockEntity::serverTick)
				: null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof MicrowaveBlockEntity microwave)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (microwave.isRunning()) {
			float secs = Math.max(0.1f, microwave.remainingTicks() / 20.0f);
			player.sendOverlayMessage(Component.literal(String.format("Microwave is running! (%.1fs left)", secs))
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}
		ItemStack single = stack.copyWithCount(1);
		if (!player.hasInfiniteMaterials()) {
			stack.shrink(1);
		}
		microwave.startCycle(single);
		level.setBlock(pos, state.setValue(RUNNING, true), Block.UPDATE_ALL);
		level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.35f);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.55f, 1.8f);
		player.sendOverlayMessage(Component.literal("Microwaving ")
				.append(single.getHoverName())
				.append("... (0:04)")
				.withStyle(ChatFormatting.GOLD));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof MicrowaveBlockEntity microwave)) {
			return InteractionResult.SUCCESS;
		}
		if (microwave.isRunning()) {
			float secs = Math.max(0.1f, microwave.remainingTicks() / 20.0f);
			player.sendOverlayMessage(Component.literal(String.format("Hmmmmmm... 0:0%d (%.1fs)",
					Math.min(4, (int) Math.ceil(secs)), secs)).withStyle(ChatFormatting.GOLD));
		} else {
			player.sendOverlayMessage(Component.literal("Right-click with any item to microwave it! (Warning: No metal!)")
					.withStyle(ChatFormatting.GRAY));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(RUNNING)) {
			return;
		}
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE,
					pos.getX() + 0.35 + random.nextDouble() * 0.3,
					pos.getY() + 0.68,
					pos.getZ() + 0.35 + random.nextDouble() * 0.3,
					0.0, 0.015, 0.0);
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction facing = state.getValue(FACING);
		return (facing == Direction.EAST || facing == Direction.WEST) ? SHAPE_EW : SHAPE_NS;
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
		builder.add(FACING, RUNNING);
	}
}
