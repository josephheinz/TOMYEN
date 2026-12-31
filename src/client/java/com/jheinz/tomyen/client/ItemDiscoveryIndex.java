package com.jheinz.tomyen.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.attachment.AttachmentItem;
import com.jheinz.tomyen.bloomery.Bloomery;
import com.jheinz.tomyen.fishing.BaitItem;
import com.jheinz.tomyen.fishing.RodItem;
import com.jheinz.tomyen.fishing.RodPartItem;
import com.jheinz.tomyen.foundry.FoundryRecipe;
import com.jheinz.tomyen.foundry.FoundryRecipes;
import com.jheinz.tomyen.herbalism.KettleBlock;
import com.jheinz.tomyen.industry.Industry;
import com.jheinz.tomyen.industry.RefineryRecipe;
import com.jheinz.tomyen.industry.RefineryRecipes;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.scrapbench.BenchRecipe;
import com.jheinz.tomyen.scrapbench.BenchRecipes;
import com.jheinz.tomyen.scrapbench.SalvageRecipe;
import com.jheinz.tomyen.scrapbench.SalvageRecipes;
import com.jheinz.tomyen.starforge.Infusion;
import com.jheinz.tomyen.station.StationRecipe;
import com.jheinz.tomyen.station.StationRecipes;
import com.jheinz.tomyen.uranium.Uranium;

/**
 * Lazily indexes TOMYEN's custom-station recipe registries so item tooltips can show an accurate,
 * zero-maintenance "Used in:" / "Made in:" station summary without needing a quest book.
 */
public final class ItemDiscoveryIndex {
	private static Map<Item, List<String>> usedIn;
	private static Map<Item, List<String>> madeIn;

	private ItemDiscoveryIndex() {
	}

	/** Custom TOMYEN stations where this item is consumed as an ingredient, fuel, catalyst, or salvage input. */
	public static List<String> usedIn(Item item) {
		ensureBuilt();
		List<String> base = usedIn.get(item);
		List<String> dynamic = dynamicUsedIn(item);
		if (dynamic.isEmpty()) {
			return base == null ? List.of() : base;
		}
		LinkedHashSet<String> merged = new LinkedHashSet<>();
		if (base != null) {
			merged.addAll(base);
		}
		merged.addAll(dynamic);
		return List.copyOf(merged);
	}

	/** Custom TOMYEN stations that produce this item as a result, output, or byproduct. */
	public static List<String> madeIn(Item item) {
		ensureBuilt();
		List<String> stations = madeIn.get(item);
		return stations == null ? List.of() : stations;
	}

	private static List<String> dynamicUsedIn(Item item) {
		List<String> extra = new ArrayList<>(2);
		if (item instanceof AttachmentItem) {
			extra.add("Weapon Station");
		}
		if (item instanceof RodItem || item instanceof RodPartItem || item instanceof BaitItem) {
			extra.add("Tackle Bench");
		}
		return extra;
	}

