package com.jheinz.tomyen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.ToIntBiFunction;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import com.jheinz.tomyen.attachment.AttachmentItem;

/**
 * Creative tabs for every category of TOMYEN items, alongside the full {@link #MY_MOD_TAB} ("TOMYEN: All Items")
 * tab and the dedicated {@code Industry}, {@code Data Centers & AI}, and {@code Casino} tabs.
 *
 * <p>Each category tab scans {@link BuiltInRegistries#ITEM} lazily so newly added items automatically land in their
 * category tab without circular static-initialization dependencies. Items also keep their vanilla tab placements.
 */
public final class ModCreativeTabs {
	public static final ResourceKey<CreativeModeTab> MY_MOD_TAB_KEY = key("my_mod");
	public static final ResourceKey<CreativeModeTab> FIREARMS_TAB_KEY = key("firearms");
	public static final ResourceKey<CreativeModeTab> MELEE_METALS_TAB_KEY = key("melee_metals");
	public static final ResourceKey<CreativeModeTab> CYBERNETICS_TAB_KEY = key("cybernetics");
	public static final ResourceKey<CreativeModeTab> VEHICLES_TAB_KEY = key("vehicles");
	public static final ResourceKey<CreativeModeTab> ECONOMY_TAB_KEY = key("economy");
	public static final ResourceKey<CreativeModeTab> FISHING_TAB_KEY = key("fishing");
	public static final ResourceKey<CreativeModeTab> SURVIVAL_TAB_KEY = key("survival");
	public static final ResourceKey<CreativeModeTab> WORLD_TAB_KEY = key("world_blocks");
	public static final ResourceKey<CreativeModeTab> SPAWN_EGGS_TAB_KEY = key("spawn_eggs");

	private static final ResourceKey<CreativeModeTab> INDUSTRY_TAB_KEY = key("industry");

	// --- Explicit ID sets for clean, unambiguous categorization ------------------------------------------------

	private static final Set<String> FISH_SPECIES = Set.of(
			"abyssal_squidling", "anglerfish", "barracuda", "bluegill", "bog_eel", "brook_trout",
			"cave_blindfish", "cometfish", "crappie", "ember_puffer", "fish_fish", "flounder",
			"ghoulfish", "glowfin_tetra", "glowing_mutant_carp", "ice_char", "largemouth_bass",
			"mackerel", "magma_eel", "mahi_mahi", "moonscale_koi", "mooshroom_minnow", "mud_catfish",
			"parrotfish", "pike", "pixie_minnow", "red_snapper", "sculk_gulper", "starlit_gar",
			"sturgeon", "swordfish", "tuna", "walleye", "yellow_perch", "giant_catfish");

	private static final Set<String> FIREARM_EXTRAS = Set.of(
			"smart_homing_bow", "backwards_bow", "molotov_cocktail", "napalm_grenade", "pipe_bomb",
			"trombone", "vacuum_kit", "wolfsbane_arrow", "weapon_station", "scrap_bench", "blueprint",
			"laser_emitter", "optic_monocle", "uranium_power_cell", "napalm_canister",
			"iron_nail", "nail_coil", "nail_strip", "flare_shell", "harpoon_spear", "tusk_harpoon",
			"crude_round", "scrap_shell", "steel_rail_slug", "tungsten_rail_slug",
			"pg7_rocket", "pg7_homing_rocket", "pg7_napalm_rocket", "homing_guidance_module",
			"bayonet", "bipod", "compensator", "shotgun_choke", "rifle_sling");

	private static final Set<String> MELEE_SPECIAL = Set.of(
			"crucifix", "holy_silver_crucifix", "moonblade", "leviathan_blade", "magnet_blade",
			"pufferblade", "seven_handled_sword", "swordfish_sword", "antler_pike", "barbel_lash",
			"nose_hair_whip", "gnome_lance", "tusk_spear", "tuskaxe", "gravedigger_shovel",
			"grave_auger", "crowbar", "slide_hammer",
			"phantasmal_chestplate", "revenant_mail", "astral_visor", "wolfhide_carrier",
			"scrap_helmet", "scrap_chestplate", "scrap_leggings", "scrap_boots",
			"moon_cheese_helmet", "moon_cheese_chestplate", "moon_cheese_leggings", "moon_cheese_boots",
			"moon_cheese_sword", "moon_cheese_pickaxe", "moon_cheese_axe", "moon_cheese_shovel", "moon_cheese_hoe",
			"lunar_cheese_grater",
			"bloom", "bloomery", "foundry", "star_forge", "starlight_lens",
			"void_flux", "frozen_heart", "soul_brazier", "soul_charge", "soul_vacuum", "soul_wisp",
			"ectoplasm", "ancient_dragon_scale", "ender_dragon_scale", "dragon_scale_fossil",
			"fossilized_dragon_bone");

