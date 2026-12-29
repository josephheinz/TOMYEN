package com.jheinz.tomyen.datacenter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The Dead Internet economy: generates hilarious AI Slop items and tracks how saturated villagers are with each
 * model tier. Flooding villagers with Tier-1 slop tanks the payout until you upgrade your cluster to a smarter tier.
 */
public final class SlopEconomy {
	private static final Map<UUID, Integer> SOLD_PER_VILLAGER = new HashMap<>();
	private static final Map<Integer, Integer> GLOBAL_SATURATION = new HashMap<>();

	private static final String[] TITLES = {
			"10 Synergy Hacks for Dirt",
			"As an AI Language Model",
			"Why Creepers Disrupt SaaS",
			"Delve Into the Wheat Tapestry",
			"Quantum Cobblestone Whitepaper",
			"Top 7 Ways to Optimize Air",
			"Next-Gen Emerald Growth Hacks",
			"Shrimp With a Gun: ROI Case"
	};

	private static final String[] SNIPPETS = {
			"In today's fast-paced blocky landscape, it is important to delve into the rich tapestry of cobblestone synergy.",
			"Certainly! Here are 5 actionable bullet points about dirt: 1. It is brown. 2. It is a cube. 3. Leverage AI.",
			"Disclaimer: As an AI model running at 94C, I cannot legally advise whether eating iron boots is optimal.",
			"Key takeaway: By replacing 100% of villagers with kiosks, Q4 emerald velocity increases by 420.69%.",
			"Picture of a horse with seven legs and a very confident smile. Caption: 'Optimal Equine Paradigm.'",
			"Subscribe to our daily AI newsletter for more hallucinated crafting recipes straight to your furnace!"
	};

	private SlopEconomy() {
	}

	public static void clear() {
		SOLD_PER_VILLAGER.clear();
		GLOBAL_SATURATION.clear();
	}

	public static ItemStack createSlopItem(int modelTier, RandomSource random) {
		int roll = random.nextInt(10);
		if (roll < 5) {
			ItemStack book = new ItemStack(DataCenters.AI_SLOP_BOOK);
			book.set(DataCenters.SLOP_TIER, modelTier);
			String title = TITLES[random.nextInt(TITLES.length)];
			String page1 = SNIPPETS[random.nextInt(SNIPPETS.length)] + "\n\n" + SNIPPETS[random.nextInt(SNIPPETS.length)];
			book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
					Filterable.passThrough(title),
					"Tier-" + modelTier + " Slop Engine",
					0,
					List.of(Filterable.passThrough(Component.literal(page1))),
					true));
			book.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(ChatFormatting.YELLOW));
			return book;
		} else if (roll < 8) {
			ItemStack newsletter = new ItemStack(DataCenters.SPAM_NEWSLETTER);
			newsletter.set(DataCenters.SLOP_TIER, modelTier);
			return newsletter;
		} else {
			ItemStack painting = new ItemStack(DataCenters.SIX_FINGERED_PAINTING);
			painting.set(DataCenters.SLOP_TIER, modelTier);
			return painting;
		}
	}

	public static boolean isSlop(ItemStack stack) {
		return stack.is(DataCenters.AI_SLOP_BOOK)
				|| stack.is(DataCenters.SIX_FINGERED_PAINTING)
				|| stack.is(DataCenters.SPAM_NEWSLETTER);
	}

	/** Sells one held AI slop item to a villager, applying Dead Internet market saturation. */
	public static InteractionResult sellToVillager(ServerPlayer player, Villager villager, ItemStack stack) {
		int tier = Math.max(1, stack.getOrDefault(DataCenters.SLOP_TIER, 1));
		int globalSold = GLOBAL_SATURATION.getOrDefault(tier, 0);
		int villagerSold = SOLD_PER_VILLAGER.getOrDefault(villager.getUUID(), 0);

		int basePayout = 1 + tier * 2 + (stack.is(DataCenters.SIX_FINGERED_PAINTING) ? 2 : 0);
		int saturationPenalty = (globalSold / 6) + (villagerSold / 3);
		int payout = Math.max(0, basePayout - saturationPenalty);

		if (payout <= 0) {
			villager.level().playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0f, 1.0f);
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.slop_saturated", tier)
					.withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}

		stack.shrink(1);
		GLOBAL_SATURATION.put(tier, globalSold + 1);
		SOLD_PER_VILLAGER.put(villager.getUUID(), villagerSold + 1);

		ItemStack reward = new ItemStack(Items.EMERALD, payout);
		DataCenters.giveOrDrop(player, reward);
		villager.level().playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.1f);
		player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.slop_sold", payout, tier)
				.withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}
}
