package com.jheinz.tomyen.equipment;

import java.util.List;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import com.jheinz.tomyen.MyMod;

/**
 * Skyblock-style 4-slot Equipment system, all 26 wearable accessories (6 Necklaces, 9 Rings, 7 Belts/Cloaks,
 * and 4 Tinker Combos), plus all 6 full armor set bonuses ({@link ArmorSetBonuses}).
 */
public final class Equipment {
	public static final MenuType<EquipmentMenu> MENU = Registry.register(BuiltInRegistries.MENU, MyMod.id("equipment"),
			new MenuType<>(EquipmentMenu::new, FeatureFlags.VANILLA_SET));

	// --- Necklaces (6) -----------------------------------------------------------------------------------------
	public static final Item FORGEHEART_PENDANT = accessory("forgeheart_pendant", EquipmentSlotType.NECKLACE, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.forgeheart_pendant");
	public static final Item BLOODMOON_FANG = accessory("bloodmoon_fang", EquipmentSlotType.NECKLACE, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.bloodmoon_fang");
	public static final Item APOTHECARY_VIAL_CHAIN = accessory("apothecary_vial_chain", EquipmentSlotType.NECKLACE, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.apothecary_vial_chain");
	public static final Item OVERCLOCKED_CORE_LOCKET = accessory("overclocked_core_locket", EquipmentSlotType.NECKLACE, Rarity.RARE, false,
			"tooltip.tomyen.accessory.overclocked_core_locket");
	public static final Item TIDECALLER_PEARL = accessory("tidecaller_pearl", EquipmentSlotType.NECKLACE, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.tidecaller_pearl");
	public static final Item CURSED_BRASS_MEDALLION = accessory("cursed_brass_medallion", EquipmentSlotType.NECKLACE, Rarity.RARE, false,
			"tooltip.tomyen.accessory.cursed_brass_medallion");

	// --- Rings (9) ---------------------------------------------------------------------------------------------
	public static final Item HIGH_ROLLER_SIGNET = accessory("high_roller_signet", EquipmentSlotType.RING, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.high_roller_signet");
	public static final Item MINER_VEIN_RING = accessory("miner_vein_ring", EquipmentSlotType.RING, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.miner_vein_ring");
	public static final Item STATIC_COIL_RING = accessory("static_coil_ring", EquipmentSlotType.RING, Rarity.RARE, false,
			"tooltip.tomyen.accessory.static_coil_ring");
	public static final Item TAX_COLLECTOR_SIGNET = accessory("tax_collector_signet", EquipmentSlotType.RING, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.tax_collector_signet");
	public static final Item BOUNTY_HUNTER_BAND = accessory("bounty_hunter_band", EquipmentSlotType.RING, Rarity.RARE, false,
			"tooltip.tomyen.accessory.bounty_hunter_band");
	public static final Item STARLIGHT_SIGNET = accessory("starlight_signet", EquipmentSlotType.RING, Rarity.RARE, false,
			"tooltip.tomyen.accessory.starlight_signet");
	public static final Item ANGLER_LUCKY_BAND = accessory("angler_lucky_band", EquipmentSlotType.RING, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.angler_lucky_band");
	public static final Item GLASS_JAW_RING = accessory("glass_jaw_ring", EquipmentSlotType.RING, Rarity.RARE, false,
			"tooltip.tomyen.accessory.glass_jaw_ring");
	public static final Item BUNKER_RING = accessory("bunker_ring", EquipmentSlotType.RING, Rarity.RARE, false,
			"tooltip.tomyen.accessory.bunker_ring");

	// --- Belts / Cloaks (7) ------------------------------------------------------------------------------------
	public static final Item MAGNET_BELT = accessory("magnet_belt", EquipmentSlotType.BELT_CLOAK, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.magnet_belt");
	public static final Item TACTICAL_BANDOLIER = accessory("tactical_bandolier", EquipmentSlotType.BELT_CLOAK, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.tactical_bandolier");
	public static final Item GREASE_MONKEY_TOOLBELT = accessory("grease_monkey_toolbelt", EquipmentSlotType.BELT_CLOAK, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.grease_monkey_toolbelt");
	public static final Item PHASE_STEP_CLOAK = accessory("phase_step_cloak", EquipmentSlotType.BELT_CLOAK, Rarity.RARE, false,
			"tooltip.tomyen.accessory.phase_step_cloak");
	public static final Item FAE_WING_CAPE = accessory("fae_wing_cape", EquipmentSlotType.BELT_CLOAK, Rarity.RARE, false,
			"tooltip.tomyen.accessory.fae_wing_cape");
	public static final Item HAZARD_BELT = accessory("hazard_belt", EquipmentSlotType.BELT_CLOAK, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.hazard_belt");
	public static final Item SMUGGLER_SASH = accessory("smuggler_sash", EquipmentSlotType.BELT_CLOAK, Rarity.UNCOMMON, false,
			"tooltip.tomyen.accessory.smuggler_sash");

	// --- Tinker Combos (4) -------------------------------------------------------------------------------------
	public static final Item SCAVENGERS_COMBAT_RIG = accessory("scavengers_combat_rig", EquipmentSlotType.BELT_CLOAK, Rarity.EPIC, true,
			"tooltip.tomyen.accessory.scavengers_combat_rig");
	public static final Item RIFTWALKER_MANTLE = accessory("riftwalker_mantle", EquipmentSlotType.BELT_CLOAK, Rarity.EPIC, true,
			"tooltip.tomyen.accessory.riftwalker_mantle");
	public static final Item SANGUINE_RELIQUARY = accessory("sanguine_reliquary", EquipmentSlotType.NECKLACE, Rarity.EPIC, true,
			"tooltip.tomyen.accessory.sanguine_reliquary");
	public static final Item JACKPOT_PROSPECTOR_RING = accessory("jackpot_prospector_ring", EquipmentSlotType.RING, Rarity.EPIC, true,
			"tooltip.tomyen.accessory.jackpot_prospector_ring");

	public static final List<Item> ALL_ACCESSORIES = List.of(
			// Necklaces
			FORGEHEART_PENDANT, BLOODMOON_FANG, APOTHECARY_VIAL_CHAIN, OVERCLOCKED_CORE_LOCKET,
			TIDECALLER_PEARL, CURSED_BRASS_MEDALLION, SANGUINE_RELIQUARY,
			// Rings
			HIGH_ROLLER_SIGNET, MINER_VEIN_RING, STATIC_COIL_RING, TAX_COLLECTOR_SIGNET,
			BOUNTY_HUNTER_BAND, STARLIGHT_SIGNET, ANGLER_LUCKY_BAND, GLASS_JAW_RING,
			BUNKER_RING, JACKPOT_PROSPECTOR_RING,
			// Belts & Cloaks
			MAGNET_BELT, TACTICAL_BANDOLIER, GREASE_MONKEY_TOOLBELT, PHASE_STEP_CLOAK,
			FAE_WING_CAPE, HAZARD_BELT, SMUGGLER_SASH, SCAVENGERS_COMBAT_RIG, RIFTWALKER_MANTLE);

	public static final ResourceKey<CreativeModeTab> EQUIPMENT_TAB_KEY =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, MyMod.id("equipment"));

	public static final CreativeModeTab EQUIPMENT_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, EQUIPMENT_TAB_KEY,
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.tomyen.equipment"))
					.icon(() -> new ItemStack(FORGEHEART_PENDANT))
					.displayItems((parameters, output) -> {
						for (Item item : ALL_ACCESSORIES) {
							output.accept(item);
						}
					})
					.build());

	private Equipment() {
	}

	private static Item accessory(String name, EquipmentSlotType slotType, Rarity rarity, boolean combo, String... loreKeys) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		Item.Properties properties = new Item.Properties().setId(key).stacksTo(1).rarity(rarity);
		if (combo) {
			properties = properties.fireResistant();
		}
		return Registry.register(BuiltInRegistries.ITEM, key, new AccessoryItem(properties, slotType, combo, List.of(loreKeys)));
	}

	public static void initialize() {
		// Touch EquipmentSlots class to guarantee AttachmentType registration during mod init.
		if (EquipmentSlots.EQUIPMENT == null) {
			throw new IllegalStateException("Equipment attachment failed to register");
		}
		EquipmentNetworking.initialize();
		EquipmentEffects.initialize();
		ArmorSetBonuses.initialize();

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.insertAfter(Items.TOTEM_OF_UNDYING,
					FORGEHEART_PENDANT, BLOODMOON_FANG, APOTHECARY_VIAL_CHAIN, OVERCLOCKED_CORE_LOCKET,
					TIDECALLER_PEARL, CURSED_BRASS_MEDALLION, SANGUINE_RELIQUARY,
					HIGH_ROLLER_SIGNET, MINER_VEIN_RING, STATIC_COIL_RING, TAX_COLLECTOR_SIGNET,
					BOUNTY_HUNTER_BAND, STARLIGHT_SIGNET, ANGLER_LUCKY_BAND, GLASS_JAW_RING,
					BUNKER_RING, JACKPOT_PROSPECTOR_RING,
					MAGNET_BELT, TACTICAL_BANDOLIER, GREASE_MONKEY_TOOLBELT, PHASE_STEP_CLOAK,
					FAE_WING_CAPE, HAZARD_BELT, SMUGGLER_SASH, SCAVENGERS_COMBAT_RIG, RIFTWALKER_MANTLE);
		});
	}
}
