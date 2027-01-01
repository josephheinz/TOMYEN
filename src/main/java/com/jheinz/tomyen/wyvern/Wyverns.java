package com.jheinz.tomyen.wyvern;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.drake.CinderDrakeBoss;
import com.jheinz.tomyen.dragonscale.Dragonscales;
import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.exoskeleton.ExoskeletonItem;

/**
 * 4 Elemental Wyverns (Earth, Fire, Ice, Lightning) + 4 Elemental Wyvern Dragonscale Armor Sets
 * (Quakescale, Emberscale, Glacierscale, Stormscale).
 */
public final class Wyverns {
	private static final int SPAWN_WEIGHT = 5;

	// --- Entities ---------------------------------------------------------------------------------------------
	public static final EntityType<ElementalWyvern> EARTH_WYVERN = entity("earth_wyvern",
			EntityType.Builder.of(ElementalWyvern::new, MobCategory.MONSTER)
					.sized(1.85f, 1.9f)
					.eyeHeight(1.55f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<ElementalWyvern> FIRE_WYVERN = entity("fire_wyvern",
			EntityType.Builder.of(ElementalWyvern::new, MobCategory.MONSTER)
					.sized(1.8f, 1.85f)
					.eyeHeight(1.55f)
					.fireImmune()
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<ElementalWyvern> ICE_WYVERN = entity("ice_wyvern",
			EntityType.Builder.of(ElementalWyvern::new, MobCategory.MONSTER)
					.sized(1.8f, 1.85f)
					.eyeHeight(1.55f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<ElementalWyvern> LIGHTNING_WYVERN = entity("lightning_wyvern",
			EntityType.Builder.of(ElementalWyvern::new, MobCategory.MONSTER)
					.sized(1.75f, 1.8f)
					.eyeHeight(1.5f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<WyvernBreathProjectile> WYVERN_BREATH = entity("wyvern_breath",
			EntityType.Builder.<WyvernBreathProjectile>of(WyvernBreathProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.5f, 0.5f)
					.clientTrackingRange(8)
					.updateInterval(2));

	// --- Elemental Wyvern Scales & Repair Tags ----------------------------------------------------------------
	public static final TagKey<Item> REPAIRS_QUAKESCALE = TagKey.create(Registries.ITEM, MyMod.id("repairs_quakescale_armor"));
	public static final TagKey<Item> REPAIRS_EMBERSCALE = TagKey.create(Registries.ITEM, MyMod.id("repairs_emberscale_armor"));
	public static final TagKey<Item> REPAIRS_GLACIERSCALE = TagKey.create(Registries.ITEM, MyMod.id("repairs_glacierscale_armor"));
	public static final TagKey<Item> REPAIRS_STORMSCALE = TagKey.create(Registries.ITEM, MyMod.id("repairs_stormscale_armor"));

	public static final Item EARTH_WYVERN_SCALE = scaleItem("earth_wyvern_scale", WyvernElement.EARTH);
	public static final Item FIRE_WYVERN_SCALE = scaleItem("fire_wyvern_scale", WyvernElement.FIRE);
	public static final Item ICE_WYVERN_SCALE = scaleItem("ice_wyvern_scale", WyvernElement.ICE);
	public static final Item LIGHTNING_WYVERN_SCALE = scaleItem("lightning_wyvern_scale", WyvernElement.LIGHTNING);

	// --- Spawn Eggs -------------------------------------------------------------------------------------------
	public static final Item EARTH_WYVERN_SPAWN_EGG = item("earth_wyvern_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(EARTH_WYVERN));
	public static final Item FIRE_WYVERN_SPAWN_EGG = item("fire_wyvern_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(FIRE_WYVERN));
	public static final Item ICE_WYVERN_SPAWN_EGG = item("ice_wyvern_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(ICE_WYVERN));
	public static final Item LIGHTNING_WYVERN_SPAWN_EGG = item("lightning_wyvern_spawn_egg",
			SpawnEggItem::new, new Item.Properties().spawnEgg(LIGHTNING_WYVERN));

	// --- Armor Materials & Sets -------------------------------------------------------------------------------
	public static final ArmorMaterial QUAKESCALE_MATERIAL = new ArmorMaterial(40,
			Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 19),
			18, Dragonscales.EQUIP_SOUND, 4.0f, 0.15f, REPAIRS_QUAKESCALE,
			ResourceKey.create(EquipmentAssets.ROOT_ID, MyMod.id("quakescale")));

	public static final ArmorMaterial EMBERSCALE_MATERIAL = new ArmorMaterial(40,
			Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 19),
			18, Dragonscales.EQUIP_SOUND, 4.0f, 0.10f, REPAIRS_EMBERSCALE,
			ResourceKey.create(EquipmentAssets.ROOT_ID, MyMod.id("emberscale")));

	public static final ArmorMaterial GLACIERSCALE_MATERIAL = new ArmorMaterial(40,
			Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 19),
			18, Dragonscales.EQUIP_SOUND, 4.0f, 0.10f, REPAIRS_GLACIERSCALE,
			ResourceKey.create(EquipmentAssets.ROOT_ID, MyMod.id("glacierscale")));

	public static final ArmorMaterial STORMSCALE_MATERIAL = new ArmorMaterial(40,
			Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 19),
			18, Dragonscales.EQUIP_SOUND, 4.0f, 0.10f, REPAIRS_STORMSCALE,
			ResourceKey.create(EquipmentAssets.ROOT_ID, MyMod.id("stormscale")));

	// Quakescale (Earth)
	public static final Item QUAKESCALE_HELMET = armor("quakescale_helmet", QUAKESCALE_MATERIAL, ArmorType.HELMET, false);
	public static final Item QUAKESCALE_CHESTPLATE = armor("quakescale_chestplate", QUAKESCALE_MATERIAL, ArmorType.CHESTPLATE, true);
	public static final Item QUAKESCALE_LEGGINGS = armor("quakescale_leggings", QUAKESCALE_MATERIAL, ArmorType.LEGGINGS, false);
	public static final Item QUAKESCALE_BOOTS = armor("quakescale_boots", QUAKESCALE_MATERIAL, ArmorType.BOOTS, false);

	// Emberscale (Fire)
	public static final Item EMBERSCALE_HELMET = armor("emberscale_helmet", EMBERSCALE_MATERIAL, ArmorType.HELMET, false);
	public static final Item EMBERSCALE_CHESTPLATE = armor("emberscale_chestplate", EMBERSCALE_MATERIAL, ArmorType.CHESTPLATE, true);
	public static final Item EMBERSCALE_LEGGINGS = armor("emberscale_leggings", EMBERSCALE_MATERIAL, ArmorType.LEGGINGS, false);
	public static final Item EMBERSCALE_BOOTS = armor("emberscale_boots", EMBERSCALE_MATERIAL, ArmorType.BOOTS, false);

	// Glacierscale (Ice)
	public static final Item GLACIERSCALE_HELMET = armor("glacierscale_helmet", GLACIERSCALE_MATERIAL, ArmorType.HELMET, false);
	public static final Item GLACIERSCALE_CHESTPLATE = armor("glacierscale_chestplate", GLACIERSCALE_MATERIAL, ArmorType.CHESTPLATE, true);
	public static final Item GLACIERSCALE_LEGGINGS = armor("glacierscale_leggings", GLACIERSCALE_MATERIAL, ArmorType.LEGGINGS, false);
	public static final Item GLACIERSCALE_BOOTS = armor("glacierscale_boots", GLACIERSCALE_MATERIAL, ArmorType.BOOTS, false);

	// Stormscale (Lightning)
	public static final Item STORMSCALE_HELMET = armor("stormscale_helmet", STORMSCALE_MATERIAL, ArmorType.HELMET, false);
	public static final Item STORMSCALE_CHESTPLATE = armor("stormscale_chestplate", STORMSCALE_MATERIAL, ArmorType.CHESTPLATE, true);
	public static final Item STORMSCALE_LEGGINGS = armor("stormscale_leggings", STORMSCALE_MATERIAL, ArmorType.LEGGINGS, false);
	public static final Item STORMSCALE_BOOTS = armor("stormscale_boots", STORMSCALE_MATERIAL, ArmorType.BOOTS, false);

	public static final List<Item> ALL_ARMOR = List.of(
			QUAKESCALE_HELMET, QUAKESCALE_CHESTPLATE, QUAKESCALE_LEGGINGS, QUAKESCALE_BOOTS,
			EMBERSCALE_HELMET, EMBERSCALE_CHESTPLATE, EMBERSCALE_LEGGINGS, EMBERSCALE_BOOTS,
			GLACIERSCALE_HELMET, GLACIERSCALE_CHESTPLATE, GLACIERSCALE_LEGGINGS, GLACIERSCALE_BOOTS,
			STORMSCALE_HELMET, STORMSCALE_CHESTPLATE, STORMSCALE_LEGGINGS, STORMSCALE_BOOTS);

	private static final Map<WyvernElement, Item[]> ARMOR_BY_ELEMENT = new EnumMap<>(WyvernElement.class);

	static {
		ARMOR_BY_ELEMENT.put(WyvernElement.EARTH, new Item[] {QUAKESCALE_HELMET, QUAKESCALE_CHESTPLATE, QUAKESCALE_LEGGINGS, QUAKESCALE_BOOTS});
		ARMOR_BY_ELEMENT.put(WyvernElement.FIRE, new Item[] {EMBERSCALE_HELMET, EMBERSCALE_CHESTPLATE, EMBERSCALE_LEGGINGS, EMBERSCALE_BOOTS});
		ARMOR_BY_ELEMENT.put(WyvernElement.ICE, new Item[] {GLACIERSCALE_HELMET, GLACIERSCALE_CHESTPLATE, GLACIERSCALE_LEGGINGS, GLACIERSCALE_BOOTS});
		ARMOR_BY_ELEMENT.put(WyvernElement.LIGHTNING, new Item[] {STORMSCALE_HELMET, STORMSCALE_CHESTPLATE, STORMSCALE_LEGGINGS, STORMSCALE_BOOTS});
	}

	private Wyverns() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static Item scaleItem(String name, WyvernElement element) {
		return item(name, props -> new ScaleItem(props, element),
				new Item.Properties().rarity(Rarity.RARE).fireResistant());
	}

	private static Item armor(String name, ArmorMaterial material, ArmorType type, boolean glider) {
		Item.Properties props = new Item.Properties().humanoidArmor(material, type).fireResistant().rarity(Rarity.EPIC);
		if (glider) {
			props = props.component(DataComponents.GLIDER, Unit.INSTANCE);
		}
		return item(name, Item::new, props);
	}

	public static WyvernElement elementForType(EntityType<?> type) {
		if (type == FIRE_WYVERN) return WyvernElement.FIRE;
		if (type == ICE_WYVERN) return WyvernElement.ICE;
		if (type == LIGHTNING_WYVERN) return WyvernElement.LIGHTNING;
		return WyvernElement.EARTH;
	}

	public static @Nullable WyvernElement armorElement(Item item) {
		for (Map.Entry<WyvernElement, Item[]> entry : ARMOR_BY_ELEMENT.entrySet()) {
			for (Item piece : entry.getValue()) {
				if (piece == item) {
					return entry.getKey();
				}
			}
		}
		return null;
	}

	public static @Nullable Item pieceFor(WyvernElement element, EquipmentSlot slot) {
		Item[] pieces = ARMOR_BY_ELEMENT.get(element);
		if (pieces == null) return null;
		return switch (slot) {
			case HEAD -> pieces[0];
			case CHEST -> pieces[1];
			case LEGS -> pieces[2];
			case FEET -> pieces[3];
			default -> null;
		};
	}

	public static boolean isWyvernChestplate(ItemStack stack) {
		return stack.is(QUAKESCALE_CHESTPLATE) || stack.is(EMBERSCALE_CHESTPLATE)
				|| stack.is(GLACIERSCALE_CHESTPLATE) || stack.is(STORMSCALE_CHESTPLATE);
	}

	public static @Nullable WyvernElement helmetElement(ItemStack stack) {
		if (stack.is(QUAKESCALE_HELMET)) return WyvernElement.EARTH;
		if (stack.is(EMBERSCALE_HELMET)) return WyvernElement.FIRE;
		if (stack.is(GLACIERSCALE_HELMET)) return WyvernElement.ICE;
		if (stack.is(STORMSCALE_HELMET)) return WyvernElement.LIGHTNING;
		return null;
	}

	/** How many pieces of a specific elemental dragonscale set the entity wears (armor slots, or ExoSockets with Set-Bonus Relay). */
	public static int piecesWorn(LivingEntity entity, WyvernElement element) {
		ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
		if (chest.getItem() instanceof ExoskeletonItem) {
			return ExoSockets.hasSetSynergy(entity) ? socketedPieces(chest, element) : 0;
		}
		int count = 0;
		for (EquipmentSlot slot : ExoSockets.ARMOR_SLOTS) {
			Item expected = pieceFor(element, slot);
			if (expected != null && entity.getItemBySlot(slot).is(expected)) {
				count++;
			}
		}
		return count;
	}

	private static int socketedPieces(ItemStack suit, WyvernElement element) {
		int count = 0;
		for (ItemStack stack : ExoSockets.contents(suit)) {
			EquipmentSlot slot = ExoSockets.armorSlot(stack);
			if (slot != null) {
				Item expected = pieceFor(element, slot);
				if (expected != null && stack.is(expected)) {
					count++;
				}
			}
		}
		return count;
	}

	/** Whether an exoskeleton holds all 4 pieces of any single elemental wyvern dragonscale set (ignoring Set-Bonus Relay). */
	public static boolean hasSocketedFullSet(ItemStack suit) {
		if (!(suit.getItem() instanceof ExoskeletonItem)) {
			return false;
		}
		for (WyvernElement element : WyvernElement.values()) {
			if (socketedPieces(suit, element) == ExoSockets.ARMOR_SLOTS.size()) {
				return true;
			}
		}
		return false;
	}

	public static boolean hasFullSet(LivingEntity entity, WyvernElement element) {
		return piecesWorn(entity, element) == ExoSockets.ARMOR_SLOTS.size();
	}

	public static @Nullable WyvernElement wornFullElement(LivingEntity entity) {
		for (WyvernElement element : WyvernElement.values()) {
			if (hasFullSet(entity, element)) {
				return element;
			}
		}
		return null;
	}

	public static void initialize() {
		// Attributes
		FabricDefaultAttributeRegistry.register(EARTH_WYVERN, ElementalWyvern.createAttributes(WyvernElement.EARTH));
		FabricDefaultAttributeRegistry.register(FIRE_WYVERN, ElementalWyvern.createAttributes(WyvernElement.FIRE));
		FabricDefaultAttributeRegistry.register(ICE_WYVERN, ElementalWyvern.createAttributes(WyvernElement.ICE));
		FabricDefaultAttributeRegistry.register(LIGHTNING_WYVERN, ElementalWyvern.createAttributes(WyvernElement.LIGHTNING));

		// Spawn placements
		for (EntityType<ElementalWyvern> type : List.of(EARTH_WYVERN, FIRE_WYVERN, ICE_WYVERN, LIGHTNING_WYVERN)) {
			SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND,
					Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ElementalWyvern::checkWyvernSpawnRules);
		}

		// Biome spawns (weight 5, 1..1 group)
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.STONY_PEAKS,
						Biomes.WOODED_BADLANDS,
						Biomes.DRIPSTONE_CAVES,
						Biomes.STONY_SHORE,
						Biomes.OLD_GROWTH_PINE_TAIGA),
				MobCategory.MONSTER, EARTH_WYVERN, SPAWN_WEIGHT, 1, 1);

		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.SAVANNA_PLATEAU,
						Biomes.WINDSWEPT_SAVANNA,
						Biomes.BADLANDS,
						Biomes.ERODED_BADLANDS,
						Biomes.NETHER_WASTES,
						Biomes.BASALT_DELTAS),
				MobCategory.MONSTER, FIRE_WYVERN, SPAWN_WEIGHT, 1, 1);

		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.ICE_SPIKES,
						Biomes.FROZEN_PEAKS,
						Biomes.SNOWY_SLOPES,
						Biomes.FROZEN_OCEAN,
						Biomes.SNOWY_PLAINS),
				MobCategory.MONSTER, ICE_WYVERN, SPAWN_WEIGHT, 1, 1);

		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.JAGGED_PEAKS,
						Biomes.WINDSWEPT_HILLS,
						Biomes.WINDSWEPT_GRAVELLY_HILLS,
						Biomes.MEADOW),
				MobCategory.MONSTER, LIGHTNING_WYVERN, SPAWN_WEIGHT, 1, 1);

		// Armor effects
		WyvernArmorEffects.initialize();

		// Creative tabs
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output ->
				output.insertAfter(Dragonscales.BOOTS,
						QUAKESCALE_HELMET, QUAKESCALE_CHESTPLATE, QUAKESCALE_LEGGINGS, QUAKESCALE_BOOTS,
						EMBERSCALE_HELMET, EMBERSCALE_CHESTPLATE, EMBERSCALE_LEGGINGS, EMBERSCALE_BOOTS,
						GLACIERSCALE_HELMET, GLACIERSCALE_CHESTPLATE, GLACIERSCALE_LEGGINGS, GLACIERSCALE_BOOTS,
						STORMSCALE_HELMET, STORMSCALE_CHESTPLATE, STORMSCALE_LEGGINGS, STORMSCALE_BOOTS));

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output ->
				output.insertAfter(Dragonscales.ENDER_DRAGON_SCALE,
						EARTH_WYVERN_SCALE, FIRE_WYVERN_SCALE, ICE_WYVERN_SCALE, LIGHTNING_WYVERN_SCALE));

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output ->
				output.insertAfter(CinderDrakeBoss.ANCIENT_CINDER_DRAKE_SPAWN_EGG,
						EARTH_WYVERN_SPAWN_EGG, FIRE_WYVERN_SPAWN_EGG, ICE_WYVERN_SPAWN_EGG, LIGHTNING_WYVERN_SPAWN_EGG));
	}

	private static final class ScaleItem extends Item {
		private final WyvernElement element;

		ScaleItem(Properties properties, WyvernElement element) {
			super(properties);
			this.element = element;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
				Consumer<Component> tooltip, TooltipFlag flag) {
			tooltip.accept(Component.translatable("tooltip.tomyen." + element.scaleId()).withStyle(ChatFormatting.GRAY));
		}
	}
}
