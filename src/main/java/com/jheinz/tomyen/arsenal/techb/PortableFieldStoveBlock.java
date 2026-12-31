package com.jheinz.tomyen.arsenal.techb;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.jheinz.tomyen.herbalism.HerbalCoating;
import com.jheinz.tomyen.herbalism.KettleBlock;

/**
 * Portable Field Stove (Campfire Kettle): compact self-heated folding iron stove with a copper kettle.
 * <ul>
 *   <li><b>Mobile Herbal Tea Brewing</b>: drop any tea herb in — self-heated &amp; brews 2 cups in 5 seconds!</li>
 *   <li><b>Mobile Herbal Coating Station</b>: right-click while holding a Gun/Mag/Drill + coating herb in opposite hands!</li>
 *   <li><b>Cozy Warmth Aura</b>: gently warms, thaws, and heals nearby players while emitting embers &amp; green herbal steam!</li>
 *   <li><b>Instant Pack-Up</b>: Sneak+Right-Click empty-handed to fold and scoop it straight back into your inventory!</li>
 * </ul>
 */
public class PortableFieldStoveBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	private static final VoxelShape SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 15.0, 14.5);
	private static final DustParticleOptions HERBAL_STEAM = new DustParticleOptions(0x5ED97F, 0.9f);

	public PortableFieldStoveBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PortableFieldStoveBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, TechWeaponsB.PORTABLE_FIELD_STOVE_ENTITY, PortableFieldStoveBlockEntity::serverTick)
				: null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack off = player.getItemInHand(other);

		// 1. Mobile Herbal Coating: Gun/Mag/Drill in one hand + coating herb in the other!
		HerbalCoating.Kind herbFromOff = HerbalCoating.ingredientKind(off);
		if (herbFromOff != null && HerbalCoating.canCoat(stack, herbFromOff)) {
			if (!level.isClientSide()) {
				applyFieldCoating((ServerLevel) level, pos, player, stack, off, herbFromOff);
			}
			return InteractionResult.SUCCESS;
		}
		HerbalCoating.Kind herbFromMain = HerbalCoating.ingredientKind(stack);
		if (herbFromMain != null && HerbalCoating.canCoat(off, herbFromMain)) {
			if (!level.isClientSide()) {
				applyFieldCoating((ServerLevel) level, pos, player, off, stack, herbFromMain);
			}
			return InteractionResult.SUCCESS;
		}

		// 2. Pour brewed tea into a Glass Bottle
		if (stack.is(Items.GLASS_BOTTLE) && level.getBlockEntity(pos) instanceof PortableFieldStoveBlockEntity stove) {
			if (stove.isReady()) {
				if (!level.isClientSide()) {
					Item brewed = stove.pourCup();
					if (brewed != null) {
						player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(brewed)));
						level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.9f, 1.15f);
						player.sendOverlayMessage(Component.translatable("message.tomyen.field_stove.poured",
								new ItemStack(brewed).getHoverName(), stove.cupsLeft()).withStyle(ChatFormatting.GREEN));
					}
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		// 3. Steep any Kettle tea herb directly (self-heated, 2x faster, no water bucket needed!)
		if (KettleBlock.brews().containsKey(stack.getItem())
				&& level.getBlockEntity(pos) instanceof PortableFieldStoveBlockEntity stove) {
			if (!stove.isBusy()) {
				if (!level.isClientSide()) {
					stove.startSteep(stack.getItem());
					stack.consume(1, player);
					level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.45f, 1.4f);
					((ServerLevel) level).sendParticles(HERBAL_STEAM, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
							10, 0.25, 0.25, 0.25, 0.03);
					player.sendOverlayMessage(Component.translatable("message.tomyen.field_stove.steeping_start")
							.withStyle(ChatFormatting.GOLD));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	private static void applyFieldCoating(ServerLevel level, BlockPos pos, Player player,
			ItemStack gear, ItemStack herbStack, HerbalCoating.Kind kind) {
		HerbalCoating.apply(gear, kind);
		herbStack.consume(1, player);
		level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.75f, 1.35f);
		level.sendParticles(new DustParticleOptions(kind.rgb(), 1.1f),
				pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.04);
		player.sendOverlayMessage(Component.translatable("message.tomyen.field_stove.coated",
				gear.getHoverName(), kind.displayName()).withStyle(kind.chatColor()));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		// Instant pack-up when sneaking empty-handed!
		if (player.isShiftKeyDown()) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			ItemStack stoveItem = new ItemStack(TechWeaponsB.PORTABLE_FIELD_STOVE_ITEM);
			if (!player.getInventory().add(stoveItem)) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stoveItem);
			}
			level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.75f, 1.35f);
			player.sendOverlayMessage(Component.translatable("message.tomyen.field_stove.packed")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}

		// Warm up & check brewing status
		player.setTicksFrozen(0);
		player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0));
		if (level.getBlockEntity(pos) instanceof PortableFieldStoveBlockEntity stove) {
			player.sendOverlayMessage(stove.statusMessage());
		}
		((ServerLevel) level).sendParticles(HERBAL_STEAM, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
				8, 0.25, 0.2, 0.25, 0.03);
		level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6f, 1.2f);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		// Cozy embers under the grate
		if (random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.FLAME,
					pos.getX() + 0.35 + random.nextDouble() * 0.3,
					pos.getY() + 0.30,
					pos.getZ() + 0.35 + random.nextDouble() * 0.3,
					0.0, 0.015, 0.0);
		}
		// Herbal green steam rising from kettle spout
		if (random.nextInt(3) == 0) {
			Direction facing = state.getValue(FACING);
			double sx = pos.getX() + 0.5 + facing.getStepX() * 0.28;
			double sz = pos.getZ() + 0.5 + facing.getStepZ() * 0.28;
			level.addParticle(HERBAL_STEAM, sx, pos.getY() + 0.72, sz, 0.0, 0.035, 0.0);
			if (random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.SMOKE, sx, pos.getY() + 0.78, sz, 0.0, 0.02, 0.0);
			}
		}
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
		builder.add(FACING);
	}
}
