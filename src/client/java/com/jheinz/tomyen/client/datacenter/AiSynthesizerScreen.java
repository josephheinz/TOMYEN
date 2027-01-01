package com.jheinz.tomyen.client.datacenter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.AiSynthesizerMenu;

/** Dark purple-cyan UI for the AI Synthesizer, showing live Hallucination vs AI-Engineered synthesis mode. */
public class AiSynthesizerScreen extends AbstractContainerScreen<AiSynthesizerMenu> {
	public AiSynthesizerScreen(AiSynthesizerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 166);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;
		boolean hallucinating = menu.isHallucinating() || menu.modelTier() <= 2;

		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF171222);
		graphics.outline(x, y, imageWidth, imageHeight, hallucinating ? 0xFFFF55AA : 0xFF45E8FF);
		graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 16, 0xFF231A33);

		drawSlot(graphics, x + AiSynthesizerMenu.INPUT_A_X, y + AiSynthesizerMenu.INPUT_Y, 0xFFAA66FF);
		drawSlot(graphics, x + AiSynthesizerMenu.INPUT_B_X, y + AiSynthesizerMenu.INPUT_Y, 0xFFAA66FF);
		drawSlot(graphics, x + AiSynthesizerMenu.OUTPUT_X, y + AiSynthesizerMenu.OUTPUT_Y, 0xFF45E8FF);

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(graphics, x + 8 + col * 18, y + 84 + row * 18, 0xFF3E3554);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlot(graphics, x + 8 + col * 18, y + 142, 0xFF3E3554);
		}

		// Progress bar
		int px = x + 84;
		int py = y + 40;
		graphics.fill(px, py, px + 34, py + 6, 0xFF2A203A);
		int fill = (menu.progress() * 34) / 100;
		graphics.fill(px, py, px + fill, py + 6, hallucinating ? 0xFFFF55AA : 0xFF45E8FF);

		graphics.text(font, title, x + 8, y + 5, 0xFFDAB8FF, true);
		String mode = menu.modelTier() == 0 ? "CLUSTER OFFLINE"
				: hallucinating ? "HALLUCINATING (Scuffed)" : "AI-ENGINEERED (Tier " + menu.modelTier() + ")";
		int color = menu.modelTier() == 0 ? 0xFF999999 : hallucinating ? 0xFFFF66AA : 0xFF55FFAA;
		graphics.text(font, Component.literal(font.plainSubstrByWidth(mode, imageWidth - 16)), x + 8, y + 64, color, false);
	}

	private static void drawSlot(GuiGraphicsExtractor g, int sx, int sy, int border) {
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF0E0B14);
		g.outline(sx - 1, sy - 1, 18, 18, border);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}
}