	private static final Set<String> CYBERNETICS_ITEMS = Set.of(
			"neuralink", "neuralink_mk2", "exoskeleton", "exoskeleton_mk2", "exo_socket_expander",
			"servo_arm", "servo_arm_backpack",
			"servo_drone", "grapple_claw", "rocket_boots", "soda_jetpack", "fizz_charge",
			"murder_wings", "stormcrow_rig", "plate_carrier", "armor_plate_level_1",
			"armor_plate_level_2", "armor_plate_level_3", "fusion_core", "mk2_plating_kit",
			"mk3_plating_kit", "geiger_counter", "big_red_boots", "tv_helmet", "crt_television",
			"cathode_tube", "flashlight");

	private static final Set<String> VEHICLES_ITEMS = Set.of(
			"tank", "tank_shell", "apfsds_shell", "he_shell", "tungsten_apfsds_shell", "du_apfsds_shell",
			"autocannon_drum", "pig_flight_harness", "pig_wings", "rocket_engine", "hogfire_gun_mount",
			"combustion_chamber", "rocket_nozzle", "turbopump", "fuel_tank", "wing_spar", "wing_skin",
			"bathtub", "bathtub_boat", "outboard_motor", "propeller",
			"ufo_radar", "alien_reactor", "alien_alloy", "leader_core");

	private static final Set<String> INDUSTRY_EXTRAS = Set.of(
			"hand_crank_drill", "hand_drill", "steel_drill", "tungsten_carbide_drill", "star_drill", "auto_smelt_drill",
			"iron_drill_bit", "steel_drill_bit", "carbide_drill_bit", "star_drill_bit",
			"metal_detector", "dowsing_rod", "fae_dowsing_rod", "prospectors_pendulum",
			"meteorite_scanner", "lunar_almanac", "fusion_reactor",
			"rusty_scrap", "tech_scrap", "screws", "spring", "copper_coil", "computer_chip",
			"crude_silicon", "silicon", "optic_lens");

	private static final Set<String> ECONOMY_ITEMS = Set.of(
			"atm", "debit_card", "credit_card", "gold_credit_card", "platinum_credit_card",
			"ledger", "extension_form", "writ_of_absolution", "sunken_coin_pouch");

	private static final Set<String> FISHING_EXTRAS = Set.of(
			"tackle_bench", "tackle_box", "fish_finder", "chum_bucket", "stick_pole", "cork_bobber",
			"earthworms", "crickets", "leeches", "glowworm", "magma_grub", "live_minnow",
			"dough_balls", "seed_mash", "crow_fly", "old_boot", "fish_oil", "fish_fish_crate",
			"fish_fish_fish", "catfish_fillet", "cooked_catfish_fillet", "catfish_whisker",
			"raw_shrimp", "cooked_shrimp", "sturgeon_steak", "swordfish_steak", "tuna_steak",
			"oak_fish_mount", "spruce_fish_mount", "dark_oak_fish_mount", "giant_fish_mount");

	private static final Set<String> SURVIVAL_ITEMS = Set.of(
			"kettle", "mortar_and_pestle", "chamomile", "garlic", "wild_garlic", "garlic_braid",
			"garlic_bread", "roasted_garlic", "ginseng", "moonpetal", "radroot", "water_mint",
			"wolfsbane", "wolfsbane_paste", "wolfsbane_ward", "yarrow", "yarrow_poultice",
			"anti_radiation_tea", "calming_tea", "hexbreaker_tea", "moonpetal_tea", "vigor_tonic",
			"herb_stew", "bandage", "first_aid_kit", "canteen", "scavengers_satchel",
			"bear_trap", "silver_bear_trap", "tripwire_alarm", "scarecrow", "pumpkin_scarecrow",
			"scrap_scarecrow", "garden_gnome", "snow_globe",
			"banana", "banana_peel", "raw_boar", "cooked_boar", "raw_venison", "cooked_venison",
			"boar_tusk", "moose_antler", "antler_handle", "crow_feather", "crow_nest",
			"giant_booger", "nose_hair", "werewolf_pelt", "bog_muck", "hag_charm", "shade_heart");

