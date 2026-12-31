package com.jheinz.tomyen.industry;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cauldron of melted Crude Oil rendered from Oil Shale Chunks over a heat source (Campfire, Soul Campfire,
 * Fire, Soul Fire, Magma Block, or Lava).
 * <ul>
 *   <li>Right-click or toss {@link Industry#SHALE_CHUNK} into a heated Cauldron (vanilla or partially filled):
 *       each Oil Shale Chunk melts into +1 fill level (3 chunks = full cauldron).</li>
 *   <li>At full level (3): right-click with an empty {@link Items#BUCKET} for a {@link Industry#CRUDE_OIL_BUCKET},
 *       or with an {@link Industry#EMPTY_CANISTER} for a {@link Industry#CRUDE_OIL_CANISTER}.</li>
 *   <li>Pouring a {@link Industry#CRUDE_OIL_BUCKET} into an empty vanilla Cauldron also fills it to level 3.</li>
 * </ul>
 */
public class CrudeOilCauldronBlock extends Block {
	public static final int MIN_LEVEL = 1;
	public static final int MAX_LEVEL = 3;
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", MIN_LEVEL, MAX_LEVEL);

	private static final VoxelShape INSIDE = Block.box(2.0, 4.0, 2.0, 14.0, 16.0, 14.0);
	private static final VoxelShape SHAPE = Shapes.join(
			Shapes.block(),
			Shapes.or(
					Block.box(0.0, 0.0, 4.0, 16.0, 3.0, 12.0),
					Block.box(4.0, 0.0, 0.0, 12.0, 3.0, 16.0),
					Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0),
					INSIDE),
			BooleanOp.ONLY_FIRST);

	public CrudeOilCauldronBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LEVEL, MIN_LEVEL));
	}

	/** Registers right-click hooks on vanilla empty Cauldrons for melting Oil Shale or pouring Crude Oil Buckets. */
	public static void registerVanillaCauldronHooks() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			BlockPos pos = hitResult.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (!state.is(Blocks.CAULDRON)) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			if (held.is(Industry.SHALE_CHUNK)) {
				if (!isHeated(level, pos)) {
					if (!level.isClientSide()) {
						player.sendOverlayMessage(Component.translatable("message.tomyen.crude_oil_cauldron.needs_heat")
								.withStyle(ChatFormatting.GOLD));
						level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.5f, 0.8f);
					}
					return InteractionResult.SUCCESS;
				}
				if (!level.isClientSide()) {
					meltIntoCauldron(level, pos, 1, player, held);
				}
				return InteractionResult.SUCCESS;
			}
			if (held.is(Industry.CRUDE_OIL_BUCKET)) {
				if (!level.isClientSide()) {
					player.awardStat(Stats.ITEM_USED.get(held.getItem()));
					player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
					level.setBlockAndUpdate(pos, Industry.CRUDE_OIL_CAULDRON.defaultBlockState().setValue(LEVEL, MAX_LEVEL));
					level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0f, 0.85f);
					level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}

	/** True when a valid heat source sits directly underneath the cauldron. */
	public static boolean isHeated(Level level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return CampfireBlock.isLitCampfire(below)
				|| below.is(BlockTags.FIRE)
				|| below.is(Blocks.MAGMA_BLOCK)
				|| below.getFluidState().is(FluidTags.LAVA);
	}

	/** Melts 1 Oil Shale Chunk from a player's hand into an empty or partially filled cauldron. */
	private static void meltIntoCauldron(Level level, BlockPos pos, int newLevel, Player player, ItemStack held) {
		player.awardStat(Stats.ITEM_USED.get(held.getItem()));
		held.consume(1, player);
		level.setBlockAndUpdate(pos, Industry.CRUDE_OIL_CAULDRON.defaultBlockState().setValue(LEVEL, newLevel));
		playMeltEffects(level, pos, newLevel);
		level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
	}

	/** Melts dropped Oil Shale Chunks resting inside a heated vanilla Cauldron or Crude Oil Cauldron. */
	public static boolean tryMeltDroppedShale(ItemEntity entity) {
		Level level = entity.level();
		if (level.isClientSide() || !entity.isAlive() || !entity.getItem().is(Industry.SHALE_CHUNK)) {
			return false;
		}
		BlockPos pos = entity.blockPosition();
		BlockState state = level.getBlockState(pos);
		int currentLevel;
		if (state.is(Blocks.CAULDRON)) {
			currentLevel = 0;
		} else if (state.is(Industry.CRUDE_OIL_CAULDRON)) {
			currentLevel = state.getValue(LEVEL);
		} else {
			return false;
		}
		if (currentLevel >= MAX_LEVEL || !isHeated(level, pos)) {
			return false;
		}
		ItemStack stack = entity.getItem();
		int toMelt = Math.min(stack.getCount(), MAX_LEVEL - currentLevel);
		if (toMelt <= 0) {
			return false;
		}
		int newLevel = currentLevel + toMelt;
		stack.shrink(toMelt);
		if (stack.isEmpty()) {
			entity.discard();
		} else {
			entity.setItem(stack);
		}
		level.setBlockAndUpdate(pos, Industry.CRUDE_OIL_CAULDRON.defaultBlockState().setValue(LEVEL, newLevel));
		playMeltEffects(level, pos, newLevel);
		level.gameEvent(entity, GameEvent.BLOCK_CHANGE, pos);
		return true;
	}

	private static void playMeltEffects(Level level, BlockPos pos, int newLevel) {
		level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.55f, 0.65f + newLevel * 0.1f);
		level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.65f, 0.6f + newLevel * 0.08f);
		if (level instanceof ServerLevel server) {
			double cx = pos.getX() + 0.5;
			double cy = pos.getY() + 0.45 + newLevel * 0.16;
			double cz = pos.getZ() + 0.5;
			server.sendParticles(ParticleTypes.LARGE_SMOKE, cx, cy, cz, 5, 0.18, 0.08, 0.18, 0.02);
			server.sendParticles(ParticleTypes.SMOKE, cx, cy, cz, 8, 0.22, 0.1, 0.22, 0.02);
			server.sendParticles(ParticleTypes.FLAME, cx, cy - 0.05, cz, 3, 0.15, 0.05, 0.15, 0.015);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		int fill = state.getValue(LEVEL);
		if (stack.is(Industry.SHALE_CHUNK)) {
			if (fill >= MAX_LEVEL) {
				if (!level.isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.tomyen.crude_oil_cauldron.full")
							.withStyle(ChatFormatting.GOLD));
				}
				return InteractionResult.SUCCESS;
			}
			if (!isHeated(level, pos)) {
				if (!level.isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.tomyen.crude_oil_cauldron.needs_heat")
							.withStyle(ChatFormatting.GOLD));
					level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.5f, 0.8f);
				}
				return InteractionResult.SUCCESS;
			}
			if (!level.isClientSide()) {
				meltIntoCauldron(level, pos, fill + 1, player, stack);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(Items.BUCKET)) {
			if (fill < MAX_LEVEL) {
				if (!level.isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.tomyen.crude_oil_cauldron.not_full", MAX_LEVEL - fill)
							.withStyle(ChatFormatting.GOLD));
				}
				return InteractionResult.SUCCESS;
			}
			if (!level.isClientSide()) {
				player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
				player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Industry.CRUDE_OIL_BUCKET)));
				level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
				level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 1.0f, 0.85f);
				level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(Industry.EMPTY_CANISTER)) {
			if (fill < MAX_LEVEL) {
				if (!level.isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.tomyen.crude_oil_cauldron.not_full", MAX_LEVEL - fill)
							.withStyle(ChatFormatting.GOLD));
				}
				return InteractionResult.SUCCESS;
			}
			if (!level.isClientSide()) {
				player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
				player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Industry.CRUDE_OIL_CANISTER)));
				level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
				level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 0.9f, 1.15f);
				level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			int fill = state.getValue(LEVEL);
			Component msg = fill >= MAX_LEVEL
					? Component.translatable("message.tomyen.crude_oil_cauldron.full")
					: Component.translatable("message.tomyen.crude_oil_cauldron.status", fill, MAX_LEVEL);
			player.sendOverlayMessage(msg.copy().withStyle(ChatFormatting.GOLD));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
			boolean inside) {
		if (!level.isClientSide() && entity instanceof ItemEntity item) {
			tryMeltDroppedShale(item);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!isHeated(level, pos)) {
			return;
		}
		int fill = state.getValue(LEVEL);
		double surfaceY = pos.getY() + 0.375 + fill * 0.1875;
		if (random.nextInt(4) == 0) {
			double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
			double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
			level.addParticle(ParticleTypes.SMOKE, x, surfaceY + 0.05, z, 0.0, 0.025, 0.0);
		}
		if (random.nextInt(14) == 0) {
			double x = pos.getX() + 0.3 + random.nextDouble() * 0.4;
			double z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
			level.addParticle(ParticleTypes.FLAME, x, surfaceY, z, 0.0, 0.01, 0.0);
		}
		if (random.nextInt(30) == 0) {
			level.playLocalSound(pos.getX() + 0.5, surfaceY, pos.getZ() + 0.5, SoundEvents.LAVA_POP, SoundSource.BLOCKS,
					0.25f, 0.55f + random.nextFloat() * 0.15f, false);
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
		return INSIDE;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return state.getValue(LEVEL);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return new ItemStack(Items.CAULDRON);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LEVEL);
	}
}
