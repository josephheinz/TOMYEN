package com.jheinz.tomyen.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 1:1 Emerald <-> Casino Chip Cashier Cage:
 * <ul>
 *   <li>Right-Click: Opens the 15-slot Cashier Cage GUI to deposit Emeralds / Emerald Blocks / Chips and pick exact chip denominations ($1–$5,000)!</li>
 *   <li>Shift+Right-Click holding Emeralds or Chips: Instant 1-click quick exchange of the held stack.</li>
 * </ul>
 */
public class ChipCageBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 15.0, 15.0);

	public ChipCageBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		return openGui(level, pos, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return openGui(level, pos, player);
	}

	private static InteractionResult openGui(Level level, BlockPos pos, Player player) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		sp.openMenu(new SimpleMenuProvider(
				(syncId, inv, p) -> new ChipCageMenu(syncId, inv, ContainerLevelAccess.create(level, pos)),
				Component.translatable("container.tomyen.chip_cage")));
		return InteractionResult.SUCCESS;
	}

	/** Quick-exchange handler invoked on Shift+Right-Click holding Emeralds, Emerald Blocks, or Chips! */
	public static InteractionResult handleItemUse(ServerPlayer sp, ServerLevel sl, BlockPos pos, ItemStack stack) {
		if (stack.is(Items.EMERALD) || stack.is(Items.EMERALD_BLOCK)) {
			int unit = stack.is(Items.EMERALD_BLOCK) ? 9 : 1;
			int count = stack.getCount();
			int value = count * unit;
			stack.shrink(count);
			CasinoChipItem.giveChips(sp, value);
			sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.5f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
					8, 0.25, 0.15, 0.25, 0.02);
			sp.sendOverlayMessage(Component.literal("Bought $" + value + " in Casino Chips!")
					.withStyle(ChatFormatting.GREEN));
			return InteractionResult.SUCCESS;
		}
		if (stack.getItem() instanceof CasinoChipItem chip) {
			// If holding a linked Debit Card in offhand, Shift+R-Click deposits chips straight into the Debit Card vault!
			ItemStack off = sp.getOffhandItem();
			if (off.getItem() instanceof com.jheinz.tomyen.bank.DebitCardItem) {
				com.jheinz.tomyen.bank.CardHolder holder = com.jheinz.tomyen.bank.DebitCardItem.holder(off);
				if (holder == null) {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.bank.debit_unlinked").withStyle(ChatFormatting.YELLOW));
					return InteractionResult.SUCCESS;
				}
				com.jheinz.tomyen.bank.VaultContainer vault = com.jheinz.tomyen.bank.Vaults.find(holder.id());
				if (vault == null) {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.bank.debit_offline", holder.name()).withStyle(ChatFormatting.RED));
					return InteractionResult.SUCCESS;
				}
				int totalHeldValue = stack.getCount() * chip.value();
				int maxFit = com.jheinz.tomyen.bank.Vaults.maxDepositCapacity(vault, totalHeldValue);
				int chipsToDep = Math.min(stack.getCount(), maxFit / chip.value());
				if (chipsToDep <= 0) {
					sp.sendOverlayMessage(Component.literal("Bank vault full! Free space at an ATM to deposit $" + chip.value() + " chips.")
							.withStyle(ChatFormatting.RED));
					return InteractionResult.SUCCESS;
				}
				int deposited = chipsToDep * chip.value();
				stack.shrink(chipsToDep);
				com.jheinz.tomyen.bank.Vaults.deposit(vault, deposited);
				sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.35f);
				sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
						8, 0.25, 0.15, 0.25, 0.02);
				int newBal = com.jheinz.tomyen.bank.Vaults.emeralds(vault);
				sp.sendOverlayMessage(Component.literal("Deposited " + chipsToDep + "x $" + chip.value() + " -> Debit Card! (Vault: $" + newBal + ")")
						.withStyle(ChatFormatting.GREEN));
				return InteractionResult.SUCCESS;
			}
			int totalHeldValue = stack.getCount() * chip.value();
			int maxFit = CasinoChipItem.maxEmeraldCashout(sp, totalHeldValue);
			int chipsToCash = Math.min(stack.getCount(), maxFit / chip.value());
			if (chipsToCash <= 0) {
				sp.sendOverlayMessage(Component.literal("Inventory full! Clear space (or open Cashier Cage) to cash out $" + chip.value() + " chips.")
						.withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
			int emeralds = chipsToCash * chip.value();
			stack.shrink(chipsToCash);
			CasinoChipItem.giveEmeralds(sp, emeralds);
			sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.25f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
					8, 0.25, 0.15, 0.25, 0.02);
			int blocks = emeralds / 9;
			int rem = emeralds % 9;
			String fmt = blocks > 0 ? (blocks + " Emerald Block" + (blocks == 1 ? "" : "s") + (rem > 0 ? " + " + rem + " Emerald" + (rem == 1 ? "" : "s") : ""))
					: (emeralds + " Emerald" + (emeralds == 1 ? "" : "s"));
			sp.sendOverlayMessage(Component.literal("Cashed out " + chipsToCash + "x $" + chip.value() + " -> " + fmt + "!")
					.withStyle(ChatFormatting.AQUA));
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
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
		builder.add(FACING);
	}
}
