package com.jheinz.tomyen.foundry;

import java.util.List;
import java.util.stream.Stream;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.bloomery.BloomSteelRecipes;
import com.jheinz.tomyen.foundry.FoundryRecipe.Cost;
import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.industry.IndustryRecipes;
import com.jheinz.tomyen.magmasteel.Magmasteel;
import com.jheinz.tomyen.mech.MechRecipes;
import com.jheinz.tomyen.meteorite.MeteoriteRecipes;
import com.jheinz.tomyen.powerarmor.PowerArmorRecipes;
import com.jheinz.tomyen.soul.SoulSteel;
import com.jheinz.tomyen.tungsten.TungstenRecipes;
import com.jheinz.tomyen.voidsteel.Voidsteel;

/** Everything the Foundry smelts. Built from code, so client and server always agree. */
public final class FoundryRecipes {
	/** Temperature needed to reduce Sand + Carbon into early-game Crude Silicon (reachable with Crude Oil Bucket). */
	public static final int CRUDE_SILICON_TEMPERATURE = 900;
	/** Temperature to refine Crude Silicon with Quartz into high-purity Silicon at double yield. */
	public static final int REFINE_SILICON_TEMPERATURE = 1000;

	public static final List<FoundryRecipe> ALL = Stream.of(
			List.of(
					// Early-game Crude Silicon from Sand + Coal/Charcoal (900°C — no Nether Quartz required).
					recipe(ModItems.CRUDE_SILICON, 1, 200, cost(Items.SAND, 2), cost(Items.COAL, 1))
							.withMinTemperature(CRUDE_SILICON_TEMPERATURE),
					recipe(ModItems.CRUDE_SILICON, 1, 200, cost(Items.SAND, 2), cost(Items.CHARCOAL, 1))
							.withMinTemperature(CRUDE_SILICON_TEMPERATURE),
					// Refine Crude Silicon with Quartz for high-purity Silicon at superior 2x yield.
					recipe(ModItems.SILICON, 2, 120, cost(ModItems.CRUDE_SILICON, 1), cost(Items.QUARTZ, 1))
							.withMinTemperature(REFINE_SILICON_TEMPERATURE),
					// Silica from quartz, fluxed with sand.
					recipe(ModItems.SILICON, 1, 200, cost(Items.QUARTZ, 1), cost(Items.SAND, 1)),
					// A Neuralink fused with a bank of extra chips: five sockets, and its modules stay installed.
					new FoundryRecipe(ModItems.NEURALINK_MK2, 1, 400, List.of(cost(ModItems.NEURALINK, 1), cost(ModItems.COMPUTER_CHIP, 6)),
							ModItems.NEURALINK)),
			// Power armor upgrades and fusion core recharging.
			PowerArmorRecipes.foundry(),
			// Steel, aluminium, duralumin and shale oil for the oil industry.
			IndustryRecipes.foundry(),
			// Tungsten and its carbide.
			TungstenRecipes.foundry(),
			// Meteoric iron and Star Steel.
			MeteoriteRecipes.foundry(),
			// The Bulwark Walker's torso and power plant.
			MechRecipes.foundry(),
			// Magmasteel (iron and a magma block) and soul steel (steel and Soul Charges).
			// Magmasteel (iron and a magma block), soul steel (steel and Soul Charges), froststeel (iron quenched with
			// blue ice, kept cool) and voidsteel (steel and Void Flux).
			Magmasteel.foundry(),
			SoulSteel.foundry(),
			Froststeel.foundry(),
			Voidsteel.foundry(),
			// Bloom steel refined into real steel.
			BloomSteelRecipes.foundry()).flatMap(List::stream).toList();

	private FoundryRecipes() {
	}

	public static FoundryRecipe find(Container inputs) {
		for (FoundryRecipe recipe : ALL) {
			if (recipe.matches(inputs)) {
				return recipe;
			}
		}
		return null;
	}

	/** Whether any recipe uses this item, so shift-clicking it goes to the inputs. */
	public static boolean isIngredient(ItemStack stack) {
		return ALL.stream().anyMatch(recipe -> recipe.costs().stream().anyMatch(cost -> stack.is(cost.item())));
	}

	private static FoundryRecipe recipe(Item result, int count, int cookTicks, Cost... costs) {
		return new FoundryRecipe(result, count, cookTicks, List.of(costs));
	}

	private static Cost cost(Item item, int count) {
		return new Cost(item, count);
	}
}
