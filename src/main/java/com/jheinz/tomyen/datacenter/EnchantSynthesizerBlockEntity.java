package com.jheinz.tomyen.datacenter;

import java.util.List;

import it.unimi.dsi.fastutil.objects.Object2IntMap;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * AI Enchantment & Gear Synthesizer: deterministically imprints max-level enchantments using cluster FLOPS + XP,
 * fuses enchanted items/books without the vanilla "Too Expensive!" cap, and purges curses.
 */
public class EnchantSynthesizerBlockEntity extends BaseContainerBlockEntity {
	public static final int SLOT_TARGET = 0;
	public static final int SLOT_DONOR = 1;
	public static final int SIZE = 2;

	public record EnchantOption(String label, ResourceKey<Enchantment> key, int level, int minTier, int minFlops, int baseXp) {
	}

	public static final List<EnchantOption> OPTIONS = List.of(
			new EnchantOption("Unbreaking III", Enchantments.UNBREAKING, 3, 1, 200, 5),
			new EnchantOption("Efficiency V", Enchantments.EFFICIENCY, 5, 1, 300, 6),
			new EnchantOption("Sharpness V", Enchantments.SHARPNESS, 5, 1, 300, 6),
			new EnchantOption("Protection IV", Enchantments.PROTECTION, 4, 1, 300, 6),
			new EnchantOption("Feather Falling IV", Enchantments.FEATHER_FALLING, 4, 1, 300, 5),
			new EnchantOption("Power V", Enchantments.POWER, 5, 1, 300, 6),
			new EnchantOption("Fire Aspect II", Enchantments.FIRE_ASPECT, 2, 1, 300, 5),
			new EnchantOption("Fortune III", Enchantments.FORTUNE, 3, 2, 800, 8),
			new EnchantOption("Silk Touch", Enchantments.SILK_TOUCH, 1, 2, 800, 8),
			new EnchantOption("Looting III", Enchantments.LOOTING, 3, 2, 800, 8),
			new EnchantOption("Sweeping Edge III", Enchantments.SWEEPING_EDGE, 3, 2, 800, 7),
			new EnchantOption("Depth Strider III", Enchantments.DEPTH_STRIDER, 3, 2, 800, 7),
			new EnchantOption("Respiration III", Enchantments.RESPIRATION, 3, 2, 800, 7),
			new EnchantOption("Aqua Affinity", Enchantments.AQUA_AFFINITY, 1, 2, 600, 6),
			new EnchantOption("Thorns III", Enchantments.THORNS, 3, 2, 800, 7),
			new EnchantOption("Flame", Enchantments.FLAME, 1, 2, 700, 6),
			new EnchantOption("Infinity", Enchantments.INFINITY, 1, 3, 2000, 10),
			new EnchantOption("Loyalty III", Enchantments.LOYALTY, 3, 2, 900, 7),
			new EnchantOption("Riptide III", Enchantments.RIPTIDE, 3, 2, 1200, 8),
			new EnchantOption("Mending", Enchantments.MENDING, 1, 3, 4000, 12),
			new EnchantOption("Swift Sneak III", Enchantments.SWIFT_SNEAK, 3, 4, 8000, 12),
			new EnchantOption("Soul Speed III", Enchantments.SOUL_SPEED, 3, 4, 8000, 12)
	);

	public static final int DATA_FLOPS_LOW = 0;
	public static final int DATA_FLOPS_HIGH = 1;
	public static final int DATA_TIER = 2;
	public static final int DATA_SELECTED = 3;
	public static final int DATA_COUNT = 4;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private int selectedIdx;
	private int cachedFlops;
	private int cachedTier;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_FLOPS_LOW -> cachedFlops & 0x7FFF;
				case DATA_FLOPS_HIGH -> (cachedFlops >>> 15) & 0x7FFF;
				case DATA_TIER -> cachedTier;
				case DATA_SELECTED -> selectedIdx;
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

