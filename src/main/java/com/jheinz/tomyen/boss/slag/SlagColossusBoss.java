package com.jheinz.tomyen.boss.slag;

import java.util.List;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.metal.HintItem;

/**
 * Tier 1.5 Cave/Shale Boss — The Slag Colossus ({@code tomyen:slag_colossus}):
 * a hulking oil-shale and volcanic slag cave golem capped in glossy crude oil with blazing magma fissures.
 * Registers the boss entity, its burning crude-oil glob projectile, its signature trophy drop
 * ({@link #SLAG_COLOSSUS_CORE_TROPHY}, Molten Slag Heart), and its spawn egg.
 */
public final class SlagColossusBoss {
	public static final EntityType<SlagColossus> SLAG_COLOSSUS = entity("slag_colossus",
			EntityType.Builder.of(SlagColossus::new, MobCategory.MONSTER)
					.sized(1.5f, 2.5f)
					.eyeHeight(2.05f)
					.fireImmune()
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<SlagOilGlobProjectile> SLAG_OIL_GLOB = entity("slag_oil_glob",
			EntityType.Builder.<SlagOilGlobProjectile>of(SlagOilGlobProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.6f, 0.6f)
					.clientTrackingRange(8)
					.updateInterval(5));

	/** Signature trophy dropped by The Slag Colossus — mounts on a Boss Trophy Stand. */
	public static final Item SLAG_COLOSSUS_CORE_TROPHY = item("slag_colossus_core_trophy",
			properties -> new HintItem(properties, List.of(
					"tooltip.tomyen.slag_colossus_core_trophy.lore",
					"tooltip.tomyen.slag_colossus_core_trophy.mount")),
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());

	public static final Item SLAG_COLOSSUS_SPAWN_EGG = item("slag_colossus_spawn_egg",
			SpawnEggItem::new,
			new Item.Properties().spawnEgg(SLAG_COLOSSUS));

	private SlagColossusBoss() {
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
		FabricDefaultAttributeRegistry.register(SLAG_COLOSSUS, SlagColossus.createAttributes());
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.IRON_GOLEM_SPAWN_EGG, SLAG_COLOSSUS_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
				.register(output -> output.insertAfter(Items.HEART_OF_THE_SEA, SLAG_COLOSSUS_CORE_TROPHY));
	}
}
