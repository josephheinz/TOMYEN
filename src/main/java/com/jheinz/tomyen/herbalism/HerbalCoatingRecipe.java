package com.jheinz.tomyen.herbalism;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless custom crafting recipe: combine any Gun, Magazine, or Mining Drill with a coating herb/extract
 * (Wolfsbane / Wolfsbane Paste, Garlic / Roasted Garlic, Radroot / Anti-Radiation Tea, Moonpetal / Moonpetal Tea /
 * Moonpetal Bait) to apply or top up its {@link HerbalCoating} while keeping all existing components intact.
 */
public final class HerbalCoatingRecipe extends CustomRecipe {
	public static final HerbalCoatingRecipe INSTANCE = new HerbalCoatingRecipe();
	public static final RecipeSerializer<HerbalCoatingRecipe> SERIALIZER = new RecipeSerializer<>(
			MapCodec.unit(() -> INSTANCE),
			StreamCodec.unit(INSTANCE));

	private HerbalCoatingRecipe() {
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return findPair(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		Pair pair = findPair(input);
		if (pair == null) {
			return ItemStack.EMPTY;
		}
		ItemStack result = pair.target().copyWithCount(1);
		return HerbalCoating.apply(result, pair.kind());
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			// Return empty glass bottles when using herbal teas as coating extracts!
			if (stack.is(Herbalism.ANTI_RADIATION_TEA) || stack.is(Herbalism.MOONPETAL_TEA)) {
				remaining.set(i, new ItemStack(Items.GLASS_BOTTLE));
			}
		}
		return remaining;
	}

	@Override
	public RecipeSerializer<HerbalCoatingRecipe> getSerializer() {
		return SERIALIZER;
	}

	private record Pair(ItemStack target, HerbalCoating.Kind kind) {
	}

	private static Pair findPair(CraftingInput input) {
		ItemStack target = ItemStack.EMPTY;
		HerbalCoating.Kind kind = null;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			HerbalCoating.Kind maybeKind = HerbalCoating.ingredientKind(stack);
			if (maybeKind != null) {
				if (kind != null) {
					return null;
				}
				kind = maybeKind;
			} else if (HerbalCoating.isFirearmOrMag(stack) || HerbalCoating.isDrill(stack)) {
				if (!target.isEmpty()) {
					return null;
				}
				target = stack;
			} else {
				return null;
			}
		}
		if (target.isEmpty() || kind == null || !HerbalCoating.canCoat(target, kind)) {
			return null;
		}
		HerbalCoating existing = HerbalCoating.of(target);
		if (existing != null && existing.kind() == kind && existing.uses() >= kind.maxUses()) {
			return null;
		}
		return new Pair(target, kind);
	}
}
