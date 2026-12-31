package com.jheinz.tomyen.casino.slot;

import java.util.Set;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.casino.Casinos;
import com.jheinz.tomyen.fishing.BaitItem;
import com.jheinz.tomyen.fishing.Fishing;
import com.jheinz.tomyen.fishing.RodModifiers;

/**
 * Upright Casino Slot Machine block + top-tier {@link #GOLDEN_TROPHY_BAIT} jackpot fishing lure.
 * <ul>
 *   <li>Right-Click with 1 Emerald: standard 2.5s animated reel spin.</li>
 *   <li>Shift+Right-Click with 5 Emeralds: High-Stakes 5x Spin with boosted jackpot odds (~22%) &amp; bigger payouts!</li>
 *   <li>Jackpot ({@code [ ★ | ★ | ★ ]}): guaranteed {@link #GOLDEN_TROPHY_BAIT} + bonus Stink Bait + 16-32 Emeralds!</li>
 * </ul>
 */
public final class SlotMachines {
	public static final Block SLOT_MACHINE = registerBlock("slot_machine", SlotMachineBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_RED)
					.strength(3.0f, 6.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.lightLevel(state -> state.getValue(SlotMachineBlock.SPINNING) ? 10 : 3));

	public static final BlockEntityType<SlotMachineBlockEntity> SLOT_MACHINE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("slot_machine"),
			new BlockEntityType<>(SlotMachineBlockEntity::new, Set.of(SLOT_MACHINE)));

	/**
	 * Top-tier gilded trophy fishing lure won from the Slot Machine Jackpot:
	 * huge trophy weight bonus (+125%), massive rarity bias (+35%), faster bites, and wider catch zone!
	 */
	public static final Item GOLDEN_TROPHY_BAIT = registerItem("golden_trophy_bait",
			properties -> new BaitItem(properties, new BaitItem.Effect(
					RodModifiers.builder().biteTicks(60).zone(0.12f).rarity(0.35f).build(),
					1.25f, null, 1.0f, 0.0f, false, 0)),
			new Item.Properties().rarity(Rarity.EPIC));

	private static final ResourceKey<CreativeModeTab> CASINO_TAB =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, MyMod.id("casino"));
	private static final ResourceKey<CreativeModeTab> FUNCTIONAL_BLOCKS_TAB =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks"));

	private SlotMachines() {
	}

	private static Block registerBlock(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		// Intercept Shift+Right-Click holding Emeralds BEFORE vanilla skips block.useItemOn when sneaking!
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.isShiftKeyDown()) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (!state.is(SLOT_MACHINE)) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			if (!held.is(Items.EMERALD)) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide() && player instanceof ServerPlayer sp
					&& level.getBlockEntity(pos) instanceof SlotMachineBlockEntity be) {
				be.trySpin(sp, (ServerLevel) level, held, true);
			}
			return InteractionResult.SUCCESS;
		});

		CreativeModeTabEvents.modifyOutputEvent(CASINO_TAB).register(output -> {
			output.insertAfter(Casinos.CRAPS_TABLE, SLOT_MACHINE);
			output.accept(GOLDEN_TROPHY_BAIT);
		});
		CreativeModeTabEvents.modifyOutputEvent(FUNCTIONAL_BLOCKS_TAB).register(output ->
				output.insertAfter(Items.JUKEBOX, SLOT_MACHINE));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output ->
				output.insertAfter(Fishing.STAR_BAIT, GOLDEN_TROPHY_BAIT));
	}
}