	public EnchantSynthesizerBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.ENCHANT_SYNTHESIZER_ENTITY, pos, state);
	}

	public void cycleSelected(int delta) {
		selectedIdx = Math.floorMod(selectedIdx + delta, OPTIONS.size());
		setChanged();
	}

	public static int discountedXpCost(int baseXp, int flops, int aiTier) {
		double discount = 1.0 - Math.min(0.75, aiTier * 0.10 + (flops >= 50_000 ? 0.25 : flops >= 5_000 ? 0.15 : 0.0));
		return Math.max(1, (int) Math.round(baseXp * discount));
	}

	public void imprintSelected(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		EnchantOption opt = OPTIONS.get(Math.floorMod(selectedIdx, OPTIONS.size()));
		if (cachedTier < opt.minTier() || cachedFlops < opt.minFlops()) {
			player.sendOverlayMessage(Component.literal("Needs AI Tier " + opt.minTier() + " & " + opt.minFlops() + " FLOPS!")
					.withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack target = items.get(SLOT_TARGET);
		if (target.isEmpty()) {
			player.sendOverlayMessage(Component.literal("Place a Book or Gear in the left slot!").withStyle(ChatFormatting.YELLOW));
			return;
		}
		int xpCost = discountedXpCost(opt.baseXp(), cachedFlops, cachedTier);
		if (!player.isCreative() && player.experienceLevel < xpCost) {
			player.sendOverlayMessage(Component.literal("Needs " + xpCost + " XP Levels!").withStyle(ChatFormatting.RED));
			return;
		}

		Holder<Enchantment> holder = serverLevel.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(opt.key());
		if (target.is(Items.BOOK)) {
			if (target.getCount() > 1) {
				target.shrink(1);
				ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
				ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
				mut.set(holder, opt.level());
				book.set(DataComponents.STORED_ENCHANTMENTS, mut.toImmutable());
				DataCenters.giveOrDrop(player, book);
			} else {
				ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
				ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
				mut.set(holder, opt.level());
				book.set(DataComponents.STORED_ENCHANTMENTS, mut.toImmutable());
				items.set(SLOT_TARGET, book);
			}
		} else if (target.is(Items.ENCHANTED_BOOK)) {
			ItemEnchantments existing = target.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
			ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(existing);
			mut.set(holder, Math.max(existing.getLevel(holder), opt.level()));
			target.set(DataComponents.STORED_ENCHANTMENTS, mut.toImmutable());
		} else {
			ItemEnchantments existing = target.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
			ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(existing);
			mut.set(holder, Math.max(existing.getLevel(holder), opt.level()));
			target.set(DataComponents.ENCHANTMENTS, mut.toImmutable());
		}

		if (!player.isCreative()) {
			player.giveExperienceLevels(-xpCost);
		}
		setChanged();
		serverLevel.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
				worldPosition.getZ() + 0.5, 24, 0.35, 0.35, 0.35, 0.1);
		serverLevel.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.25f);
		player.sendOverlayMessage(Component.literal("AI Synthesized: " + opt.label() + " (-" + xpCost + " LVL)")
				.withStyle(ChatFormatting.AQUA));
	}

	/** Fuses all enchantments from Slot 1 onto Slot 0 with ZERO anvil "Too Expensive!" cap. */
	public void fuseItems(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (cachedTier < 2 || cachedFlops < 800) {
			player.sendOverlayMessage(Component.literal("Fusion requires AI Tier 2 & 800 FLOPS!").withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack target = items.get(SLOT_TARGET);
		ItemStack donor = items.get(SLOT_DONOR);
		if (target.isEmpty() || donor.isEmpty()) {
			player.sendOverlayMessage(Component.literal("Place target item in Slot 1 and donor book/gear in Slot 2!")
					.withStyle(ChatFormatting.YELLOW));
			return;
		}
		int xpCost = discountedXpCost(6, cachedFlops, cachedTier);
		if (!player.isCreative() && player.experienceLevel < xpCost) {
			player.sendOverlayMessage(Component.literal("Needs " + xpCost + " XP Levels!").withStyle(ChatFormatting.RED));
			return;
		}

		ItemEnchantments donorEnch = donor.is(Items.ENCHANTED_BOOK)
				? donor.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
				: donor.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		if (donorEnch.isEmpty()) {
			player.sendOverlayMessage(Component.literal("Donor item has no enchantments to fuse!").withStyle(ChatFormatting.RED));
			return;
		}

		boolean targetIsBook = target.is(Items.ENCHANTED_BOOK) || target.is(Items.BOOK);
		if (target.is(Items.BOOK)) {
			target = new ItemStack(Items.ENCHANTED_BOOK);
			items.set(SLOT_TARGET, target);
		}
		ItemEnchantments base = targetIsBook
				? target.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
				: target.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(base);
		for (Object2IntMap.Entry<Holder<Enchantment>> entry : donorEnch.entrySet()) {
			Holder<Enchantment> h = entry.getKey();
			int donorLvl = entry.getIntValue();
			int existingLvl = base.getLevel(h);
			int combined = existingLvl == donorLvl
					? Math.min(h.value().getMaxLevel(), existingLvl + 1)
					: Math.max(existingLvl, donorLvl);
			merged.set(h, combined);
		}
		target.set(targetIsBook ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, merged.toImmutable());
		target.set(DataComponents.REPAIR_COST, 0); // Reset anvil penalty!
		donor.shrink(1);
		if (!player.isCreative()) {
			player.giveExperienceLevels(-xpCost);
		}
		setChanged();
		serverLevel.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
				worldPosition.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.06);
		serverLevel.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9f, 1.4f);
		player.sendOverlayMessage(Component.literal("AI Fusion Complete! Anvil repair penalty reset.")
				.withStyle(ChatFormatting.GREEN));
	}

	/** Strips Curse of Binding and Curse of Vanishing from Slot 0. */
	public void purgeCurses(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (cachedTier < 1 || cachedFlops < 300) {
			player.sendOverlayMessage(Component.literal("Curse Purge requires AI Tier 1 & 300 FLOPS!").withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack target = items.get(SLOT_TARGET);
		if (target.isEmpty()) return;

		boolean isBook = target.is(Items.ENCHANTED_BOOK);
		ItemEnchantments current = target.getOrDefault(
				isBook ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		ItemEnchantments.Mutable cleaned = new ItemEnchantments.Mutable(current);
		boolean removed = false;
		for (Holder<Enchantment> h : current.keySet()) {
			if (h.is(Enchantments.BINDING_CURSE) || h.is(Enchantments.VANISHING_CURSE)) {
				cleaned.set(h, 0);
				removed = true;
			}
		}
		if (!removed) {
			player.sendOverlayMessage(Component.literal("No curses detected on item.").withStyle(ChatFormatting.GRAY));
			return;
		}
		target.set(isBook ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, cleaned.toImmutable());
		setChanged();
		serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
				worldPosition.getZ() + 0.5, 16, 0.25, 0.25, 0.25, 0.04);
		serverLevel.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.0f, 1.4f);
		player.sendOverlayMessage(Component.literal("AI Purged all curses from item!").withStyle(ChatFormatting.GREEN));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, EnchantSynthesizerBlockEntity synth) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 48.0);
		boolean online = cluster != null && cluster.stats().isOnline();
		synth.cachedFlops = online ? cluster.stats().flops() : 0;
		synth.cachedTier = online ? cluster.stats().modelTier() : 0;
		if (state.getValue(EnchantSynthesizerBlock.ACTIVE) != online) {
			level.setBlock(pos, state.setValue(EnchantSynthesizerBlock.ACTIVE, online), Block.UPDATE_ALL);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		selectedIdx = input.getIntOr("selected_ench", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putInt("selected_ench", selectedIdx);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.tomyen.enchant_synthesizer");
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
		return new EnchantSynthesizerMenu(containerId, inventory, this, this, data);
	}
}
