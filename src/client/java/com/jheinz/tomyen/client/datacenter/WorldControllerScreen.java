package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.TransmutationCosts;
import com.jheinz.tomyen.datacenter.WorldControllerBlockEntity;
import com.jheinz.tomyen.datacenter.WorldControllerMenu;

/** Clean 4-switch World & Base Overclock Controller console screen. */
public class WorldControllerScreen extends AbstractContainerScreen<WorldControllerMenu> {
	private Button suppressBtn;
	private Button accelBtn;
	private Button weatherBtn;
	private Button timeBtn;

	public WorldControllerScreen(WorldControllerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 256, 152);
	}

	@Override
	protected void init() {
		super.init();
		int x = leftPos + 12;
		int w = imageWidth - 24;
		suppressBtn = addRenderableWidget(Button.builder(Component.literal("Mob Suppression"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorldControllerMenu.BTN_SUPPRESS))
				.bounds(x, topPos + 42, w, 20).build());
		accelBtn = addRenderableWidget(Button.builder(Component.literal("Base Tick Accelerator"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorldControllerMenu.BTN_ACCEL))
				.bounds(x, topPos + 67, w, 20).build());
		weatherBtn = addRenderableWidget(Button.builder(Component.literal("Weather Lock"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorldControllerMenu.BTN_WEATHER))
				.bounds(x, topPos + 92, w, 20).build());
		timeBtn = addRenderableWidget(Button.builder(Component.literal("Time Lock"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorldControllerMenu.BTN_TIME))
				.bounds(x, topPos + 117, w, 20).build());
		refreshLabels();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshLabels();
	}

	private void refreshLabels() {
		int flops = menu.flops();
		int tier = menu.aiTier();
		if (suppressBtn != null) {
			int r = WorldControllerBlockEntity.suppressionRadius(flops, tier);
			suppressBtn.setMessage(Component.literal("Mob Suppression Field: "
					+ (menu.suppressMobs() ? "ON (" + r + "m radius)" : "OFF")));
		}
		if (accelBtn != null) {
			int mult = WorldControllerBlockEntity.accelMultiplier(flops, tier);
			accelBtn.setMessage(Component.literal("Base Tick Overclock: "
					+ (menu.accelerateTicks() ? "ON (" + mult + "x Crops/Furnaces)" : "OFF")));
		}
		if (weatherBtn != null) {
			String w = switch (menu.weatherMode()) {
				case 1 -> "LOCK CLEAR";
				case 2 -> "LOCK RAIN";
				case 3 -> "LOCK THUNDER";
				default -> "FREE";
			};
			weatherBtn.setMessage(Component.literal("Weather Control (T2 / 1k FLOPS): " + w));
		}
		if (timeBtn != null) {
			String t = switch (menu.timeMode()) {
				case 1 -> "LOCK NOON";
				case 2 -> "LOCK MIDNIGHT";
				default -> "FREE";
			};
			timeBtn.setMessage(Component.literal("Solar Time Control (T3 / 2.5k FLOPS): " + t));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;
		boolean online = menu.flops() >= 200;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0D141C);
		graphics.outline(x, y, imageWidth, imageHeight, online ? 0xFF38E8FF : 0xFF556677);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 19, 0xFF142230);

		graphics.text(font, title, x + 8, y + 6, 0xFF38E8FF, true);
		String status = online ? "FIELD ACTIVE" : "NEED 200+ FLOPS";
		graphics.text(font, Component.literal(status), x + imageWidth - font.width(status) - 8, y + 6,
				online ? 0xFF4CFF88 : 0xFFFF5555, true);

		String stats = String.format(Locale.ROOT, "Cluster: %s  |  AI Model: Tier %d",
				TransmutationCosts.formatFlops(menu.flops()), menu.aiTier());
		graphics.text(font, Component.literal(font.plainSubstrByWidth(stats, imageWidth - 24)), x + 12, y + 26, 0xFFD0E8F2, false);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
