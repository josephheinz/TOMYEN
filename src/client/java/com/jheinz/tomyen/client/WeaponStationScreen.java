package com.jheinz.tomyen.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.client.scrapbench.BlueprintPanel;
import com.jheinz.tomyen.station.WeaponStationMenu;

/**
 * Four input slots, an arrow and a result slot over the player's inventory, with the blueprint panel alongside (see
 * {@link BlueprintPanel}) and a toggleable {@link WorkbenchRecipeBook} on the left.
 */
public class WeaponStationScreen extends AbstractContainerScreen<WeaponStationMenu> {
	private static final Identifier BACKGROUND = MyMod.id("textures/gui/container/weapon_station.png");
	private final WorkbenchRecipeBook recipeBook = WorkbenchRecipeBook.forWeaponStation(17, 20);

	public WeaponStationScreen(WeaponStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	protected void init() {
		super.init();
		leftPos = recipeBook.updateScreenLeftPos(width, imageWidth);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
		BlueprintPanel.extract(graphics, font, minecraft.player, leftPos, topPos, imageWidth);
		BlueprintPanel.extractLockedResult(graphics, menu, minecraft.player, WeaponStationMenu.INPUT_COUNT,
				leftPos + WeaponStationMenu.RESULT_X, topPos + WeaponStationMenu.SLOT_Y);
		recipeBook.render(graphics, font, minecraft.player, menu, leftPos, topPos, mouseX, mouseY);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (recipeBook.renderTooltip(graphics, font, minecraft.player, menu, leftPos, topPos, mouseX, mouseY)) {
			return;
		}
		super.extractTooltip(graphics, mouseX, mouseY);
		BlueprintPanel.extractTooltip(graphics, font, menu, minecraft.player, leftPos, topPos, imageWidth, WeaponStationMenu.INPUT_COUNT,
				WeaponStationMenu.RESULT_X, WeaponStationMenu.SLOT_Y, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (recipeBook.mouseClicked(event, minecraft.player, menu, leftPos, topPos,
				() -> leftPos = recipeBook.updateScreenLeftPos(width, imageWidth))) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (recipeBook.mouseScrolled(x, y, scrollY, minecraft.player, menu, leftPos, topPos)) {
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (recipeBook.keyPressed(event)) {
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (recipeBook.charTyped(event)) {
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
		return super.hasClickedOutside(mx, my, xo, yo)
				&& !BlueprintPanel.contains(mx, my, leftPos, topPos, imageWidth)
				&& !recipeBook.isInsidePanel(mx, my, leftPos, topPos);
	}
}
