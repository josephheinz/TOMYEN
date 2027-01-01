package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MyMod;

/**
 * Deterministic FLOP-second compute cost registry for the AI Transmutation Table.
 *
 * <p>Every transmutable item in {@link BuiltInRegistries#ITEM} receives a deterministic total compute cost {@code C}
 * in <b>FLOP-seconds</b> (displayed in the UI as <b>FLOP-hours</b> = {@code C / 3600}). Time scales inversely with
 * cluster compute: e.g. a mythic item costing {@code 3,000,000 FLOP·h} ({@code 10,800,000,000 FLOP·s}) takes
 * <b>3 hours</b> at {@code 1,000,000 FLOPS} and <b>6 hours</b> at {@code 500,000 FLOPS}.
 */
public final class TransmutationCosts {
	public static final long FLOP_SEC_PER_HOUR = 3600L;

	private static final Set<String> EXCLUDED_PATHS = Set.of(
			"air",
			"bedrock",
			"barrier",
			"command_block",
			"chain_command_block",
			"repeating_command_block",
			"command_block_minecart",
			"structure_block",
			"structure_void",
			"jigsaw",
			"debug_stick",
			"light",
			"spawner",
			"trial_spawner",
			"vault",
			"reinforced_deepslate",
			"end_portal_frame",
			"knowledge_book",
			"test_block",
			"test_instance_block"
	);

	private static final Map<Item, Long> ANCHOR_HOURS = new HashMap<>();
	private static final Map<String, Long> PATH_ANCHOR_HOURS = new HashMap<>();
	private static final Map<Item, Long> COST_CACHE = new HashMap<>();
	private static volatile List<Item> CACHED_CATALOG;

