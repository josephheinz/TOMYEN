package com.jheinz.tomyen.mobs.machines;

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
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import com.jheinz.tomyen.MyMod;

/**
 * Backlog Mobs — 4 Rogue Machines:
 * <ul>
 *   <li>{@link RustCrawler}: oxidized copper &amp; rusted iron mechanical scrap spider that hunts dropped items and drops Tech Scrap.</li>
 *   <li>{@link VendingMimic}: disguised village snack vending machine that vends snacks for emeralds (20% jam risk) or wakes up and chomps if attacked/shaken.</li>
 *   <li>{@link RoombaEntity}: zippy vacuum bot swarm that vacuums dropped items into persistent internal storage and pops them back out on death.</li>
 *   <li>{@link DroneHornet}: hovering hazard-striped quadcopter wasp drone that strafes and fires rapid brass BBs ({@link HornetBbProjectile}); takes 2x damage from shotguns, flare launchers, and flak.</li>
 * </ul>
 */
public final class RogueMachines {
	private static final int RUST_CRAWLER_WEIGHT = 22;
	private static final int VENDING_MIMIC_WEIGHT = 3;
	private static final int ROOMBA_WEIGHT = 18;
	private static final int DRONE_HORNET_WEIGHT = 14;

	public static final EntityType<RustCrawler> RUST_CRAWLER = entity("rust_crawler",
			EntityType.Builder.of(RustCrawler::new, MobCategory.MONSTER)
					.sized(0.95f, 0.55f)
					.eyeHeight(0.32f)
					.clientTrackingRange(8)
					.notInPeaceful());

	public static final EntityType<VendingMimic> VENDING_MIMIC = entity("vending_mimic",
			EntityType.Builder.of(VendingMimic::new, MobCategory.MONSTER)
					.sized(0.95f, 1.65f)
					.eyeHeight(1.15f)
					.clientTrackingRange(8)
					.notInPeaceful());

	public static final EntityType<RoombaEntity> ROOMBA = entity("roomba",
			EntityType.Builder.of(RoombaEntity::new, MobCategory.MONSTER)
					.sized(0.65f, 0.25f)
					.eyeHeight(0.15f)
					.clientTrackingRange(8));

	public static final EntityType<DroneHornet> DRONE_HORNET = entity("drone_hornet",
			EntityType.Builder.of(DroneHornet::new, MobCategory.MONSTER)
					.sized(0.75f, 0.55f)
					.eyeHeight(0.30f)
					.clientTrackingRange(10)
					.updateInterval(2)
					.notInPeaceful());

	public static final EntityType<HornetBbProjectile> HORNET_BB = entity("hornet_bb",
			EntityType.Builder.<HornetBbProjectile>of(HornetBbProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.2f, 0.2f)
					.clientTrackingRange(8)
					.updateInterval(2));

	public static final Item RUST_CRAWLER_SPAWN_EGG = item("rust_crawler_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(RUST_CRAWLER));
	public static final Item VENDING_MIMIC_SPAWN_EGG = item("vending_mimic_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(VENDING_MIMIC));
	public static final Item ROOMBA_SPAWN_EGG = item("roomba_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ROOMBA));
	public static final Item DRONE_HORNET_SPAWN_EGG = item("drone_hornet_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(DRONE_HORNET));

	private RogueMachines() {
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
		FabricDefaultAttributeRegistry.register(RUST_CRAWLER, RustCrawler.createAttributes());
		FabricDefaultAttributeRegistry.register(VENDING_MIMIC, VendingMimic.createAttributes());
		FabricDefaultAttributeRegistry.register(ROOMBA, RoombaEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(DRONE_HORNET, DroneHornet.createAttributes());

		SpawnPlacements.register(RUST_CRAWLER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				RustCrawler::checkRustCrawlerSpawnRules);
		SpawnPlacements.register(VENDING_MIMIC, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				VendingMimic::checkVendingMimicSpawnRules);
		SpawnPlacements.register(ROOMBA, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				RoombaEntity::checkRoombaSpawnRules);
		SpawnPlacements.register(DRONE_HORNET, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				DroneHornet::checkDroneHornetSpawnRules);

		// Rust Crawler: packs of 2-4 at night or in caves across common overworld biomes.
		BiomeModifications.addSpawn(
				BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(Biomes.MUSHROOM_FIELDS, Biomes.DEEP_DARK)),
				MobCategory.MONSTER, RUST_CRAWLER, RUST_CRAWLER_WEIGHT, 2, 4);

		// Vending Mimic: rare outdoor loner near villages/plains/savanna/meadow/taiga/snowy plains.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU,
						Biomes.MEADOW, Biomes.TAIGA, Biomes.SNOWY_PLAINS),
				MobCategory.MONSTER, VENDING_MIMIC, VENDING_MIMIC_WEIGHT, 1, 1);

		// Roomba Swarm: swarms of 2-4 across common overworld biomes and caves.
		BiomeModifications.addSpawn(
				BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(Biomes.MUSHROOM_FIELDS, Biomes.DEEP_DARK)),
				MobCategory.MONSTER, ROOMBA, ROOMBA_WEIGHT, 2, 4);

		// Drone Hornet: at night in open biomes (plains, savanna, forest, mountains).
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU,
						Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.MEADOW,
						Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST,
						Biomes.STONY_PEAKS, Biomes.JAGGED_PEAKS),
				MobCategory.MONSTER, DRONE_HORNET, DRONE_HORNET_WEIGHT, 1, 2);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output ->
				output.insertAfter(Items.SPIDER_SPAWN_EGG, RUST_CRAWLER_SPAWN_EGG, VENDING_MIMIC_SPAWN_EGG, ROOMBA_SPAWN_EGG,
						DRONE_HORNET_SPAWN_EGG));
	}
}