	private static void ensureBuilt() {
		if (usedIn != null) {
			return;
		}
		Map<Item, Set<String>> uses = new HashMap<>();
		Map<Item, Set<String>> sources = new HashMap<>();

		// 1. Oil Shale Cauldron
		add(uses, Industry.SHALE_CHUNK, "Oil Shale Cauldron");
		add(uses, Industry.EMPTY_CANISTER, "Oil Shale Cauldron");
		add(uses, Items.BUCKET, "Oil Shale Cauldron");
		add(uses, Industry.CRUDE_OIL_BUCKET, "Oil Shale Cauldron");
		add(sources, Industry.CRUDE_OIL_BUCKET, "Oil Shale Cauldron");
		add(sources, Industry.CRUDE_OIL_CANISTER, "Oil Shale Cauldron");

		// 2. Bloomery
		add(uses, Items.RAW_IRON, "Bloomery");
		add(uses, Items.IRON_ORE, "Bloomery");
		add(uses, Items.DEEPSLATE_IRON_ORE, "Bloomery");
		add(uses, Items.CHARCOAL, "Bloomery");
		add(uses, Items.COAL, "Bloomery");
		add(uses, Bloomery.BLOOM, "Bloomery / Anvil");
		add(sources, Bloomery.BLOOM, "Bloomery");
		add(sources, Bloomery.SET.ingot, "Bloomery");

		// 3. Foundry
		for (FoundryRecipe recipe : FoundryRecipes.ALL) {
			for (FoundryRecipe.Cost cost : recipe.costs()) {
				add(uses, cost.item(), "Foundry");
			}
			add(sources, recipe.resultItem(), "Foundry");
		}
		add(uses, Items.LAVA_BUCKET, "Foundry");
		add(uses, Industry.CRUDE_OIL_BUCKET, "Foundry");

		// 4. Metal Press
		add(uses, Industry.STEEL_INGOT, "Metal Press");
		add(uses, Industry.DURALUMIN_INGOT, "Metal Press");
		add(sources, Industry.STEEL_PLATE, "Metal Press");
		add(sources, Industry.DURALUMIN_SHEET, "Metal Press");

		// 5. Refinery
		for (RefineryRecipe recipe : RefineryRecipes.ALL) {
			for (RefineryRecipe.Cost cost : recipe.costs()) {
				add(uses, cost.item(), "Refinery");
			}
			add(sources, recipe.resultItem(), "Refinery");
			for (RefineryRecipe.Output byp : recipe.byproducts()) {
				add(sources, byp.item(), "Refinery");
			}
		}
		add(uses, Items.COAL, "Refinery");
		add(uses, Items.CHARCOAL, "Refinery");
		add(uses, Items.COAL_BLOCK, "Refinery");
		add(uses, Items.LAVA_BUCKET, "Refinery");
		add(uses, Industry.CRUDE_OIL_BUCKET, "Refinery");
		add(uses, Industry.TAR, "Refinery");

		// 6. Scrap Bench (Assembly & Salvage)
		for (BenchRecipe recipe : BenchRecipes.ALL) {
			for (BenchRecipe.Cost cost : recipe.costs()) {
				if (cost.item() != null) {
					add(uses, cost.item(), "Scrap Bench");
				}
			}
			add(sources, recipe.resultItem(), "Scrap Bench");
		}
		for (SalvageRecipe salvage : SalvageRecipes.ALL) {
			add(uses, salvage.input(), "Scrap Bench");
			for (SalvageRecipe.Output out : salvage.outputs()) {
				add(sources, out.item(), "Scrap Bench");
			}
		}

		// 7. Weapon Station
		for (StationRecipe recipe : StationRecipes.ALL) {
			for (StationRecipe.Cost cost : recipe.costs()) {
				add(uses, cost.item(), "Weapon Station");
			}
			add(sources, recipe.resultItem(), "Weapon Station");
		}

		// 8. Centrifuge
		add(uses, Uranium.RAW_URANIUM, "Centrifuge");
		add(sources, Uranium.ENRICHED_URANIUM, "Centrifuge");
		add(sources, Uranium.DEPLETED_URANIUM, "Centrifuge");

		// 9. Star Forge
		for (Infusion infusion : Infusion.values()) {
			for (Item catalyst : infusion.catalysts()) {
				add(uses, catalyst, "Star Forge");
			}
		}
		add(uses, Meteorites.STAR_CRYSTAL_SHARD, "Star Forge");

		// 10. Herbalism Kettle
		for (Map.Entry<Item, Item> brew : KettleBlock.brews().entrySet()) {
			add(uses, brew.getKey(), "Kettle");
			add(sources, brew.getValue(), "Kettle");
		}

		usedIn = freeze(uses);
		madeIn = freeze(sources);
	}

	private static void add(Map<Item, Set<String>> map, Item item, String station) {
		if (item != null && item != Items.AIR) {
			map.computeIfAbsent(item, k -> new LinkedHashSet<>()).add(station);
		}
	}

	private static Map<Item, List<String>> freeze(Map<Item, Set<String>> map) {
		Map<Item, List<String>> out = new HashMap<>(map.size());
		for (Map.Entry<Item, Set<String>> entry : map.entrySet()) {
			out.put(entry.getKey(), List.copyOf(entry.getValue()));
		}
		return out;
	}
}