	private static final Set<String> WORLD_ITEMS = Set.of(
			"fae_grass_block", "fae_bloom", "fae_mushroom", "fae_dust", "fae_ring_charm",
			"fairy_in_a_bottle", "ash_soil", "ashen_stone", "bone_pile", "old_headstone",
			"soul_moss", "soul_moss_carpet", "budding_star_crystal", "star_lantern");

	private static final Set<String> METAL_PREFIXES = Set.of(
			"bloom_steel_", "silver_", "holy_silver_", "fae_silver_", "raw_silver", "deepslate_silver_",
			"raw_fae_silver", "magmasteel_", "froststeel_", "glacial_froststeel_", "soul_steel_",
			"voidsteel_", "star_steel_", "meteoric_iron_", "raw_meteoric_iron", "dragonscale_");

	// --- Tab Registrations -------------------------------------------------------------------------------------

	public static final CreativeModeTab MY_MOD_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MY_MOD_TAB_KEY,
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.tomyen.my_mod"))
					.icon(() -> icon("neuralink"))
					.displayItems((parameters, output) -> BuiltInRegistries.ITEM.forEach(item -> {
						if (MyMod.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
							output.accept(item);
						}
					}))
					.build());

	public static final CreativeModeTab FIREARMS_TAB = registerFilteredTab(
			FIREARMS_TAB_KEY, "itemGroup.tomyen.firearms", "m4",
			ModCreativeTabs::isFirearmsItem, ModCreativeTabs::firearmsOrder);

	public static final CreativeModeTab MELEE_METALS_TAB = registerFilteredTab(
			MELEE_METALS_TAB_KEY, "itemGroup.tomyen.melee_metals", "star_steel_sword",
			ModCreativeTabs::isMeleeMetalsItem, ModCreativeTabs::meleeMetalsOrder);

	public static final CreativeModeTab CYBERNETICS_TAB = registerFilteredTab(
			CYBERNETICS_TAB_KEY, "itemGroup.tomyen.cybernetics", "exoskeleton",
			ModCreativeTabs::isCyberneticsItem, ModCreativeTabs::cyberneticsOrder);

	public static final CreativeModeTab VEHICLES_TAB = registerFilteredTab(
			VEHICLES_TAB_KEY, "itemGroup.tomyen.vehicles", "tank",
			ModCreativeTabs::isVehiclesItem, ModCreativeTabs::vehiclesOrder);

	public static final CreativeModeTab ECONOMY_TAB = registerFilteredTab(
			ECONOMY_TAB_KEY, "itemGroup.tomyen.economy", "atm",
			ModCreativeTabs::isEconomyItem, ModCreativeTabs::economyOrder);

	public static final CreativeModeTab FISHING_TAB = registerFilteredTab(
			FISHING_TAB_KEY, "itemGroup.tomyen.fishing", "tackle_box",
			ModCreativeTabs::isFishingItem, ModCreativeTabs::fishingOrder);

	public static final CreativeModeTab SURVIVAL_TAB = registerFilteredTab(
			SURVIVAL_TAB_KEY, "itemGroup.tomyen.survival", "kettle",
			ModCreativeTabs::isSurvivalItem, ModCreativeTabs::survivalOrder);

	public static final CreativeModeTab WORLD_TAB = registerFilteredTab(
			WORLD_TAB_KEY, "itemGroup.tomyen.world_blocks", "glimmerwood_log",
			ModCreativeTabs::isWorldItem, ModCreativeTabs::worldOrder);

	public static final CreativeModeTab SPAWN_EGGS_TAB = registerFilteredTab(
			SPAWN_EGGS_TAB_KEY, "itemGroup.tomyen.spawn_eggs", "alien_spawn_egg",
			(item, path) -> item instanceof SpawnEggItem || path.endsWith("_spawn_egg"),
			ModCreativeTabs::spawnEggsOrder);

	private ModCreativeTabs() {
	}

	public static void initialize() {
		// Augment the existing Industry tab with drills, detectors, Fusion Reactor, and industrial scrap parts.
		CreativeModeTabEvents.modifyOutputEvent(INDUSTRY_TAB_KEY).register(output -> {
			Set<Item> existing = new LinkedHashSet<>();
			for (ItemStack s : output.getDisplayStacks()) {
				existing.add(s.getItem());
			}
			for (String path : List.of(
					"hand_crank_drill", "hand_drill", "steel_drill", "tungsten_carbide_drill", "star_drill", "auto_smelt_drill",
					"iron_drill_bit", "steel_drill_bit", "carbide_drill_bit", "star_drill_bit",
					"metal_detector", "dowsing_rod", "fae_dowsing_rod", "prospectors_pendulum",
					"meteorite_scanner", "lunar_almanac", "fusion_reactor",
					"rusty_scrap", "tech_scrap", "screws", "spring", "copper_coil", "computer_chip",
					"crude_silicon", "silicon", "optic_lens")) {
				Item item = BuiltInRegistries.ITEM.getValue(MyMod.id(path));
				if (item != null && !existing.contains(item)) {
					output.accept(item);
					existing.add(item);
				}
			}
		});
	}

	// --- Classification Predicates -----------------------------------------------------------------------------

	private static boolean isFirearmsItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		if (item instanceof GunItem || item instanceof AttachmentItem || item instanceof MagazineItem) {
			return true;
		}
		if (FIREARM_EXTRAS.contains(path)) {
			return true;
		}
		return path.startsWith("bullet_")
				|| path.startsWith("shell_12g_")
				|| isGunPart(path);
	}

	private static boolean isGunPart(String path) {
		return path.endsWith("_receiver") || path.endsWith("_barrel") || path.endsWith("_barrel_cluster")
				|| path.endsWith("_slide") || path.endsWith("_frame") || path.endsWith("_action")
				|| path.endsWith("_stock") || path.endsWith("_cylinder") || path.endsWith("_lower")
				|| path.endsWith("_upper") || path.endsWith("_housing") || path.endsWith("_rails")
				|| path.endsWith("_tanks") || path.endsWith("_wand") || path.endsWith("_launch_tube")
				|| path.endsWith("_trigger_group") || path.endsWith("_feed_motor");
	}

	private static boolean isMeleeMetalsItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		// Keep fishing rods and bear traps in their own tabs.
		if (path.endsWith("_rod") || path.equals("silver_hook") || path.equals("silver_bear_trap")) {
			return false;
		}
		if (MELEE_SPECIAL.contains(path) || path.endsWith("_long_sword")) {
			return true;
		}
		for (String prefix : METAL_PREFIXES) {
			if (path.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isCyberneticsItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		if (CYBERNETICS_ITEMS.contains(path)) {
			return true;
		}
		if (path.startsWith("power_armor_") || path.startsWith("hazmat_")) {
			return true;
		}
		return path.endsWith("_module")
				&& !path.equals("homing_guidance_module")
				&& !path.equals("ram_module");
	}

	private static boolean isVehiclesItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		return VEHICLES_ITEMS.contains(path) || path.startsWith("mech_");
	}

	private static boolean isEconomyItem(Item item, String path) {
		return ECONOMY_ITEMS.contains(path);
	}

	private static boolean isFishingItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		if (FISHING_EXTRAS.contains(path) || FISH_SPECIES.contains(path)) {
			return true;
		}
		if (path.endsWith("_bucket") && FISH_SPECIES.contains(path.substring(0, path.length() - "_bucket".length()))) {
			return true;
		}
		if (path.startsWith("cooked_") && FISH_SPECIES.contains(path.substring("cooked_".length()))) {
			return true;
		}
		return (path.endsWith("_rod") && !path.equals("uranium_fuel_rod") && !path.equals("dowsing_rod") && !path.equals("fae_dowsing_rod"))
				|| path.endsWith("_reel")
				|| path.endsWith("_line")
				|| path.endsWith("_hook")
				|| path.endsWith("_lure")
				|| path.endsWith("_bait");
	}

	private static boolean isSurvivalItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		return SURVIVAL_ITEMS.contains(path);
	}

	private static boolean isWorldItem(Item item, String path) {
		if (item instanceof SpawnEggItem || path.endsWith("_spawn_egg")) {
			return false;
		}
		return WORLD_ITEMS.contains(path)
				|| path.startsWith("glimmerwood_")
				|| path.contains("grave_stone_brick")
				|| path.startsWith("meteorite_stone")
				|| path.startsWith("meteorite_brick")
				|| path.startsWith("polished_meteorite_")
				|| path.contains("star_crystal");
	}

	// --- Sub-group Sorting Within Each Tab ---------------------------------------------------------------------

	private static int firearmsOrder(Item item, String path) {
		if (item instanceof GunItem) return 0;
		if (path.contains("bow") || path.equals("molotov_cocktail") || path.equals("napalm_grenade")
				|| path.equals("pipe_bomb") || path.equals("trombone")) return 1;
		if (item instanceof AttachmentItem || path.equals("bayonet") || path.equals("bipod")
				|| path.equals("compensator") || path.equals("shotgun_choke")
				|| path.equals("homing_guidance_module") || path.equals("rifle_sling")) return 2;
		if (item instanceof MagazineItem) return 3;
		if (path.startsWith("bullet_casing_")) return 5;
		if (path.startsWith("bullet_") || path.startsWith("shell_") || path.startsWith("pg7_")
				|| path.endsWith("_slug") || path.equals("flare_shell") || path.contains("harpoon")
				|| path.equals("crude_round") || path.equals("scrap_shell") || path.contains("nail")
				|| path.equals("wolfsbane_arrow") || path.equals("uranium_power_cell")
				|| path.equals("napalm_canister") || path.equals("vacuum_kit")) return 4;
		if (path.equals("weapon_station") || path.equals("scrap_bench") || path.equals("blueprint")) return 7;
		return 6; // gun parts
	}

	private static int meleeMetalsOrder(Item item, String path) {
		if (path.endsWith("_long_sword")) return 0;
		if (path.endsWith("_pickaxe") || path.endsWith("_axe") || path.endsWith("_shovel") || path.endsWith("_hoe")) return 2;
		if (path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings")
				|| path.endsWith("_boots") || path.equals("revenant_mail") || path.equals("astral_visor")
				|| path.equals("wolfhide_carrier")) return 3;
		if (path.endsWith("_sword") || MELEE_SPECIAL.contains(path) && !path.contains("scale")
				&& !path.contains("bone") && !path.contains("soul") && !path.equals("ectoplasm")
				&& !path.equals("void_flux") && !path.equals("frozen_heart") && !path.equals("bloom")
				&& !path.equals("bloomery") && !path.equals("foundry") && !path.equals("star_forge")
				&& !path.equals("starlight_lens")) return 1;
		if (path.endsWith("_ore") || path.startsWith("raw_") || path.endsWith("_ingot")
				|| path.endsWith("_nugget") || path.endsWith("_block") || path.equals("bloom")) return 4;
		return 5; // forges & catalysts
	}

	private static int cyberneticsOrder(Item item, String path) {
		if (path.equals("exoskeleton") || path.equals("exoskeleton_mk2") || path.equals("exo_socket_expander")
				|| isExoModule(path) || path.startsWith("servo_")) return 2;
		if (path.startsWith("neuralink")) return 0;
		if (path.endsWith("_module")) return 1;
		if (path.equals("power_armor_station") || path.equals("fusion_core")
				|| path.startsWith("mk") || path.startsWith("power_armor_")) return 3;
		if (path.equals("plate_carrier") || path.startsWith("armor_plate_")) return 4;
		if (path.startsWith("hazmat_") || path.equals("geiger_counter")) return 5;
		return 6; // jetpacks, wings, boots, tv helmet, grapple
	}

	private static boolean isExoModule(String path) {
		return path.equals("feral_lining_module")
				|| path.equals("reinforced_plating_module")
				|| path.equals("servo_legs_module")
				|| path.equals("neuralink_interface_module")
				|| path.equals("set_synergy_module")
				|| path.equals("ability_conduit_module")
				|| path.equals("nutrient_injector_module")
				|| path.equals("gyro_stabilizer_module")
				|| path.equals("pneumatic_piledriver_module")
				|| path.equals("cryo_loop_module")
				|| path.equals("kinetic_slam_module")
				|| path.equals("deep_sea_scrubber_module")
				|| path.equals("auto_tinker_module")
				|| path.equals("alien_capacitor_module");
	}

	private static int vehiclesOrder(Item item, String path) {
		if (path.equals("tank") || path.endsWith("_shell")) return 0;
		if (path.equals("mech_gantry") || path.startsWith("mech_") || path.equals("autocannon_drum")) return 1;
		if (path.startsWith("pig_") || path.startsWith("rocket_") || path.startsWith("hogfire_")
				|| path.equals("combustion_chamber") || path.equals("turbopump")
				|| path.equals("fuel_tank") || path.startsWith("wing_")) return 2;
		if (path.startsWith("bathtub") || path.equals("outboard_motor") || path.equals("propeller")) return 3;
		return 4; // alien/ufo
	}

	private static int economyOrder(Item item, String path) {
		if (path.equals("atm")) return 0;
		if (path.endsWith("_card")) return 1;
		return 2;
	}

	private static int fishingOrder(Item item, String path) {
		if (path.equals("tackle_bench") || path.equals("tackle_box") || path.equals("fish_finder")
				|| path.equals("chum_bucket") || path.endsWith("_fish_mount")) return 0;
		if (path.endsWith("_rod") || path.equals("stick_pole")) return 1;
		if (path.endsWith("_reel") || path.endsWith("_line") || path.endsWith("_hook")
				|| path.endsWith("_lure") || path.equals("cork_bobber")) return 2;
		if (path.endsWith("_bait") || path.equals("earthworms") || path.equals("crickets")
				|| path.equals("leeches") || path.equals("glowworm") || path.equals("magma_grub")
				|| path.equals("live_minnow") || path.equals("dough_balls") || path.equals("seed_mash")
				|| path.equals("crow_fly")) return 3;
		if (FISH_SPECIES.contains(path) || path.equals("raw_shrimp") || path.equals("catfish_fillet")
				|| path.equals("fish_fish_fish") || path.equals("fish_fish_crate")) return 4;
		if (path.startsWith("cooked_") || path.endsWith("_steak")) return 5;
		if (path.endsWith("_bucket")) return 6;
		return 7;
	}

	private static int survivalOrder(Item item, String path) {
		if (path.equals("kettle") || path.equals("mortar_and_pestle")) return 0;
		if (path.endsWith("_tea") || path.equals("vigor_tonic") || path.equals("herb_stew")
				|| path.equals("yarrow_poultice") || path.equals("wolfsbane_paste")
				|| path.equals("wolfsbane_ward")) return 1;
		if (path.equals("chamomile") || path.contains("garlic") || path.equals("ginseng")
				|| path.equals("moonpetal") || path.equals("radroot") || path.equals("water_mint")
				|| path.equals("wolfsbane") || path.equals("yarrow")) return 2;
		if (path.equals("bandage") || path.equals("first_aid_kit") || path.equals("canteen")
				|| path.equals("scavengers_satchel") || path.contains("trap")
				|| path.equals("tripwire_alarm") || path.contains("scarecrow")
				|| path.equals("garden_gnome") || path.equals("snow_globe")) return 3;
		return 4; // foods & mob drops
	}

	private static int worldOrder(Item item, String path) {
		if (path.startsWith("fae_") || path.equals("fairy_in_a_bottle") || path.startsWith("glimmerwood_")) return 0;
		if (path.contains("grave_stone") || path.equals("ash_soil") || path.equals("ashen_stone")
				|| path.equals("bone_pile") || path.equals("old_headstone") || path.startsWith("soul_moss")) return 1;
		return 2; // meteorite & star crystal blocks
	}

	private static int spawnEggsOrder(Item item, String path) {
		if (path.endsWith("_spawn_egg")) {
			String species = path.substring(0, path.length() - "_spawn_egg".length());
			if (FISH_SPECIES.contains(species)) {
				return 1;
			}
		}
		return 0; // Mobs, bosses, NPCs, vehicles first; fish spawn eggs second
	}

	// --- Helpers -----------------------------------------------------------------------------------------------

	private static ResourceKey<CreativeModeTab> key(String path) {
		return ResourceKey.create(Registries.CREATIVE_MODE_TAB, MyMod.id(path));
	}

	private static ItemStack icon(String path) {
		Item item = BuiltInRegistries.ITEM.getValue(MyMod.id(path));
		return new ItemStack(item);
	}

	private static CreativeModeTab registerFilteredTab(
			ResourceKey<CreativeModeTab> tabKey,
			String titleKey,
			String iconPath,
			BiPredicate<Item, String> filter,
			ToIntBiFunction<Item, String> groupOrder) {
		return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tabKey,
				FabricCreativeModeTab.builder()
						.title(Component.translatable(titleKey))
						.icon(() -> icon(iconPath))
						.displayItems((parameters, output) -> {
							record Entry(Item item, String path, int order) {}
							List<Entry> matches = new ArrayList<>();
							BuiltInRegistries.ITEM.forEach(item -> {
								Identifier id = BuiltInRegistries.ITEM.getKey(item);
								if (MyMod.MOD_ID.equals(id.getNamespace()) && filter.test(item, id.getPath())) {
									matches.add(new Entry(item, id.getPath(), groupOrder.applyAsInt(item, id.getPath())));
								}
							});
							matches.sort(Comparator.comparingInt(Entry::order).thenComparing(Entry::path));
							for (Entry entry : matches) {
								output.accept(entry.item());
							}
						})
						.build());
	}
}