	static {
		// --- Common Tier (10 - 100 FLOP·h = 36,000 - 360,000 FLOP·s) ---
		anchor(10, Items.COBBLESTONE, Items.DIRT, Items.COARSE_DIRT, Items.SAND, Items.RED_SAND,
				Items.GRAVEL, Items.NETHERRACK, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, Items.STONE,
				Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, Items.CALCITE, Items.BASALT,
				Items.BLACKSTONE, Items.END_STONE, Items.CLAY_BALL, Items.SNOWBALL, Items.SNOW_BLOCK,
				Items.STICK, Items.GLASS, Items.GLASS_PANE, Items.TORCH, Items.PAPER, Items.SUGAR_CANE,
				Items.WHEAT_SEEDS, Items.BAMBOO, Items.KELP, Items.ROTTEN_FLESH);
		anchor(20, Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.JUNGLE_LOG, Items.ACACIA_LOG,
				Items.DARK_OAK_LOG, Items.MANGROVE_LOG, Items.CHERRY_LOG, Items.CRIMSON_STEM, Items.WARPED_STEM,
				Items.COAL, Items.CHARCOAL, Items.FLINT, Items.STRING, Items.FEATHER, Items.BONE, Items.BONE_MEAL,
				Items.WHEAT, Items.BREAD, Items.APPLE, Items.CARROT, Items.POTATO, Items.BAKED_POTATO,
				Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON,
				Items.CLAY, Items.BRICK, Items.BRICKS, Items.ICE, Items.ARROW, Items.LEATHER);
		anchor(40, Items.COPPER_INGOT, Items.RAW_COPPER, Items.QUARTZ, Items.LAPIS_LAZULI, Items.GLOWSTONE_DUST,
				Items.GUNPOWDER, Items.SLIME_BALL, Items.INK_SAC, Items.GLOW_INK_SAC, Items.HONEYCOMB,
				Items.PACKED_ICE, Items.MAGMA_BLOCK, Items.SOUL_SAND, Items.SOUL_SOIL, Items.BOOK);
		anchor(75, Items.RAW_IRON, Items.GLOWSTONE, Items.BLUE_ICE, Items.OBSIDIAN, Items.CRYING_OBSIDIAN,
				Items.MAGMA_CREAM, Items.SPIDER_EYE, Items.FERMENTED_SPIDER_EYE, Items.BOOKSHELF, Items.TNT);
		anchor(100, Items.IRON_INGOT, Items.IRON_NUGGET, Items.COAL_BLOCK, Items.RAW_COPPER_BLOCK,
				Items.QUARTZ_BLOCK, Items.LAPIS_BLOCK, Items.PRISMARINE_SHARD, Items.NAME_TAG, Items.SADDLE);

		// --- Uncommon Tier (500 - 5,000 FLOP·h = 1,800,000 - 18,000,000 FLOP·s) ---
		anchor(500, Items.REDSTONE, Items.AMETHYST_SHARD, Items.EXPERIENCE_BOTTLE, Items.FIRE_CHARGE,
				Items.GOLDEN_CARROT, Items.LEAD, Items.CLOCK, Items.COMPASS);
		anchor(600, Items.GOLD_INGOT, Items.RAW_GOLD, Items.CHORUS_FRUIT, Items.POPPED_CHORUS_FRUIT);
		anchor(900, Items.IRON_BLOCK, Items.ANVIL, Items.HOPPER, Items.PISTON, Items.STICKY_PISTON,
				Items.OBSERVER, Items.COMPARATOR, Items.REPEATER, Items.GOLDEN_APPLE);
		anchor(1_500, Items.PHANTOM_MEMBRANE, Items.TURTLE_SCUTE, Items.RABBIT_FOOT, Items.NAUTILUS_SHELL,
				Items.BREEZE_ROD, Items.WIND_CHARGE, Items.REDSTONE_BLOCK);
		anchor(2_000, Items.EMERALD, Items.GHAST_TEAR, Items.ECHO_SHARD, Items.DISC_FRAGMENT_5);
		anchor(3_500, Items.DIAMOND, Items.GOLD_BLOCK, Items.JUKEBOX, Items.ENCHANTING_TABLE);
		anchor(5_000, Items.ENDER_EYE, Items.END_CRYSTAL, Items.EMERALD_BLOCK, Items.RECOVERY_COMPASS,
				Items.SCULK_CATALYST, Items.CONDUIT);

		// --- Rare Tier (15,000 - 100,000 FLOP·h = 54,000,000 - 360,000,000 FLOP·s) ---
		anchor(15_000, Items.ENDER_PEARL, Items.PRISMARINE_CRYSTALS, Items.TURTLE_HELMET);
		anchor(18_000, Items.BLAZE_ROD, Items.BLAZE_POWDER, Items.DRAGON_BREATH);
		anchor(30_000, Items.DIAMOND_BLOCK, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE,
				Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
		anchor(40_000, Items.SHULKER_SHELL, Items.SHULKER_BOX, Items.WITHER_SKELETON_SKULL, Items.OMINOUS_TRIAL_KEY);
		anchor(50_000, Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
		anchor(75_000, Items.HEART_OF_THE_SEA, Items.SNIFFER_EGG);
		anchor(100_000, Items.NETHERITE_INGOT, Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE,
				Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS,
				Items.LODESTONE, Items.SPONGE, Items.WET_SPONGE);

		// --- Mythic / Endgame Tier (300,000 - 3,000,000 FLOP·h = 1.08B - 10.8B FLOP·s) ---
		anchor(500_000, Items.ENCHANTED_GOLDEN_APPLE);
		anchor(600_000, Items.TRIDENT);
		anchor(750_000, Items.TOTEM_OF_UNDYING);
		anchor(900_000, Items.NETHERITE_BLOCK);
		anchor(2_500_000, Items.HEAVY_CORE, Items.MACE, Items.BEACON);
		anchor(3_000_000, Items.NETHER_STAR, Items.ELYTRA, Items.DRAGON_EGG);

		// --- TOMYEN Modded Anchor Costs (by path under tomyen:) ---
		tomyenAnchor(750, "silicon_wafer", "tech_scrap", "aluminium_ingot", "steel_ingot", "raw_silver");
		tomyenAnchor(1_200, "silver_ingot", "holy_silver_ingot", "cpu_node", "fiber_cable", "data_linker");
		tomyenAnchor(2_500, "tungsten_ingot", "uranium_ingot", "ram_module", "overclock_switch");
		tomyenAnchor(4_000, "safety_chip", "steel_block", "silver_block", "server_rack", "liquid_chiller");
		tomyenAnchor(12_000, "fiber_power_generator", "reforge_anvil");
		tomyenAnchor(45_000, "overclocked_ballistics_chip", "auspicious_star_geode", "giants_titanium_plate", "shaded_void_prism");
		tomyenAnchor(120_000, "fabled_dragon_claw", "ancient_singularity_core", "withered_soul_relic");
		tomyenAnchor(600_000, "quantum_apex_matrix");
		tomyenAnchor(15_000, "gpu_256kb", "cluster_terminal", "storage_core");
		tomyenAnchor(20_000, "gpu_16mb", "magmasteel_ingot", "froststeel_ingot", "soul_steel_ingot");
		tomyenAnchor(30_000, "gpu_1gb", "voidsteel_ingot", "star_steel_ingot", "bloom_steel_ingot");
		tomyenAnchor(45_000, "gpu_8gb", "dragon_scale", "wyvern_scale", "cryo_tower", "auto_fabricator");
		tomyenAnchor(60_000, "encrypted_data_drive", "ai_synthesizer", "enchant_synthesizer", "orbital_scanner");
		tomyenAnchor(75_000, "gpu_blade", "neural_copilot", "world_controller");
		tomyenAnchor(100_000, "tpu_blade", "cluster_uplink", "smart_homing_bow", "auto_smelt_drill", "magnet_blade");
		tomyenAnchor(800_000, "singularity_silicon");
		tomyenAnchor(1_200_000, "quantum_cryo_core");
		tomyenAnchor(1_500_000, "alchemical_weights_drive");
		tomyenAnchor(2_000_000, "transmutation_table");
		tomyenAnchor(3_000_000, "frontier_core");
	}

	private TransmutationCosts() {
	}

	private static void anchor(long flopHours, Item... items) {
		for (Item item : items) {
			ANCHOR_HOURS.put(item, flopHours);
		}
	}

	private static void tomyenAnchor(long flopHours, String... paths) {
		for (String p : paths) {
			PATH_ANCHOR_HOURS.put(p, flopHours);
		}
	}

	/** Returns {@code false} for AIR, creative-only/operator blocks, and spawn eggs. */
	public static boolean isTransmutable(Item item) {
		if (item == null || item == Items.AIR || item instanceof SpawnEggItem) {
			return false;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		if (id == null) {
			return false;
		}
		String path = id.getPath();
		if (EXCLUDED_PATHS.contains(path)) {
			return false;
		}
		if (path.endsWith("_spawn_egg") || path.startsWith("command_block") || path.startsWith("structure_")) {
			return false;
		}
		return true;
	}

	/** Deterministic total compute cost in FLOP-seconds for {@code item}. */
	public static long costFlopSeconds(Item item) {
		if (!isTransmutable(item)) {
			return 0L;
		}
		return COST_CACHE.computeIfAbsent(item, TransmutationCosts::computeCostFlopSeconds);
	}

	/** Effective FLOP-second cost, applying the 25% Sample Scan discount when a matching sample is slotted. */
	public static long effectiveCostFlopSeconds(Item item, boolean hasMatchingSample) {
		long base = costFlopSeconds(item);
		if (base <= 0L) {
			return 0L;
		}
		return hasMatchingSample ? Math.max(1L, (base * 3L) / 4L) : base;
	}

	private static long computeCostFlopSeconds(Item item) {
		Long direct = ANCHOR_HOURS.get(item);
		if (direct != null) {
			return direct * FLOP_SEC_PER_HOUR;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		String path = id.getPath();
		if (MyMod.MOD_ID.equals(id.getNamespace())) {
			Long modded = PATH_ANCHOR_HOURS.get(path);
			if (modded != null) {
				return modded * FLOP_SEC_PER_HOUR;
			}
		}
		long hours = inferFlopHours(item, id, path);
		return Math.max(10L, hours) * FLOP_SEC_PER_HOUR;
	}

	private static long inferFlopHours(Item item, Identifier id, String path) {
		// 1. High-value Mythic / Boss / Trophy / Endgame signatures
		if (path.contains("trophy") || path.contains("frontier") || path.contains("singularity")
				|| path.contains("nether_star") || path.contains("dragon_egg") || path.contains("heavy_core")) {
			return 1_500_000L;
		}
		if (path.contains("summoner") || path.contains("boss_") || path.contains("heart_of_")
				|| path.contains("relic") || path.contains("power_armor") || path.contains("mech_")) {
			return 600_000L;
		}

		// 2. Firearms & heavy TOMYEN arsenal
		if (item instanceof GunItem) {
			Rarity rarity = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
			return switch (rarity) {
				case EPIC -> 350_000L;
				case RARE -> 75_000L;
				case UNCOMMON -> 40_000L;
				default -> 25_000L;
			};
		}

		// 3. Rare material keywords
		if (path.contains("netherite") || path.contains("ancient_debris")) {
			return path.contains("block") ? 900_000L : 85_000L;
		}
		if (path.contains("voidsteel") || path.contains("star_steel") || path.contains("dragon_scale")
				|| path.contains("wyvern") || path.contains("fusion") || path.contains("railgun")
				|| path.contains("plasma") || path.contains("laser") || path.contains("quantum")) {
			return path.contains("block") ? 300_000L : 65_000L;
		}
		if (path.contains("magmasteel") || path.contains("froststeel") || path.contains("soul_steel")
				|| path.contains("bloom_steel") || path.contains("meteor")) {
			return path.contains("block") ? 180_000L : 30_000L;
		}
		if (path.contains("diamond")) {
			return path.contains("block") ? 30_000L : 6_000L;
		}
		if (path.contains("emerald")) {
			return path.contains("block") ? 18_000L : 2_500L;
		}
		if (path.contains("uranium") || path.contains("tungsten")) {
			return path.contains("block") ? 28_000L : 3_500L;
		}
		if (path.contains("silver") || path.contains("steel") || path.contains("aluminium") || path.contains("aluminum")) {
			return path.contains("block") ? 6_000L : 900L;
		}
		if (path.contains("gold") || path.contains("golden")) {
			return path.contains("block") ? 5_000L : 700L;
		}
		if (path.contains("iron") || path.contains("copper") || path.contains("redstone")) {
			return path.contains("block") ? 900L : 150L;
		}
		if (path.contains("ammo") || path.contains("bullet") || path.contains("shell") || path.contains("magazine")
				|| path.contains("receiver") || path.contains("barrel") || path.contains("grip") || path.contains("scope")) {
			return 1_500L;
		}

		// 4. Rarity baseline
		Rarity rarity = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
		long baseByRarity = switch (rarity) {
			case EPIC -> 500_000L;
			case RARE -> 45_000L;
			case UNCOMMON -> 1_800L;
			case COMMON -> 0L;
		};
		if (baseByRarity > 0L) {
			return baseByRarity;
		}

		// 5. Common item refinement (cheap natural/building blocks vs crafted utilities)
		if (path.contains("_planks") || path.contains("_slab") || path.contains("_stairs")
				|| path.contains("_wall") || path.contains("_fence") || path.contains("_leaves")
				|| path.contains("_wool") || path.contains("_carpet") || path.contains("_terracotta")
				|| path.contains("_concrete") || path.contains("_glass") || path.contains("_stone")
				|| path.contains("dirt") || path.contains("sand") || path.contains("wood") || path.contains("log")) {
			return 15L;
		}
		if (path.contains("ore")) {
			return 600L;
		}
		if (item instanceof BlockItem) {
			return 40L;
		}
		return 80L;
	}

	/** Full sorted catalog of all transmutable items (cached lazily after registry freeze). */
	public static List<Item> catalog() {
		List<Item> list = CACHED_CATALOG;
		if (list != null) {
			return list;
		}
		List<Item> built = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (isTransmutable(item)) {
				built.add(item);
			}
		}
		built.sort(Comparator
				.comparingLong(TransmutationCosts::costFlopSeconds)
				.thenComparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
		CACHED_CATALOG = List.copyOf(built);
		return CACHED_CATALOG;
	}

	public static String tierLabel(long flopSec) {
		long hours = flopSec / FLOP_SEC_PER_HOUR;
		if (hours >= 250_000L) return "Mythic";
		if (hours >= 10_000L) return "Rare";
		if (hours >= 400L) return "Uncommon";
		return "Common";
	}

	public static int tierColor(long flopSec) {
		long hours = flopSec / FLOP_SEC_PER_HOUR;
		if (hours >= 250_000L) return 0xFFFFC947; // Alchemical Gold
		if (hours >= 10_000L) return 0xFF38E8FF;  // Arcane Cyan
		if (hours >= 400L) return 0xFF5CFF9B;     // Emerald Green
		return 0xFFC5D6E0;                        // Clean Slate
	}

	public static String formatFlopHours(long flopSec) {
		double hours = flopSec / (double) FLOP_SEC_PER_HOUR;
		if (hours >= 1_000_000.0) {
			return String.format(Locale.ROOT, "%.2fM FLOP·h", hours / 1_000_000.0);
		}
		if (hours >= 10_000.0) {
			return String.format(Locale.ROOT, "%.1fk FLOP·h", hours / 1_000.0);
		}
		if (hours >= 1_000.0) {
			return String.format(Locale.ROOT, "%.2fk FLOP·h", hours / 1_000.0);
		}
		if (hours >= 10.0) {
			return String.format(Locale.ROOT, "%.0f FLOP·h", hours);
		}
		return String.format(Locale.ROOT, "%.1f FLOP·h", hours);
	}

	public static String formatFlops(long flops) {
		if (flops >= 1_000_000_000L) {
			return String.format(Locale.ROOT, "%.2fG FLOPS", flops / 1_000_000_000.0);
		}
		if (flops >= 1_000_000L) {
			return String.format(Locale.ROOT, "%.2fM FLOPS", flops / 1_000_000.0);
		}
		if (flops >= 10_000L) {
			return String.format(Locale.ROOT, "%.1fk FLOPS", flops / 1_000.0);
		}
		return String.format(Locale.ROOT, "%,d FLOPS", flops);
	}

	public static String formatDuration(long seconds) {
		if (seconds <= 0L) {
			return "0s";
		}
		if (seconds >= 86400L) {
			long days = seconds / 86400L;
			long hrs = (seconds % 86400L) / 3600L;
			return days + "d " + hrs + "h";
		}
		if (seconds >= 3600L) {
			long hrs = seconds / 3600L;
			long mins = (seconds % 3600L) / 60L;
			return hrs + "h " + mins + "m";
		}
		if (seconds >= 60L) {
			long mins = seconds / 60L;
			long secs = seconds % 60L;
			return mins + "m " + secs + "s";
		}
		return seconds + "s";
	}
}
