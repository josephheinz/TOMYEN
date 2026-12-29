package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** 2 input slots -> 1 synthesized output slot, driven by nearby Data Center compute & Model Tier. */
public class AiSynthesizerBlockEntity extends BaseContainerBlockEntity {
	public static final int INPUT_A = 0;
	public static final int INPUT_B = 1;
	public static final int OUTPUT = 2;
	public static final int SIZE = 3;

	public static final int DATA_PROGRESS = 0;
	public static final int DATA_TIER = 1;
	public static final int DATA_HALLUCINATING = 2;
	public static final int DATA_COUNT = 3;

	private static final int GOAL = 100;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int progress;
	private int cachedTier = 1;
	private int cachedHallucinating;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_PROGRESS -> progress;
				case DATA_TIER -> cachedTier;
				case DATA_HALLUCINATING -> cachedHallucinating;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public AiSynthesizerBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.AI_SYNTHESIZER_ENTITY, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AiSynthesizerBlockEntity synth) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 5 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 32.0);
		boolean online = cluster != null && cluster.stats().isOnline();
		synth.cachedTier = online ? cluster.stats().modelTier() : 0;
		synth.cachedHallucinating = online && cluster.stats().isHallucinating() ? 1 : 0;

		boolean ready = online && !synth.items.get(INPUT_A).isEmpty() && !synth.items.get(INPUT_B).isEmpty()
				&& synth.items.get(OUTPUT).isEmpty();
		if (state.getValue(AiSynthesizerBlock.WORKING) != ready) {
			level.setBlock(pos, state.setValue(AiSynthesizerBlock.WORKING, ready), Block.UPDATE_ALL);
		}
		if (!ready) {
			synth.progress = Math.max(0, synth.progress - 5);
			return;
		}

		int step = Math.max(5, Math.min(25, cluster.stats().flops() / 4));
		synth.progress = Math.min(GOAL, synth.progress + step);
		if (synth.progress >= GOAL) {
			synth.progress = 0;
			ItemStack a = synth.items.get(INPUT_A);
			ItemStack b = synth.items.get(INPUT_B);
			ItemStack result = synthesize(a, b, cluster.stats(), serverLevel.getRandom());
			a.shrink(1);
			b.shrink(1);
			synth.items.set(OUTPUT, result);
			synth.setChanged();
			serverLevel.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
					16, 0.3, 0.3, 0.3, 0.08);
			serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f,
					cluster.stats().isHallucinating() ? 0.6f : 1.35f);
		}
	}

	private static ItemStack synthesize(ItemStack a, ItemStack b, ClusterStats stats, RandomSource random) {
		boolean hallucinated = stats.isHallucinating() || stats.modelTier() <= 2;
		boolean hasBow = a.is(Items.BOW) || b.is(Items.BOW);
		boolean hasPick = a.is(Items.DIAMOND_PICKAXE) || b.is(Items.DIAMOND_PICKAXE)
				|| a.is(Items.IRON_PICKAXE) || b.is(Items.IRON_PICKAXE);
		boolean hasSword = a.is(Items.DIAMOND_SWORD) || b.is(Items.DIAMOND_SWORD)
				|| a.is(Items.IRON_SWORD) || b.is(Items.IRON_SWORD);
		boolean hasBoots = a.is(Items.IRON_BOOTS) || b.is(Items.IRON_BOOTS)
				|| a.is(Items.LEATHER_BOOTS) || b.is(Items.LEATHER_BOOTS);

		if (hallucinated) {
			if (hasBoots) {
				return new ItemStack(DataCenters.EDIBLE_IRON_BOOTS);
			}
			if (hasBow) {
				return new ItemStack(DataCenters.BACKWARDS_BOW);
			}
			if (hasSword) {
				return new ItemStack(DataCenters.SEVEN_HANDLED_SWORD);
			}
			return switch (random.nextInt(4)) {
				case 0 -> new ItemStack(DataCenters.EDIBLE_IRON_BOOTS);
				case 1 -> new ItemStack(DataCenters.SEVEN_HANDLED_SWORD);
				case 2 -> new ItemStack(DataCenters.BACKWARDS_BOW);
				default -> new ItemStack(DataCenters.CURSED_BREAD, 2);
			};
		}

		// High-tier nominal AI-Engineered gear!
		if (hasBow) {
			return new ItemStack(DataCenters.SMART_HOMING_BOW);
		}
		if (hasPick) {
			return new ItemStack(DataCenters.AUTO_SMELT_DRILL);
		}
		if (hasSword) {
			return new ItemStack(DataCenters.MAGNET_BLADE);
		}
		return switch (random.nextInt(3)) {
			case 0 -> new ItemStack(DataCenters.SMART_HOMING_BOW);
			case 1 -> new ItemStack(DataCenters.AUTO_SMELT_DRILL);
			default -> new ItemStack(DataCenters.MAGNET_BLADE);
		};
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		progress = input.getIntOr("progress", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("progress", progress);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.ai_synthesizer");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new AiSynthesizerMenu(containerId, inventory, this, data);
	}
}
