package com.jheinz.tomyen.arsenal.techb;

import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.fishing.Fishing;

/**
 * Holds the mounted boss drop / mob skull / rare trophy for {@link BossTrophyStandBlock}, syncs it to clients for
 * gentle rotating BER display, and radiates a 16-block base-wide aura buff tailored to the mounted trophy!
 */
public class BossTrophyStandBlockEntity extends BlockEntity {
	private static final double AURA_RADIUS = 16.0;
	private static final int AURA_INTERVAL = 40;
	private static final int EFFECT_TICKS = 110;

	private static final Set<Item> VANILLA_TROPHIES = Set.of(
			Items.DRAGON_EGG, Items.DRAGON_HEAD, Items.WITHER_SKELETON_SKULL,
			Items.SKELETON_SKULL, Items.ZOMBIE_HEAD, Items.CREEPER_HEAD,
			Items.PIGLIN_HEAD, Items.PLAYER_HEAD, Items.NETHER_STAR,
			Items.HEART_OF_THE_SEA, Items.TOTEM_OF_UNDYING, Items.HEAVY_CORE,
			Items.TRIDENT, Items.BEACON, Items.ENDER_EYE);

	private static final Set<String> TOMYEN_TROPHY_PATHS = Set.of(
			"frozen_heart", "frontier_core", "star_crystal_shard", "star_crystal_cluster", "star_crystal_block",
			"ancient_dragon_scale", "ender_dragon_scale", "leader_core", "shade_heart",
			"hag_charm", "boar_tusk", "moose_antler", "werewolf_pelt",
			"alien_reactor", "alien_alloy", "singularity_silicon", "encrypted_data_drive");

	private ItemStack trophy = ItemStack.EMPTY;
	private int auraTimer;

	public BossTrophyStandBlockEntity(BlockPos pos, BlockState state) {
		super(TechWeaponsB.BOSS_TROPHY_STAND_ENTITY, pos, state);
	}

	public ItemStack trophy() {
		return trophy;
	}

	public void setTrophy(ItemStack stack) {
		this.trophy = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
		setChanged();
	}

