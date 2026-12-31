package com.jheinz.tomyen.boss.scrap;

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

import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.MyMod;

/**
 * Tier 1 early-game mini-boss: The Scrap King ({@code tomyen:scrap_king}), its fiery slag projectile
 * ({@code tomyen:scrap_cinder}), its signature mountable trophy ({@code tomyen:scrap_king_crown_trophy}),
 * and its spawn egg ({@code tomyen:scrap_king_spawn_egg}).
 */
public final class ScrapKingBoss {
	public static final EntityType<ScrapKing> SCRAP_KING = entity("scrap_king",
			EntityType.Builder.of(ScrapKing::new, MobCategory.MONSTER)
					.sized(1.4f, 2.65f)
					.eyeHeight(2.25f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<ScrapCinderProjectile> SCRAP_CINDER = entity("scrap_cinder",
			EntityType.Builder.<ScrapCinderProjectile>of(ScrapCinderProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.45f, 0.45f)
					.clientTrackingRange(8)
					.updateInterval(4));

	public static final Item SCRAP_KING_CROWN_TROPHY = item("scrap_king_crown_trophy",
			ScrapKingTrophyItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());

	public static final Item SCRAP_KING_SPAWN_EGG = item("scrap_king_spawn_egg",
			SpawnEggItem::new,
			new Item.Properties().spawnEgg(SCRAP_KING));

	private ScrapKingBoss() {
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
		FabricDefaultAttributeRegistry.register(SCRAP_KING, ScrapKing.createAttributes());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.IRON_GOLEM_SPAWN_EGG, SCRAP_KING_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
				.register(output -> output.insertAfter(ModItems.TECH_SCRAP, SCRAP_KING_CROWN_TROPHY));
	}
}
