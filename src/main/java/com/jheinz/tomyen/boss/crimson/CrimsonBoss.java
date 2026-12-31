package com.jheinz.tomyen.boss.crimson;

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
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import com.jheinz.tomyen.MyMod;

/**
 * Tier 3 Boss — The Crimson Sovereign ({@code tomyen:crimson_sovereign}):
 * levitating vampire monarch, its Blood Sigil rune projectiles, Crimson Bat summons,
 * signature Boss Trophy ({@code tomyen:sovereign_crown_trophy}), and spawn egg.
 */
public final class CrimsonBoss {
	private static final ResourceKey<CreativeModeTab> BOSSES_TAB_KEY =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, MyMod.id("bosses"));

	public static final EntityType<CrimsonSovereign> CRIMSON_SOVEREIGN = entity("crimson_sovereign",
			EntityType.Builder.of(CrimsonSovereign::new, MobCategory.MONSTER)
					.sized(0.95f, 2.15f)
					.eyeHeight(1.85f)
					.clientTrackingRange(12)
					.notInPeaceful());

	public static final EntityType<BloodSigilProjectile> BLOOD_SIGIL = entity("blood_sigil",
			EntityType.Builder.<BloodSigilProjectile>of(BloodSigilProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.55f, 0.55f)
					.clientTrackingRange(10)
					.updateInterval(2));

	public static final EntityType<CrimsonBat> CRIMSON_BAT = entity("crimson_bat",
			EntityType.Builder.of(CrimsonBat::new, MobCategory.MONSTER)
					.noLootTable()
					.sized(0.5f, 0.55f)
					.eyeHeight(0.32f)
					.clientTrackingRange(8)
					.notInPeaceful());

	public static final Item SOVEREIGN_CROWN_TROPHY = item("sovereign_crown_trophy",
			SovereignCrownTrophyItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

	public static final Item CRIMSON_SOVEREIGN_SPAWN_EGG = item("crimson_sovereign_spawn_egg",
			SpawnEggItem::new,
			new Item.Properties().spawnEgg(CRIMSON_SOVEREIGN));

	private CrimsonBoss() {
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
		FabricDefaultAttributeRegistry.register(CRIMSON_SOVEREIGN, CrimsonSovereign.createAttributes());
		FabricDefaultAttributeRegistry.register(CRIMSON_BAT, CrimsonBat.createAttributes());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.BAT_SPAWN_EGG, CRIMSON_SOVEREIGN_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(SOVEREIGN_CROWN_TROPHY);
			output.accept(CRIMSON_SOVEREIGN_SPAWN_EGG);
		});
		// Also populate the dedicated Bosses tab if registered by the boss framework.
		CreativeModeTabEvents.modifyOutputEvent(BOSSES_TAB_KEY).register(output -> {
			output.accept(SOVEREIGN_CROWN_TROPHY);
			output.accept(CRIMSON_SOVEREIGN_SPAWN_EGG);
		});
	}
}