	public static boolean isEligibleTrophy(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (VANILLA_TROPHIES.contains(stack.getItem())) {
			return true;
		}
		if (stack.has(Fishing.TROPHY)) {
			return true;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (TOMYEN_TROPHY_PATHS.contains(id.getPath())) {
			return true;
		}
		Rarity rarity = stack.getRarity();
		return rarity == Rarity.RARE || rarity == Rarity.EPIC;
	}

	public Component auraDescription() {
		if (trophy.isEmpty()) {
			return Component.literal("None");
		}
		String path = BuiltInRegistries.ITEM.getKey(trophy.getItem()).getPath();
		if (path.equals("cinder_drake_skull_trophy")) {
			return Component.literal("Strength II & Fire Resistance");
		}
		if (path.equals("starbound_gyro_trophy")) {
			return Component.literal("Haste II, Speed & Jump Boost");
		}
		if (path.equals("sovereign_crown_trophy")) {
			return Component.literal("Regeneration II & Night Vision");
		}
		if (path.equals("overlord_optic_trophy")) {
			return Component.literal("Haste II & Speed");
		}
		if (path.equals("matriarch_lantern_trophy")) {
			return Component.literal("Water Breathing, Dolphin's Grace & Luck II");
		}
		if (path.equals("slag_colossus_core_trophy")) {
			return Component.literal("Fire Resistance & Resistance");
		}
		if (path.equals("scrap_king_crown_trophy")) {
			return Component.literal("Haste & Luck");
		}
		if (trophy.is(Items.DRAGON_EGG) || trophy.is(Items.DRAGON_HEAD) || path.contains("dragon_scale")) {
			return Component.literal("Strength & Fire Resistance");
		}
		if (path.equals("frozen_heart")) {
			return Component.literal("Resistance & Frost Shield");
		}
		if (path.equals("frontier_core") || path.equals("singularity_silicon")) {
			return Component.literal("Haste II & Night Vision");
		}
		if (path.contains("star_crystal") || trophy.is(Items.NETHER_STAR) || trophy.is(Items.BEACON)) {
			return Component.literal("Haste & Speed");
		}
		if (path.equals("leader_core") || path.equals("boar_tusk") || path.equals("moose_antler") || path.equals("werewolf_pelt")) {
			return Component.literal("Speed & Strength");
		}
		if (path.equals("shade_heart") || path.equals("hag_charm") || trophy.is(Items.TOTEM_OF_UNDYING)) {
			return Component.literal("Regeneration & Luck");
		}
		if (path.equals("alien_reactor") || path.equals("alien_alloy")) {
			return Component.literal("Jump Boost II & Slow Falling");
		}
		if (trophy.has(Fishing.TROPHY) || trophy.is(Items.HEART_OF_THE_SEA) || trophy.is(Items.TRIDENT)) {
			return Component.literal("Luck II & Dolphin's Grace");
		}
		if (trophy.is(Items.WITHER_SKELETON_SKULL) || trophy.is(Items.HEAVY_CORE)) {
			return Component.literal("Strength & Resistance");
		}
		return Component.literal("Luck & Regeneration");
	}

	private List<MobEffectInstance> buildAuraEffects() {
		String path = BuiltInRegistries.ITEM.getKey(trophy.getItem()).getPath();
		if (path.equals("cinder_drake_skull_trophy")) {
			return List.of(
					ambient(MobEffects.STRENGTH, 1),
					ambient(MobEffects.FIRE_RESISTANCE, 0));
		}
		if (path.equals("starbound_gyro_trophy")) {
			return List.of(
					ambient(MobEffects.HASTE, 1),
					ambient(MobEffects.SPEED, 0),
					ambient(MobEffects.JUMP_BOOST, 0));
		}
		if (path.equals("sovereign_crown_trophy")) {
			return List.of(
					ambient(MobEffects.REGENERATION, 1),
					ambient(MobEffects.NIGHT_VISION, 0));
		}
		if (path.equals("overlord_optic_trophy")) {
			return List.of(
					ambient(MobEffects.HASTE, 1),
					ambient(MobEffects.SPEED, 0));
		}
		if (path.equals("matriarch_lantern_trophy")) {
			return List.of(
					ambient(MobEffects.WATER_BREATHING, 0),
					ambient(MobEffects.DOLPHINS_GRACE, 0),
					ambient(MobEffects.LUCK, 1));
		}
		if (path.equals("slag_colossus_core_trophy")) {
			return List.of(
					ambient(MobEffects.FIRE_RESISTANCE, 0),
					ambient(MobEffects.RESISTANCE, 0));
		}
		if (path.equals("scrap_king_crown_trophy")) {
			return List.of(
					ambient(MobEffects.HASTE, 0),
					ambient(MobEffects.LUCK, 0));
		}
		if (trophy.is(Items.DRAGON_EGG) || trophy.is(Items.DRAGON_HEAD) || path.contains("dragon_scale")) {
			return List.of(
					ambient(MobEffects.STRENGTH, 0),
					ambient(MobEffects.FIRE_RESISTANCE, 0));
		}
		if (path.equals("frozen_heart")) {
			return List.of(ambient(MobEffects.RESISTANCE, 0));
		}
		if (path.equals("frontier_core") || path.equals("singularity_silicon")) {
			return List.of(
					ambient(MobEffects.HASTE, 1),
					ambient(MobEffects.NIGHT_VISION, 0));
		}
		if (path.contains("star_crystal") || trophy.is(Items.NETHER_STAR) || trophy.is(Items.BEACON)) {
			return List.of(
					ambient(MobEffects.HASTE, 0),
					ambient(MobEffects.SPEED, 0));
		}
		if (path.equals("leader_core") || path.equals("boar_tusk") || path.equals("moose_antler") || path.equals("werewolf_pelt")) {
			return List.of(
					ambient(MobEffects.SPEED, 0),
					ambient(MobEffects.STRENGTH, 0));
		}
		if (path.equals("shade_heart") || path.equals("hag_charm") || trophy.is(Items.TOTEM_OF_UNDYING)) {
			return List.of(
					ambient(MobEffects.REGENERATION, 0),
					ambient(MobEffects.LUCK, 0));
		}
		if (path.equals("alien_reactor") || path.equals("alien_alloy")) {
			return List.of(
					ambient(MobEffects.JUMP_BOOST, 1),
					ambient(MobEffects.SLOW_FALLING, 0));
		}
		if (trophy.has(Fishing.TROPHY) || trophy.is(Items.HEART_OF_THE_SEA) || trophy.is(Items.TRIDENT)) {
			return List.of(
					ambient(MobEffects.LUCK, 1),
					ambient(MobEffects.DOLPHINS_GRACE, 0));
		}
		if (trophy.is(Items.WITHER_SKELETON_SKULL) || trophy.is(Items.HEAVY_CORE)) {
			return List.of(
					ambient(MobEffects.STRENGTH, 0),
					ambient(MobEffects.RESISTANCE, 0));
		}
		return List.of(
				ambient(MobEffects.LUCK, 0),
				ambient(MobEffects.REGENERATION, 0));
	}

	private static MobEffectInstance ambient(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int amp) {
		return new MobEffectInstance(effect, EFFECT_TICKS, amp, true, false, true);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, BossTrophyStandBlockEntity stand) {
		if (!(level instanceof ServerLevel serverLevel) || stand.trophy.isEmpty()) {
			return;
		}
		if (++stand.auraTimer < AURA_INTERVAL) {
			return;
		}
		stand.auraTimer = 0;
		List<MobEffectInstance> effects = stand.buildAuraEffects();
		boolean thaw = BuiltInRegistries.ITEM.getKey(stand.trophy.getItem()).getPath().equals("frozen_heart");
		for (Player player : serverLevel.getEntitiesOfClass(Player.class, new AABB(pos).inflate(AURA_RADIUS))) {
			if (player.isAlive() && !player.isSpectator()) {
				for (MobEffectInstance eff : effects) {
					player.addEffect(new MobEffectInstance(eff));
				}
				if (thaw) {
					player.setTicksFrozen(0);
				}
			}
		}
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		trophy = input.read("trophy", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!trophy.isEmpty()) {
			output.store("trophy", ItemStack.CODEC, trophy);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !trophy.isEmpty()) {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, trophy);
			trophy = ItemStack.EMPTY;
		}
	}
}
