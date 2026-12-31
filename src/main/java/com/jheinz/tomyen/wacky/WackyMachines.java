package com.jheinz.tomyen.wacky;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.wacky.fax.FaxMachineBlock;
import com.jheinz.tomyen.wacky.fax.FaxMachineBlockEntity;
import com.jheinz.tomyen.wacky.fax.FaxNumberSlipItem;
import com.jheinz.tomyen.wacky.microwave.CursedFishItem;
import com.jheinz.tomyen.wacky.microwave.MicrowaveBlock;
import com.jheinz.tomyen.wacky.microwave.MicrowaveBlockEntity;

/**
 * Registers TOMYEN's chaotic countertop &amp; office appliances:
 * <ul>
 *   <li><b>Microwave</b> ({@code tomyen:microwave}) &amp; <b>Cursed Fish</b> ({@code tomyen:cursed_fish})</li>
 *   <li><b>Fax Machine</b> ({@code tomyen:fax_machine}) &amp; <b>Fax Number Slip</b> ({@code tomyen:fax_number_slip})</li>
 * </ul>
 */
public final class WackyMachines {
	// --- Data Components ---------------------------------------------------------------------------------------
	public static final DataComponentType<String> FAX_NUMBER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("fax_number"),
			DataComponentType.<String>builder()
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.build());

	// --- Blocks ------------------------------------------------------------------------------------------------
	public static final Block MICROWAVE = blockOnly("microwave", MicrowaveBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.QUARTZ)
					.strength(2.5f, 5.0f)
					.sound(SoundType.METAL)
					.requiresCorrectToolForDrops()
					.noOcclusion()
					.lightLevel(s -> s.getValue(MicrowaveBlock.RUNNING) ? 10 : 0));

	public static final Block FAX_MACHINE = blockOnly("fax_machine", FaxMachineBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.SAND)
					.strength(2.5f, 5.0f)
					.sound(SoundType.METAL)
					.requiresCorrectToolForDrops()
					.noOcclusion()
					.lightLevel(s -> s.getValue(FaxMachineBlock.TRANSMITTING) ? 7 : 2));

	// --- Block Entities ----------------------------------------------------------------------------------------
	public static final BlockEntityType<MicrowaveBlockEntity> MICROWAVE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("microwave"),
			new BlockEntityType<>(MicrowaveBlockEntity::new, Set.of(MICROWAVE)));

	public static final BlockEntityType<FaxMachineBlockEntity> FAX_MACHINE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("fax_machine"),
			new BlockEntityType<>(FaxMachineBlockEntity::new, Set.of(FAX_MACHINE)));

	// --- Items -------------------------------------------------------------------------------------------------
	public static final Item MICROWAVE_ITEM = item("microwave",
			p -> new BlockItem(MICROWAVE, p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
						Consumer<Component> tooltip, TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.microwave.1").withStyle(ChatFormatting.GOLD));
					tooltip.accept(Component.translatable("tooltip.tomyen.microwave.2").withStyle(ChatFormatting.RED));
				}
			}, new Item.Properties().rarity(Rarity.UNCOMMON).useBlockDescriptionPrefix());

	public static final Item FAX_MACHINE_ITEM = item("fax_machine",
			p -> new BlockItem(FAX_MACHINE, p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
						Consumer<Component> tooltip, TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.fax_machine.1").withStyle(ChatFormatting.AQUA));
					tooltip.accept(Component.translatable("tooltip.tomyen.fax_machine.2").withStyle(ChatFormatting.GRAY));
				}
			}, new Item.Properties().rarity(Rarity.UNCOMMON).useBlockDescriptionPrefix());

	public static final Item CURSED_FISH = item("cursed_fish", CursedFishItem::new,
			new Item.Properties()
					.rarity(Rarity.UNCOMMON)
					.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.2f).alwaysEdible().build(),
							Consumables.DEFAULT_FOOD));

	public static final Item FAX_NUMBER_SLIP = item("fax_number_slip", FaxNumberSlipItem::new,
			new Item.Properties().stacksTo(16));

	private WackyMachines() {
	}

	private static Block blockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		// Vanilla creative tabs
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> {
			out.accept(MICROWAVE_ITEM);
			out.accept(FAX_MACHINE_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(out ->
				out.accept(CURSED_FISH));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out ->
				out.accept(FAX_NUMBER_SLIP));

		// TOMYEN category creative tabs
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.SURVIVAL_TAB_KEY).register(out -> {
			out.accept(MICROWAVE_ITEM);
			out.accept(CURSED_FISH);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.ECONOMY_TAB_KEY).register(out -> {
			out.accept(FAX_MACHINE_ITEM);
			out.accept(FAX_NUMBER_SLIP);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.FISHING_TAB_KEY).register(out ->
				out.accept(CURSED_FISH));
	}
}
