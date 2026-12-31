package com.jheinz.tomyen.worldevents.cheese;

import java.util.function.Function;

import com.mojang.serialization.MapCodec;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;

import com.jheinz.tomyen.MyMod;

/**
 * Moon Cheese Meteorites: rare golden-crust cheese crash sites, falling Moon Cheese Meteors on dark nights,
 * edible Moon Cheese Wedges, and the Lunar Gravity status effect.
 */
public final class MoonCheese {
	/** 60 seconds (1200 ticks) of Lunar Gravity per wedge eaten. */
	public static final int LUNAR_GRAVITY_TICKS = 1200;

	public static final Holder<MobEffect> LUNAR_GRAVITY = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, MyMod.id("lunar_gravity"), new LunarGravityEffect());

	/** Charred dark-amber toasted cheese crust with warm golden cracks; drops 2-3 wedges (or itself with Silk Touch). */
	public static final Block CRUSTED_MOON_CHEESE = block("crusted_moon_cheese", Block::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BROWN)
					.strength(1.8f, 6.0f)
					.sound(SoundType.BASALT));

	/** Rich buttery golden Swiss moon cheese core; drops 3-4 wedges (or itself with Silk Touch) and softly glows. */
	public static final Block MOON_CHEESE_BLOCK = block("moon_cheese_block", MoonCheeseBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_YELLOW)
					.strength(0.9f, 3.0f)
					.sound(SoundType.SPONGE)
					.lightLevel(state -> 4));

	/** Edible wedge: 5 hunger, 0.7 saturation, always edible, grants 60 seconds of Lunar Gravity. */
	public static final Item MOON_CHEESE_WEDGE = register("moon_cheese_wedge", MoonCheeseWedgeItem::new,
			new Item.Properties()
					.rarity(Rarity.UNCOMMON)
					.food(new FoodProperties.Builder()
									.nutrition(5)
									.saturationModifier(0.7f)
									.alwaysEdible()
									.build(),
							Consumables.defaultFood()
									.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(LUNAR_GRAVITY, LUNAR_GRAVITY_TICKS, 0)))
									.build()));

	public static final EntityType<CheeseMeteorEntity> CHEESE_METEOR = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			key(Registries.ENTITY_TYPE, "cheese_meteor"),
			EntityType.Builder.<CheeseMeteorEntity>of(CheeseMeteorEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(1.0f, 1.0f)
					.fireImmune()
					.clientTrackingRange(16)
					.updateInterval(1)
					.build(key(Registries.ENTITY_TYPE, "cheese_meteor")));

	public static final MapCodec<CheeseMeteoriteCrashSiteFeature> CHEESE_CRASH_SITE = Registry.register(
			BuiltInRegistries.FEATURE_TYPE,
			MyMod.id("cheese_meteorite_crash_site"),
			CheeseMeteoriteCrashSiteFeature.CODEC);

	private static final ResourceKey<PlacedFeature> CHEESE_CRASH_SITE_PLACED =
			ResourceKey.create(Registries.PLACED_FEATURE, MyMod.id("cheese_meteorite_crash_site"));

	private MoonCheese() {
	}

	private static <T> ResourceKey<T> key(ResourceKey<? extends Registry<T>> registry, String name) {
		return ResourceKey.create(registry, MyMod.id(name));
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = key(Registries.BLOCK, name);
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = key(Registries.ITEM, name);
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> itemKey = key(Registries.ITEM, name);
		return Registry.register(BuiltInRegistries.ITEM, itemKey, factory.apply(properties.setId(itemKey)));
	}

	public static void initialize() {
		// Rarer surface crash site in Overworld land biomes (placed feature rarity chance 80 vs 32 for iron meteorites).
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld()
						.and(BiomeSelectors.tag(BiomeTags.IS_OCEAN).negate())
						.and(BiomeSelectors.tag(BiomeTags.IS_RIVER).negate()),
				GenerationStep.Decoration.TOP_LAYER_MODIFICATION, CHEESE_CRASH_SITE_PLACED);

		CheeseMeteorShowers.initialize();
		MoonCheeseGear.initialize();

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output ->
				output.insertAfter(Items.SPONGE, CRUSTED_MOON_CHEESE, MOON_CHEESE_BLOCK));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(output ->
				output.insertAfter(Items.HONEYCOMB_BLOCK, CRUSTED_MOON_CHEESE, MOON_CHEESE_BLOCK));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output ->
				output.insertAfter(Items.GOLDEN_CARROT, MOON_CHEESE_WEDGE));
	}
}
