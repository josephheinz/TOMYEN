package com.jheinz.tomyen.boss.drake;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.dragonscale.Dragonscales;

/**
 * Tier 4 Overworld Dragon Miniboss: the Ancient Cinder Drake ({@code tomyen:ancient_cinder_drake}).
 *
 * <p>A fierce territorial quadruped wyvern/drake stalking the arid mesas, deserts, and windswept stony peaks.
 * Spawns rarely as a loner (weight 1, group 1..1, never within 160 blocks of another, open sky) and can also be
 * summoned via effigy or spawn egg. Provides a direct combat path to Ancient Dragon Scales, Fossilized Dragon Bone,
 * and drops the {@link #CINDER_DRAKE_SKULL_TROPHY} for the Boss Trophy Stand.
 */
public final class CinderDrakeBoss {
	private static final int SPAWN_WEIGHT = 1;

	public static final EntityType<AncientCinderDrake> ANCIENT_CINDER_DRAKE = entity("ancient_cinder_drake",
			EntityType.Builder.of(AncientCinderDrake::new, MobCategory.MONSTER)
					.sized(2.2f, 2.3f)
					.eyeHeight(2.0f)
					.fireImmune()
					.clientTrackingRange(12)
					.notInPeaceful());

	public static final EntityType<CinderFireballProjectile> CINDER_FIREBALL = entity("cinder_fireball",
			EntityType.Builder.<CinderFireballProjectile>of(CinderFireballProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.6f, 0.6f)
					.clientTrackingRange(8)
					.updateInterval(2));

	/** Tier 4 Boss Trophy dropped by the Ancient Cinder Drake; mounts on a Boss Trophy Stand for a base-wide aura. */
	public static final Item CINDER_DRAKE_SKULL_TROPHY = item("cinder_drake_skull_trophy",
			TrophyItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

	public static final Item ANCIENT_CINDER_DRAKE_SPAWN_EGG = item("ancient_cinder_drake_spawn_egg",
			SpawnEggItem::new,
			new Item.Properties().spawnEgg(ANCIENT_CINDER_DRAKE));

	private CinderDrakeBoss() {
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
		FabricDefaultAttributeRegistry.register(ANCIENT_CINDER_DRAKE, AncientCinderDrake.createAttributes());

		SpawnPlacements.register(
				ANCIENT_CINDER_DRAKE,
				SpawnPlacementTypes.ON_GROUND,
				Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				AncientCinderDrake::checkDrakeSpawnRules);

		// Rare territorial loner spawns in arid mesas, deserts, and high rocky peaks.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.BADLANDS,
						Biomes.ERODED_BADLANDS,
						Biomes.WOODED_BADLANDS,
						Biomes.DESERT,
						Biomes.STONY_PEAKS,
						Biomes.JAGGED_PEAKS),
				MobCategory.MONSTER,
				ANCIENT_CINDER_DRAKE,
				SPAWN_WEIGHT,
				1,
				1);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.RAVAGER_SPAWN_EGG, ANCIENT_CINDER_DRAKE_SPAWN_EGG));

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
				.register(output -> output.insertAfter(Dragonscales.DRAGONBONE_LONG_SWORD, CINDER_DRAKE_SKULL_TROPHY));
	}

	/** Epic boss trophy item with wrapped lore explaining its Boss Trophy Stand aura. */
	public static class TrophyItem extends Item {
		private static final List<String> LORE = List.of(
				"tooltip.tomyen.cinder_drake_skull_trophy.lore",
				"tooltip.tomyen.cinder_drake_skull_trophy.stand");

		public TrophyItem(Properties properties) {
			super(properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> tooltip, TooltipFlag flag) {
			tooltip.accept(Component.translatable(LORE.get(0)).withStyle(ChatFormatting.GOLD));
			tooltip.accept(Component.translatable(LORE.get(1)).withStyle(ChatFormatting.GRAY));
		}
	}
}
