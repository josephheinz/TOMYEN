package com.jheinz.tomyen.wacky.fax;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * 1990s Office Desk Fax Machine:
 * <ul>
 *   <li>Assigned a unique world-wide {@code 555-XXXX} Fax Number via {@link FaxNetwork}.</li>
 *   <li>Empty-hand click prints its Fax Number &amp; dialed target (and drains any queued incoming faxes).</li>
 *   <li>Paper click prints a {@link FaxNumberSlipItem}; right-clicking another Fax Machine with that Slip dials/links it!</li>
 *   <li>Right-clicking with any item stack warbles nostalgic fax-modem tones over ~2.5s and transmits it across any distance &amp; dimension (with a classic ~30% Paper Jam quirk on stacks of 2+!).</li>
 * </ul>
 */
public class FaxMachineBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty TRANSMITTING = BooleanProperty.create("transmitting");

	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.5, 15.0, 11.0, 14.0);

	public FaxMachineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TRANSMITTING, false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FaxMachineBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, WackyMachines.FAX_MACHINE_ENTITY, FaxMachineBlockEntity::serverTick)
				: null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof FaxMachineBlockEntity fax) {
			String number = fax.ensureRegistered(serverLevel);
			if (placer instanceof Player player) {
				player.sendOverlayMessage(Component.literal("Fax Machine online! Assigned #: " + number)
						.withStyle(ChatFormatting.AQUA));
			}
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof FaxMachineBlockEntity fax)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}

		String myNumber = fax.ensureRegistered(serverLevel);
		fax.drainIncomingQueue(serverLevel, state);

		// 1. Paper -> print a Fax Number Slip stamped with THIS machine's number!
		if (stack.is(Items.PAPER)) {
			if (!player.hasInfiniteMaterials()) {
				stack.shrink(1);
			}
			ItemStack slip = new ItemStack(WackyMachines.FAX_NUMBER_SLIP);
			slip.set(WackyMachines.FAX_NUMBER, myNumber);
			if (!player.getInventory().add(slip)) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, slip);
			}
			serverLevel.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.9f, 1.15f);
			player.sendOverlayMessage(Component.literal("Printed Fax Number Slip: " + myNumber)
					.withStyle(ChatFormatting.GREEN));
			return InteractionResult.SUCCESS;
		}

		// 2. Fax Number Slip -> dial & link this machine to the target Fax Number!
		if (stack.is(WackyMachines.FAX_NUMBER_SLIP)) {
			String target = stack.get(WackyMachines.FAX_NUMBER);
			if (target == null || target.isBlank()) {
				player.sendOverlayMessage(Component.literal("That Fax Slip is blank! Use Paper on a Fax Machine to print one.")
						.withStyle(ChatFormatting.YELLOW));
				return InteractionResult.SUCCESS;
			}
			if (target.equals(myNumber)) {
				player.sendOverlayMessage(Component.literal("Can't dial yourself (" + myNumber + ")! Use this slip on another Fax Machine.")
						.withStyle(ChatFormatting.YELLOW));
				return InteractionResult.SUCCESS;
			}
			fax.setTargetNumber(target);
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.8f, 1.25f);
			serverLevel.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.55f, 1.55f);
			player.sendOverlayMessage(Component.literal("Fax " + myNumber + " dialed & linked to " + target + "!")
					.withStyle(ChatFormatting.AQUA));
			return InteractionResult.SUCCESS;
		}

		// 3. Any other item stack -> transmit it via nostalgic warbling fax modem!
		if (fax.isTransmitting()) {
			player.sendOverlayMessage(Component.literal("Line busy! Transmitting fax to " + fax.targetNumber() + "...")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}
		if (fax.targetNumber().isBlank()) {
			player.sendOverlayMessage(Component.literal("No destination dialed! Use Paper on another Fax Machine to print a Slip, then right-click here.")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}

		ItemStack payload = stack.copy();
		if (!player.hasInfiniteMaterials()) {
			stack.setCount(0);
		}
		fax.startTransmission(payload, player.getUUID());
		serverLevel.setBlock(pos, state.setValue(TRANSMITTING, true), Block.UPDATE_ALL);
		player.sendOverlayMessage(Component.literal("Dialing " + fax.targetNumber() + " — faxing "
				+ payload.getCount() + "x ").append(payload.getHoverName()).append("...")
				.withStyle(ChatFormatting.AQUA));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel serverLevel) || !(level.getBlockEntity(pos) instanceof FaxMachineBlockEntity fax)) {
			return InteractionResult.SUCCESS;
		}
		String myNumber = fax.ensureRegistered(serverLevel);
		int drained = fax.drainIncomingQueue(serverLevel, state);
		String target = fax.targetNumber().isBlank() ? "Not linked" : fax.targetNumber();
		if (drained > 0) {
			player.sendOverlayMessage(Component.literal("Fax #" + myNumber + " printed " + drained + " queued fax(es)! | Target: " + target)
					.withStyle(ChatFormatting.GREEN));
		} else {
			player.sendOverlayMessage(Component.literal("Fax #" + myNumber + " | Target: " + target + " (Use Paper for Slip)")
					.withStyle(ChatFormatting.AQUA));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(TRANSMITTING) || random.nextInt(3) != 0) {
			return;
		}
		level.addParticle(ParticleTypes.END_ROD,
				pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
				pos.getY() + 0.65,
				pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
				0.0, 0.025, 0.0);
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
		builder.add(FACING, TRANSMITTING);
	}
}
