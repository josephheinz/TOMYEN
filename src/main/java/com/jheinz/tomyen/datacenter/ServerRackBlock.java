package com.jheinz.tomyen.datacenter;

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
import net.minecraft.world.MenuProvider;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Modular server rack chassis. Right-click with a CPU/GPU/TPU/Frontier blade to slide it straight into an open
 * bay, or right-click normally to open the 6-slot rack interface. LEDs shift from dark (off) to green (nominal),
 * amber-red (overheating / hallucinating) and flashing crimson (thermal meltdown).
 */
public class ServerRackBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** Number of installed compute blades (0..4) for visual bay rendering. */
	public static final IntegerProperty FILLED = IntegerProperty.create("filled", 0, 4);
	/** 0 = off, 1 = nominal, 2 = overheating, 3 = meltdown. */
	public static final IntegerProperty STATUS = IntegerProperty.create("status", 0, 3);

	public ServerRackBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(FILLED, 0)
				.setValue(STATUS, 0));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ServerRackBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel ? createTickerHelper(type, DataCenters.SERVER_RACK_ENTITY, ServerRackBlockEntity::serverTick) : null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof ServerRackBlockEntity rack && ServerRackBlockEntity.isBlade(stack)) {
			if (!level.isClientSide()) {
				if (rack.insertBladeQuick(stack)) {
					level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.4f);
					player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.blade_slotted",
							stack.getHoverName(), rack.bladeCount()).withStyle(ChatFormatting.AQUA));
				} else {
					player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.rack_full")
							.withStyle(ChatFormatting.YELLOW));
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ServerRackBlockEntity rack) {
			player.openMenu((MenuProvider) rack);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		Containers.updateNeighboursAfterDestroy(state, level, pos);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int status = state.getValue(STATUS);
		if (status == 0) {
			return;
		}
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 0.5;
		double z = pos.getZ() + 0.5;
		if (status >= 2 && random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.6, pos.getY() + 1.05,
					z + (random.nextDouble() - 0.5) * 0.6, 0.0, 0.05, 0.0);
		}
		if (status >= 3) {
			level.addParticle(ParticleTypes.LARGE_SMOKE, x, pos.getY() + 1.1, z, 0.0, 0.08, 0.0);
			if (random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + (random.nextDouble() - 0.5) * 0.8,
						y + (random.nextDouble() - 0.5) * 0.6, z + (random.nextDouble() - 0.5) * 0.8,
						0.0, 0.05, 0.0);
			}
		}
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
		builder.add(FACING, FILLED, STATUS);
	}
}
