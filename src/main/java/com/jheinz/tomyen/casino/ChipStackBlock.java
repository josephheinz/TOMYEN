package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sea-pickle-style placeable 3D Casino Chip Stack block!
 * <ul>
 *   <li>Right-Click holding any Casino Chip: stack 1 chip (Shift+Click: stack the entire held stack, up to 128 chips across 4 barrels!).</li>
 *   <li>Right-Click empty-handed: pluck 1 chip off the top (Shift+Click: pick up ALL chips in exact denominations!).</li>
 *   <li>Breaking drops 100% of stored chips in their exact denominations.</li>
 * </ul>
 */
public class ChipStackBlock extends BaseEntityBlock {
	private static final VoxelShape SINGLE_LOW = Block.box(4.5, 0.0, 4.5, 11.5, 3.0, 11.5);

	public ChipStackBlock(Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ChipStackBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (level.getBlockEntity(pos) instanceof ChipStackBlockEntity be && be.count() > 0) {
			double h = Math.min(16.0, Math.max(2.0, be.maxBarrelHeight() * 0.48 + 0.6));
			if (be.barrelCount() == 1) {
				return Block.box(4.5, 0.0, 4.5, 11.5, h, 11.5);
			}
			return Block.box(1.5, 0.0, 1.5, 14.5, h, 14.5);
		}
		return SINGLE_LOW;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return getShape(state, level, pos, context);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (stack.getItem() instanceof CasinoChipItem chip) {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.SUCCESS;
			}
			return addHeldToStack(sp, (ServerLevel) level, pos, stack, chip);
		}
		return useWithoutItem(state, level, pos, player, hit);
	}

	/** Stacks 1 chip (or entire held stack when sneaking) into this {@link ChipStackBlock}. */
	public static InteractionResult addHeldToStack(ServerPlayer sp, ServerLevel sl, BlockPos pos, ItemStack stack, CasinoChipItem chip) {
		if (!(sl.getBlockEntity(pos) instanceof ChipStackBlockEntity be)) {
			return InteractionResult.PASS;
		}
		int want = sp.isShiftKeyDown() ? stack.getCount() : 1;
		int added = be.addChips(DiegeticTableBlockEntity.denomIndex(chip.value()), want);
		if (added <= 0) {
			return InteractionResult.FAIL;
		}
		if (!sp.isCreative()) {
			stack.shrink(added);
		}
		float pitch = 1.45f + Math.min(0.45f, be.count() * 0.005f);
		sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, pitch);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (!(level.getBlockEntity(pos) instanceof ChipStackBlockEntity be) || be.count() == 0) {
			return InteractionResult.PASS;
		}
		ServerLevel sl = (ServerLevel) level;
		if (sp.isShiftKeyDown()) {
			be.giveAllTo(sp);
			sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.65f, 1.5f);
		} else {
			int denom = be.popTopChip();
			if (denom >= 0) {
				CasinoChipItem.giveOrDrop(sp, new ItemStack(DiegeticTableBlockEntity.denomItem(denom), 1));
				sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.BLOCKS, 0.55f, 1.75f);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof ChipStackBlockEntity be) {
			if (!player.isCreative()) {
				be.dropAll(sl, pos);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		if (level.getBlockEntity(pos) instanceof ChipStackBlockEntity be && be.count() > 0) {
			return new ItemStack(DiegeticTableBlockEntity.denomItem(be.topDenom()));
		}
		return new ItemStack(Casinos.CHIP_1);
	}
}
