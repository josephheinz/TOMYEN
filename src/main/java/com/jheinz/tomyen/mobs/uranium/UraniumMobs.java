package com.jheinz.tomyen.mobs.uranium;

import java.util.function.Function;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import com.jheinz.tomyen.ModEffects;
import com.jheinz.tomyen.MyMod;

/**
 * Uranium Mutant Mobs:
 * <ul>
 * <li>{@link GlowingRatKing} — a radial tangled ring of radioactive mutant rats deep underground that splits on death
 * (Size 3 -> 2x Size 2 -> 2x Size 1), irradiating prey and dropping Raw Uranium.</li>
 * <li>{@link TwoHeadedCow} — a passive Overworld mutant cow with two independently animated heads that can be milked
 * for {@link #ANTI_RADIATION_MILK_BUCKET}.</li>
 * <li>{@link AntiRadiationMilkItem} — clears all negative effects and Radiation Sickness, granting 2 minutes of
 * {@link #RADIATION_SHIELD} (full Radiation &amp; Poison immunity).</li>
 * </ul>
 */
public final class UraniumMobs {
	/** Beneficial effect from Anti-Radiation Milk: blocks Radiation Sickness and Poison. */
	public static final Holder<MobEffect> RADIATION_SHIELD = Registry.registerForHolder(
			BuiltInRegistries.MOB_EFFECT, MyMod.id("radiation_shield"), new RadiationShieldEffect());

	public static final EntityType<GlowingRatKing> GLOWING_RAT_KING = entity("glowing_rat_king",
			EntityType.Builder.of(GlowingRatKing::new, MobCategory.MONSTER)
					.sized(1.25f, 0.55f)
					.eyeHeight(0.32f)
					.clientTrackingRange(8)
					.notInPeaceful());

	public static final EntityType<TwoHeadedCow> TWO_HEADED_COW = entity("two_headed_cow",
			EntityType.Builder.of(TwoHeadedCow::new, MobCategory.CREATURE)
					.sized(1.05f, 1.4f)
					.eyeHeight(1.25f)
					.clientTrackingRange(10));

	public static final Item ANTI_RADIATION_MILK_BUCKET = item("anti_radiation_milk_bucket", AntiRadiationMilkItem::new,
			new Item.Properties()
					.stacksTo(1)
					.rarity(Rarity.UNCOMMON)
					.usingConvertsTo(Items.BUCKET)
					.component(DataComponents.CONSUMABLE, Consumables.defaultDrink().build()));

	public static final Item GLOWING_RAT_KING_SPAWN_EGG = item("glowing_rat_king_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(GLOWING_RAT_KING));

	public static final Item TWO_HEADED_COW_SPAWN_EGG = item("two_headed_cow_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(TWO_HEADED_COW));

	private UraniumMobs() {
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
		FabricDefaultAttributeRegistry.register(GLOWING_RAT_KING, GlowingRatKing.createAttributes());
		FabricDefaultAttributeRegistry.register(TWO_HEADED_COW, TwoHeadedCow.createAttributes());

		SpawnPlacements.register(GLOWING_RAT_KING, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				GlowingRatKing::checkGlowingRatKingSpawnRules);
		SpawnPlacements.register(TWO_HEADED_COW, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				Animal::checkAnimalSpawnRules);

		// Glowing Rat King: deep caves (y < 10 enforced in spawn rules, boosted near Uranium Ore).
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, GLOWING_RAT_KING, 14, 1, 1);

		// Two-Headed Cow: rare Overworld pasture/forest/swamp mutant.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW,
						Biomes.SWAMP, Biomes.MANGROVE_SWAMP,
						Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.DARK_FOREST),
				MobCategory.CREATURE, TWO_HEADED_COW, 3, 1, 2);

		// Radiation Shield blocks Poison and Radiation Sickness from taking hold.
		ServerMobEffectEvents.ALLOW_ADD.register((effect, entity, context) -> {
			if (entity.hasEffect(RADIATION_SHIELD)
					&& (effect.is(ModEffects.RADIATION_SICKNESS) || effect.is(MobEffects.POISON))) {
				return false;
			}
			return true;
		});

		// Backup purge on server tick so even forceAddEffect (used by Radiation.irradiate) cannot accumulate while shielded.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.isAlive() && player.hasEffect(RADIATION_SHIELD)) {
					if (player.hasEffect(ModEffects.RADIATION_SICKNESS)) {
						player.removeEffect(ModEffects.RADIATION_SICKNESS);
					}
					if (player.hasEffect(MobEffects.POISON)) {
						player.removeEffect(MobEffects.POISON);
					}
				}
			}
		});

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.insertAfter(Items.COW_SPAWN_EGG, TWO_HEADED_COW_SPAWN_EGG);
			output.insertAfter(Items.SILVERFISH_SPAWN_EGG, GLOWING_RAT_KING_SPAWN_EGG);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output ->
				output.insertAfter(Items.MILK_BUCKET, ANTI_RADIATION_MILK_BUCKET));
	}
}
