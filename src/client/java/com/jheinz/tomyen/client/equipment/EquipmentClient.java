package com.jheinz.tomyen.client.equipment;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.equipment.ArmorSetBonuses;
import com.jheinz.tomyen.equipment.Equipment;
import com.jheinz.tomyen.equipment.EquipmentNetworking;
import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.voidsteel.Voidsteel;

/**
 * Client integration for the 4-slot Equipment panel and 6 Armor Set Bonuses:
 * <ul>
 *   <li>Registers {@link EquipmentScreen}</li>
 *   <li>Registers the {@code Equipment} keybind (default {@code B})</li>
 *   <li>Adds a compact {@code Equip} button inside the vanilla Survival {@link InventoryScreen}</li>
 *   <li>Handles sneak+jump Phase-Blink and mid-air Fae-Wing Double-Jump triggers</li>
 *   <li>Displays dynamic Full Set Bonus (X/4) tooltips on all 6 metal armor sets</li>
 * </ul>
 */
public final class EquipmentClient {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MyMod.id("equipment"));
	public static final KeyMapping EQUIPMENT_KEY = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.tomyen.equipment", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY));

	private static boolean wasJumping;
	private static int airborneTicks;
	private static boolean doubleJumpSentThisAir;

	private EquipmentClient() {
	}

	public static void initialize() {
		MenuScreens.register(Equipment.MENU, EquipmentScreen::new);

		// Compact "Equip" button inside the vanilla Survival Inventory screen.
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof InventoryScreen) {
				int left = (scaledWidth - 176) / 2;
				int top = (scaledHeight - 166) / 2;
				Button equipBtn = Button.builder(Component.translatable("button.tomyen.equipment"),
								button -> ClientPlayNetworking.send(EquipmentNetworking.OpenEquipment.INSTANCE))
						.bounds(left + 127, top + 62, 42, 16)
						.tooltip(Tooltip.create(Component.translatable("button.tomyen.equipment.tooltip")))
						.build();
				Screens.getWidgets(screen).add(equipBtn);
			}
		});

		// Dynamic armor set bonus tooltip lines on all 6 metal armor sets.
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> appendArmorSetTooltip(stack, lines));

		ClientTickEvents.END_CLIENT_TICK.register(EquipmentClient::onClientTick);
	}

	private static void onClientTick(Minecraft client) {
		if (client.player == null || client.getConnection() == null) {
			wasJumping = false;
			airborneTicks = 0;
			doubleJumpSentThisAir = false;
			return;
		}

		boolean inWorld = client.mouseHandler != null && client.mouseHandler.isMouseGrabbed();

		// Equipment keybind (default B). If holding a GunItem, keep B free for fire-mode cycling unless remapped.
		while (EQUIPMENT_KEY.consumeClick()) {
			if (inWorld) {
				boolean holdingGunOnB = client.player.getMainHandItem().getItem() instanceof GunItem
						&& EQUIPMENT_KEY.matches(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_B, 0, 0));
				if (!holdingGunOnB) {
					ClientPlayNetworking.send(EquipmentNetworking.OpenEquipment.INSTANCE);
				}
			}
		}

		if (!inWorld || client.player.isSpectator()) {
			wasJumping = false;
			return;
		}

		boolean jumping = client.options.keyJump.isDown();
		boolean jumpEdge = jumping && !wasJumping;
		wasJumping = jumping;

		if (client.player.onGround() || client.player.isInWater() || client.player.onClimbable()) {
			airborneTicks = 0;
			doubleJumpSentThisAir = false;
		} else {
			airborneTicks++;
		}

		if (jumpEdge) {
			// Sneak + Jump -> Phase-Step Cloak / Riftwalker Mantle / full Voidsteel armor forward blink!
			if (client.player.isShiftKeyDown()
					&& (EquipmentSlots.hasPhaseCloak(client.player) || Voidsteel.SET.wearsFullSet(client.player))) {
				ClientPlayNetworking.send(EquipmentNetworking.PhaseBlink.INSTANCE);
				return;
			}

			// Mid-air Jump -> Fae-Wing Cape / Riftwalker Mantle flutter double-jump!
			if (airborneTicks >= 3 && !doubleJumpSentThisAir
					&& !client.player.isFallFlying() && !client.player.getAbilities().flying
					&& EquipmentSlots.hasFaeCape(client.player)) {
				doubleJumpSentThisAir = true;
				ClientPlayNetworking.send(EquipmentNetworking.DoubleJump.INSTANCE);
			}
		}
	}

	private static void appendArmorSetTooltip(ItemStack stack, List<Component> lines) {
		ArmorSetBonuses.ArmorSet set = ArmorSetBonuses.setOf(stack.getItem());
		if (set == null || lines.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int worn = (mc != null && mc.player != null) ? ArmorSetBonuses.piecesWorn(mc.player, set) : 0;
		boolean active = worn >= 4;

		lines.add(Component.empty());
		lines.add(Component.translatable("tooltip.tomyen.setbonus.header",
						set.bonusName(), worn)
				.withStyle(active ? ChatFormatting.GREEN : set.color()));
		lines.add(set.bonusDescription().copy().withStyle(active ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
	}
}
