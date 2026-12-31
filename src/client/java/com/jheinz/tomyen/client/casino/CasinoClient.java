package com.jheinz.tomyen.client.casino;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.HitResult;

import com.jheinz.tomyen.casino.CasinoChipItem;
import com.jheinz.tomyen.casino.Casinos;

/** Registers all 3D diegetic casino table renderers, physical chip-stack air-click handling, HUD, and tooltips. */
public final class CasinoClient {
	private static boolean wasUseDown;

	private CasinoClient() {
	}

	public static void initialize() {
		MenuScreens.register(Casinos.CHIP_CAGE_MENU, ChipCageScreen::new);
		BlockEntityRendererRegistry.register(Casinos.ROULETTE_ENTITY, RouletteTableRenderer::new);
		BlockEntityRendererRegistry.register(Casinos.BLACKJACK_ENTITY, BlackjackTableRenderer::new);
		BlockEntityRendererRegistry.register(Casinos.CRAPS_ENTITY, CrapsTableRenderer::new);
		BlockEntityRendererRegistry.register(Casinos.CHIP_STACK_ENTITY, ChipStackRenderer::new);
		CasinoHud.initialize();

		// Handles right-clicking tall physical 3D chip stacks whose upper portion sticks into air above the table!
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.level == null) {
				wasUseDown = false;
				return;
			}
			boolean useDown = mc.options.keyUse.isDown();
			if (useDown && !wasUseDown) {
				boolean hitIsBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
				if (!hitIsBlock) {
					CasinoLookHelper.LookTarget target = CasinoLookHelper.currentLookTarget();
					if (target != null && target.physicalDenom() >= 0) {
						ClientPlayNetworking.send(new Casinos.ChipStackClickPayload(target.masterPos(), target.physicalDenom()));
					}
				}
			}
			wasUseDown = useDown;
		});

		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Item item = stack.getItem();
			if (item instanceof CasinoChipItem chip) {
				lines.add(Component.literal("• Value: $" + chip.value() + " (" + chip.value() + " Emerald" + (chip.value() > 1 ? "s" : "") + ")")
						.withStyle(ChatFormatting.GREEN));
				lines.add(Component.literal("• R-Click table spots to bet")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• R-Click any block: Place 3D chip stack")
						.withStyle(ChatFormatting.YELLOW));
				lines.add(Component.literal("• Shift+R-Click: Deposit/place full stack")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == Casinos.CHIP_CAGE.asItem()) {
				lines.add(Component.literal("• 1:1 Emerald / Debit Card <-> Casino Chips ($1–$5,000)")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• R-Click: Open 15-slot Exchange + Debit Card Window")
						.withStyle(ChatFormatting.GREEN));
				lines.add(Component.literal("• Shift+R-Click: Quick swap (offhand Card = bank deposit)")
						.withStyle(ChatFormatting.AQUA));
			} else if (item == Casinos.ROULETTE_TABLE.asItem()) {
				lines.add(Component.literal("• 3x2 Diegetic Roulette (No GUI)")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Aim at numbers/bets to wager")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Click wheel to spin | Rail = chips")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == Casinos.BLACKJACK_TABLE.asItem()) {
				lines.add(Component.literal("• 3x2 Diegetic Blackjack (No GUI)")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Pays 3:2 on Natural Blackjack")
						.withStyle(ChatFormatting.GREEN));
				lines.add(Component.literal("• Click DEAL / HIT / STAND / 2X")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == Casinos.CRAPS_TABLE.asItem()) {
				lines.add(Component.literal("• 3x2 Full Vegas Diegetic Craps")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Pass, Buy/Lay, Small/All/Tall, Horn")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Click the 3D physics dice to throw!")
						.withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
