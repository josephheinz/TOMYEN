package com.jheinz.tomyen.mobs.fae;

import java.util.function.Function;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import com.jheinz.tomyen.MyMod;

/**
 * Fae &amp; Feywild mobs: the luring {@link WillOWisp}, the shape-shifting pickpocket {@link Changeling},
 * and the towering fungal {@link ToadstoolTroll}.
 */
public final class FaeMobs {
	public static final ResourceKey<Biome> FEYWILD_GLADE = ResourceKey.create(Registries.BIOME, MyMod.id("feywild_glade"));
	public static final ResourceKey<Biome> FEYWILD_MUSHROOM_WILDS = ResourceKey.create(Registries.BIOME, MyMod.id("feywild_mushroom_wilds"));

	public static final EntityType<WillOWisp> WILL_O_WISP = entity("will_o_wisp",
			EntityType.Builder.of(WillOWisp::new, MobCategory.AMBIENT)
					.sized(0.55f, 0.7f)
					.eyeHeight(0.35f)
					.clientTrackingRange(8));

	public static final EntityType<Changeling> CHANGELING = entity("changeling",
			EntityType.Builder.of(Changeling::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f)
					.eyeHeight(1.65f)
					.clientTrackingRange(8));

	public static final EntityType<ToadstoolTroll> TOADSTOOL_TROLL = entity("toadstool_troll",
			EntityType.Builder.of(ToadstoolTroll::new, MobCategory.MONSTER)
					.sized(1.45f, 2.75f)
					.eyeHeight(2.25f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final Item WILL_O_WISP_SPAWN_EGG = item("will_o_wisp_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(WILL_O_WISP));
	public static final Item CHANGELING_SPAWN_EGG = item("changeling_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(CHANGELING));
	public static final Item TOADSTOOL_TROLL_SPAWN_EGG = item("toadstool_troll_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(TOADSTOOL_TROLL));

	private FaeMobs() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(WILL_O_WISP, WillOWisp.createAttributes());
		FabricDefaultAttributeRegistry.register(CHANGELING, Changeling.createAttributes());
		FabricDefaultAttributeRegistry.register(TOADSTOOL_TROLL, ToadstoolTroll.createAttributes());

		SpawnPlacements.register(WILL_O_WISP, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				WillOWisp::checkWillOWispSpawnRules);
		SpawnPlacements.register(CHANGELING, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				Changeling::checkChangelingSpawnRules);
		SpawnPlacements.register(TOADSTOOL_TROLL, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				ToadstoolTroll::checkToadstoolTrollSpawnRules);

		// Will-o'-Wisp: night in Swamps, Mangrove Swamps, Dark Forests, Flower Forests, and the Feywild.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.DARK_FOREST, Biomes.FLOWER_FOREST),
				MobCategory.AMBIENT, WILL_O_WISP, 6, 1, 2);
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(FEYWILD_GLADE, FEYWILD_MUSHROOM_WILDS),
				MobCategory.AMBIENT, WILL_O_WISP, 10, 1, 2);

		// Changeling: rarely in Forests, Birch Forests, Flower Forests, Meadows, Plains at night, and the Feywild.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.MEADOW, Biomes.PLAINS),
				MobCategory.MONSTER, CHANGELING, 5, 1, 1);
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(FEYWILD_GLADE, FEYWILD_MUSHROOM_WILDS),
				MobCategory.MONSTER, CHANGELING, 8, 1, 1);

		// Toadstool Troll: Dark Forests, Old Growth Pine/Spruce Taigas, Mushroom Fields, and the Feywild.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.DARK_FOREST, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.MUSHROOM_FIELDS),
				MobCategory.MONSTER, TOADSTOOL_TROLL, 6, 1, 1);
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(FEYWILD_GLADE),
				MobCategory.MONSTER, TOADSTOOL_TROLL, 7, 1, 1);
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(FEYWILD_MUSHROOM_WILDS),
				MobCategory.MONSTER, TOADSTOOL_TROLL, 14, 1, 1);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output ->
				output.insertAfter(Items.ALLAY_SPAWN_EGG, WILL_O_WISP_SPAWN_EGG, CHANGELING_SPAWN_EGG, TOADSTOOL_TROLL_SPAWN_EGG));
	}
}
