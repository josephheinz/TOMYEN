package com.jheinz.tomyen.client.datacenter;

import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.jheinz.tomyen.datacenter.ClusterStats;
import com.jheinz.tomyen.datacenter.ClusterTerminalMenu;
import com.jheinz.tomyen.datacenter.DataCenterNetworking;
import com.jheinz.tomyen.datacenter.TechTree;
import com.jheinz.tomyen.datacenter.TransmutationCosts;

/**
 * Dual-tab dark-slate Data Center console:
 * <ul>
 *   <li><b>Cluster</b>: live FLOPS, AI Legacy Hardware Boost, thermal bar, active research progress, AI Tier training, Kill-Switch & AGI controls.</li>
 *   <li><b>Tech Tree</b>: interactive 5-era Computing Tech Tree graph where compute unlocks new GPUs, AI Training, and machines.</li>
 * </ul>
 */
public class ClusterTerminalScreen extends AbstractContainerScreen<ClusterTerminalMenu> {
	private static final int WIDTH = 388;
	private static final int HEIGHT = 186;

	private static final int BG = 0xFF0E151B;
	private static final int PANEL = 0xFF141E27;
	private static final int BORDER = 0xFF28B8D5;
	private static final int BORDER_ALERT = 0xFFFF3B30;
	private static final int TEXT = 0xFFE4F0F5;
	private static final int DIM = 0xFF8AA0AE;
	private static final int GREEN = 0xFF4CFF88;
	private static final int AMBER = 0xFFFFB020;
	private static final int RED = 0xFFFF4040;
	private static final int CYAN = 0xFF38E8FF;
	private static final int PURPLE = 0xFFC06BFF;

	// Tech tree grid layout (6 columns: 0..5)
	private static final int GRID_X = 10;
	private static final int GRID_Y = 28;
	private static final int NODE_W = 56;
	private static final int NODE_H = 30;
	private static final int COL_STEP = 62;
	private static final int ROW_STEP = 37;

	private int activeTab = 0; // 0 = Cluster, 1 = Tech Tree

	private Button tabClusterBtn;
	private Button tabTechBtn;
	private Button trainBtn;
	private Button bindBtn;
	private Button killBtn;
	private Button agiBtn;
	private Button creativeUnlockBtn;

	public ClusterTerminalScreen(ClusterTerminalMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		tabClusterBtn = addRenderableWidget(Button.builder(Component.literal("Cluster"), b -> switchTab(0))
				.bounds(leftPos + 118, topPos + 3, 56, 15).build());
		tabTechBtn = addRenderableWidget(Button.builder(Component.literal("Tech Tree"), b -> switchTab(1))
				.bounds(leftPos + 178, topPos + 3, 66, 15).build());

		int x = leftPos + 10;
		int y = topPos + HEIGHT - 44;
		trainBtn = addRenderableWidget(Button.builder(Component.translatable("container.tomyen.cluster_terminal.train"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ClusterTerminalMenu.BTN_TRAIN))
				.bounds(x, y, 180, 17).build());
		bindBtn = addRenderableWidget(Button.builder(Component.translatable("container.tomyen.cluster_terminal.bind"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ClusterTerminalMenu.BTN_LINK_PRIMARY))
				.bounds(x + 188, y, 180, 17).build());
		killBtn = addRenderableWidget(Button.builder(Component.translatable("container.tomyen.cluster_terminal.kill"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ClusterTerminalMenu.BTN_KILL_SWITCH))
				.bounds(x, y + 20, 180, 17).build());
		agiBtn = addRenderableWidget(Button.builder(Component.translatable("container.tomyen.cluster_terminal.unleash"),
						b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ClusterTerminalMenu.BTN_UNLEASH_AGI))
				.bounds(x + 188, y + 20, 180, 17).build());

		creativeUnlockBtn = addRenderableWidget(Button.builder(Component.literal("Unlock All"),
						b -> ClientPlayNetworking.send(new DataCenterNetworking.SelectResearch(DataCenterNetworking.CREATIVE_UNLOCK_ALL)))
				.bounds(leftPos + WIDTH - 74, topPos + HEIGHT - 22, 64, 15).build());

		refreshButtons();
	}

	private void switchTab(int tab) {
		this.activeTab = tab;
		refreshButtons();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshButtons();
	}

	private void refreshButtons() {
		boolean clusterTab = activeTab == 0;
		if (tabClusterBtn != null) tabClusterBtn.active = !clusterTab;
		if (tabTechBtn != null) tabTechBtn.active = clusterTab;

		boolean aiUnlocked = TechTreeClientCache.isAiTrainingUnlocked();
		if (trainBtn != null) {
			trainBtn.visible = clusterTab;
			trainBtn.active = aiUnlocked && menu.isOnline()
					&& menu.modelTier() < ClusterStats.MAX_MODEL_TIER
					&& menu.flops() >= ClusterStats.flopsForNextTier(menu.modelTier());
		}
		if (bindBtn != null) bindBtn.visible = clusterTab;
		if (killBtn != null) killBtn.visible = clusterTab;
		if (agiBtn != null) {
			agiBtn.visible = clusterTab;
			agiBtn.active = menu.isOnline() && menu.modelTier() >= ClusterStats.MAX_MODEL_TIER;
		}
		if (creativeUnlockBtn != null) {
			boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
			boolean incomplete = TechTreeClientCache.unlockedMask() != TechTree.allUnlockedMask();
			creativeUnlockBtn.visible = !clusterTab && creative && incomplete;
		}
	}

	private int nodeX(TechTree.Node node) {
		return leftPos + GRID_X + node.col() * COL_STEP;
	}

	private int nodeY(TechTree.Node node) {
		return topPos + GRID_Y + node.row() * ROW_STEP;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (activeTab == 1 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			int mask = TechTreeClientCache.unlockedMask();
			int aiTier = Math.max(menu.modelTier(), TechTreeClientCache.highestAiTier());
			for (TechTree.Node node : TechTree.NODES) {
				int nx = nodeX(node);
				int ny = nodeY(node);
				if (event.x() >= nx && event.x() <= nx + NODE_W && event.y() >= ny && event.y() <= ny + NODE_H) {
					if (TechTree.canResearch(mask, node, aiTier)) {
						ClientPlayNetworking.send(new DataCenterNetworking.SelectResearch(node.index()));
						return true;
					}
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x0 = leftPos;
		int y0 = topPos;
		boolean alert = menu.heat() >= ClusterStats.OVERHEAT_TEMP || menu.isRogueAlert();

		graphics.fill(x0, y0, x0 + imageWidth, y0 + imageHeight, BG);
		graphics.outline(x0, y0, imageWidth, imageHeight, alert ? BORDER_ALERT : BORDER);
		graphics.fill(x0 + 1, y0 + 1, x0 + imageWidth - 1, y0 + 21, 0xFF15222C);

		graphics.text(font, title, x0 + 8, y0 + 7, CYAN, true);
		String status = !menu.isOnline() ? "OFFLINE"
				: menu.heat() >= ClusterStats.MELTDOWN_TEMP ? "MELTDOWN!"
				: menu.heat() >= ClusterStats.OVERHEAT_TEMP ? "HALLUCINATING"
				: menu.isSuperconducting() ? "SUPERCONDUCTING"
				: menu.isOverclocked() ? "OVERCLOCKED" : "NOMINAL";
		int statusColor = !menu.isOnline() ? DIM : menu.heat() >= ClusterStats.OVERHEAT_TEMP ? RED
				: menu.isSuperconducting() ? CYAN
				: menu.isOverclocked() ? AMBER : GREEN;
		graphics.text(font, Component.literal(status), x0 + imageWidth - font.width(status) - 8, y0 + 7, statusColor, true);

		if (activeTab == 0) {
			renderClusterTab(graphics, x0, y0);
		} else {
			renderTechTreeTab(graphics, x0, y0, mouseX, mouseY);
		}
	}

	private void renderClusterTab(GuiGraphicsExtractor graphics, int x0, int y0) {
		int aiTier = Math.max(menu.modelTier(), TechTreeClientCache.highestAiTier());
		double legacyMult = TechTree.legacyHardwareMultiplier(aiTier);
		double researchMult = TechTree.aiResearchMultiplier(aiTier);

		int rowY = y0 + 28;
		String uplinkTxt = menu.uplinks() > 0 ? "  [" + menu.uplinks() + " Uplinks]" : "";
		graphics.text(font, Component.literal("Compute: " + String.format(Locale.ROOT, "%,d", menu.flops()) + " FLOPS  ("
				+ menu.racks() + " racks / " + menu.gpus() + " cards)" + uplinkTxt),
				x0 + 10, rowY, TEXT, false);
		if (aiTier > 0) {
			String boost = "Legacy +" + (int) Math.round((legacyMult - 1.0) * 100) + "%";
			graphics.text(font, Component.literal(boost), x0 + imageWidth - font.width(boost) - 10, rowY, GREEN, false);
		}

		rowY += 13;
		int heat = menu.heat();
		int heatColor = heat >= ClusterStats.MELTDOWN_TEMP ? RED
				: heat >= ClusterStats.OVERHEAT_TEMP ? AMBER
				: heat < 0 ? CYAN : GREEN;
		String superTag = menu.isSuperconducting() ? "  [2x SUB-ZERO!]" : "";
		String heatReduction = aiTier > 0 ? "  (-" + (aiTier * 10) + "% AI Heat)" : "";
		graphics.text(font, Component.literal("Thermal: " + heat + "C   Cooling: "
				+ String.format(Locale.ROOT, "%,d", menu.cooling()) + superTag + heatReduction), x0 + 10, rowY, heatColor, false);

		rowY += 11;
		int barW = imageWidth - 20;
		graphics.fill(x0 + 10, rowY, x0 + 10 + barW, rowY + 6, 0xFF202D38);
		int filled = heat < 0
				? Math.min(barW, (Math.abs(heat) * barW) / 196)
				: Math.min(barW, (heat * barW) / 120);
		graphics.fill(x0 + 10, rowY, x0 + 10 + filled, rowY + 6, heatColor);

		// Live Tech Tree research strip right on the dashboard!
		rowY += 12;
		TechTree.Node active = TechTree.byIndex(TechTreeClientCache.activeNodeIndex());
		if (active != null && TechTree.canResearch(TechTreeClientCache.unlockedMask(), active, aiTier)) {
			int prog = Math.min(active.cost(), TechTreeClientCache.progress());
			String resLine = String.format(Locale.ROOT, "Research: %s  (%d/%d CP)  [AI Speed: %.1fx]",
					active.title(), prog, active.cost(), researchMult);
			graphics.text(font, Component.literal(resLine), x0 + 10, rowY, PURPLE, false);
			rowY += 11;
			graphics.fill(x0 + 10, rowY, x0 + 10 + barW, rowY + 6, 0xFF202D38);
			int rFill = Math.min(barW, (prog * barW) / Math.max(1, active.cost()));
			graphics.fill(x0 + 10, rowY, x0 + 10 + rFill, rowY + 6, PURPLE);
		} else {
			String msg = TechTreeClientCache.unlockedMask() == TechTree.allUnlockedMask()
					? "Tech Tree: ALL " + TechTree.NODES.size() + " TECHNOLOGIES RESEARCHED!"
					: "Tech Tree: Open [Tech Tree] tab to pick research";
			graphics.text(font, Component.literal(msg), x0 + 10, rowY, GREEN, false);
			rowY += 11;
			graphics.fill(x0 + 10, rowY, x0 + 10 + barW, rowY + 6, 0xFF202D38);
			graphics.fill(x0 + 10, rowY, x0 + 10 + barW, rowY + 6, 0xFF2B6F4B);
		}

		rowY += 13;
		boolean aiUnlocked = TechTreeClientCache.isAiTrainingUnlocked();
		String modelText;
		int modelColor;
		if (!aiUnlocked) {
			modelText = "AI Model: LOCKED (Research 'AI Training' in Tech Tree!)";
			modelColor = AMBER;
		} else {
			modelText = "AI Model: Tier " + menu.modelTier() + " / " + ClusterStats.MAX_MODEL_TIER
					+ (menu.isTraining() ? "  [Training " + menu.trainingPercent() + "%]" : "");
			modelColor = CYAN;
		}
		graphics.text(font, Component.literal(modelText), x0 + 10, rowY, modelColor, false);

		rowY += 12;
		String nextReq;
		if (!aiUnlocked) {
			nextReq = "Training AI speeds up research (2x-20x) & boosts old GPUs!";
		} else if (menu.modelTier() >= ClusterStats.MAX_MODEL_TIER) {
			nextReq = "Max Frontier AGI Reached (20x Research, +350% Legacy GPUs)";
		} else {
			nextReq = "Next AI Tier requires " + ClusterStats.flopsForNextTier(menu.modelTier()) + " FLOPS";
		}
		graphics.text(font, Component.literal(nextReq), x0 + 10, rowY, DIM, false);

		rowY += 13;
		String safety = menu.hasSafetyChip() ? "Safety Rails: INSTALLED" : "Safety Rails: NONE (Chaos / AGI Risk!)";
		graphics.text(font, Component.literal(safety), x0 + 10, rowY, menu.hasSafetyChip() ? GREEN : RED, false);

		rowY += 12;
		String gridTxt;
		int gridColor;
		if (!menu.hasGridGenerator()) {
			gridTxt = "Fiber Grid: No Generator linked (using local rack fuel)";
			gridColor = DIM;
		} else if (menu.isGridOverload()) {
			gridTxt = String.format(Locale.ROOT, "GRID OVERLOAD: %,d W / %,d W  (Add Generator!)",
					menu.gridDrawWatts(), menu.gridCapWatts());
			gridColor = RED;
		} else if (menu.isGridInfinite()) {
			gridTxt = String.format(Locale.ROOT, "Fiber Grid: %,d / %,d W  [CORE UNLIMITED]",
					menu.gridDrawWatts(), menu.gridCapWatts());
			gridColor = PURPLE;
		} else if (menu.gridCapWatts() <= 0) {
			gridTxt = String.format(Locale.ROOT, "Fiber Grid: NO FUEL  (Demand: %,d W)", menu.gridDrawWatts());
			gridColor = AMBER;
		} else {
			String eta = menu.gridEtaSec() > 0 ? "  ETA " + TransmutationCosts.formatDuration(menu.gridEtaSec()) : "  [STANDBY]";
			gridTxt = String.format(Locale.ROOT, "Fiber Grid: %,d / %,d W%s",
					menu.gridDrawWatts(), menu.gridCapWatts(), eta);
			gridColor = CYAN;
		}
		graphics.text(font, Component.literal(gridTxt), x0 + 10, rowY, gridColor, false);
	}

	private void renderTechTreeTab(GuiGraphicsExtractor graphics, int x0, int y0, int mouseX, int mouseY) {
		int mask = TechTreeClientCache.unlockedMask();
		int activeIdx = TechTreeClientCache.activeNodeIndex();
		int prog = TechTreeClientCache.progress();

		// 1. Draw orthogonal connecting lines between parent and child nodes
		for (TechTree.Node node : TechTree.NODES) {
			if (node.requires() == null) continue;
			TechTree.Node parent = TechTree.byId(node.requires());
			if (parent == null) continue;
			int px = nodeX(parent) + NODE_W / 2;
			int py = nodeY(parent) + NODE_H / 2;
			int cx = nodeX(node) + NODE_W / 2;
			int cy = nodeY(node) + NODE_H / 2;
			boolean parentDone = (mask & parent.bit()) != 0;
			boolean childDone = (mask & node.bit()) != 0;
			int lineColor = childDone ? 0xFF39C86E : parentDone ? 0xFF38B6D5 : 0xFF2B3945;

			if (parent.col() == node.col()) {
				// Vertical link in same column
				int minY = Math.min(py, cy);
				int maxY = Math.max(py, cy);
				graphics.fill(px - 1, minY, px + 1, maxY, lineColor);
			} else {
				// Right-out elbow link
				int startX = nodeX(parent) + NODE_W;
				int endX = nodeX(node);
				int midX = (startX + endX) / 2;
				graphics.fill(startX, py - 1, midX + 1, py + 1, lineColor);
				graphics.fill(midX - 1, Math.min(py, cy), midX + 1, Math.max(py, cy) + 1, lineColor);
				graphics.fill(midX, cy - 1, endX, cy + 1, lineColor);
			}
		}

		// 2. Draw all tech nodes
		int aiTier = Math.max(menu.modelTier(), TechTreeClientCache.highestAiTier());
		TechTree.Node hovered = null;
		for (TechTree.Node node : TechTree.NODES) {
			int nx = nodeX(node);
			int ny = nodeY(node);
			boolean done = (mask & node.bit()) != 0;
			boolean can = TechTree.canResearch(mask, node, aiTier);
			boolean needsTierOnly = !done && !can && TechTree.canResearch(mask, node) && aiTier < node.minAiTier();
			boolean isActive = can && node.index() == activeIdx;
			boolean isHover = mouseX >= nx && mouseX <= nx + NODE_W && mouseY >= ny && mouseY <= ny + NODE_H;
			if (isHover) hovered = node;

			int fillCol = done ? 0xFF163525 : isActive ? 0xFF163140 : can ? 0xFF1B2732 : 0xFF11181F;
			int outCol = done ? GREEN : isActive ? CYAN : isHover && can ? AMBER : can ? 0xFF6B8596 : 0xFF2A3642;
			if (TechTree.AI_TRAINING_NODE.equals(node.id()) && !done && can) {
				outCol = isActive ? CYAN : PURPLE;
			} else if (TechTree.AI_ALCHEMY_NODE.equals(node.id()) && !done && can) {
				outCol = isActive ? CYAN : AMBER;
			}

			graphics.fill(nx, ny, nx + NODE_W, ny + NODE_H, fillCol);
			graphics.outline(nx, ny, NODE_W, NODE_H, outCol);

			// Progress fill strip at bottom of active node
			if (isActive && node.cost() > 0) {
				int pw = Math.min(NODE_W - 2, (prog * (NODE_W - 2)) / node.cost());
				graphics.fill(nx + 1, ny + NODE_H - 4, nx + 1 + pw, ny + NODE_H - 1, CYAN);
			}

			String shortTitle = shortNodeLabel(node.id());
			int titleColor = done ? GREEN : isActive ? CYAN : can ? TEXT : 0xFF566875;
			graphics.text(font, Component.literal(shortTitle), nx + 3, ny + 4, titleColor, false);

			String badge;
			int badgeColor;
			if (done) {
				badge = "DONE";
				badgeColor = GREEN;
			} else if (isActive) {
				int pct = Math.min(99, (prog * 100) / Math.max(1, node.cost()));
				badge = pct + "%";
				badgeColor = CYAN;
			} else if (can) {
				badge = node.cost() >= 10000 ? (node.cost() / 1000) + "k CP" : node.cost() + " CP";
				badgeColor = AMBER;
			} else if (needsTierOnly) {
				badge = "REQ T" + node.minAiTier();
				badgeColor = RED;
			} else {
				badge = "LOCKED";
				badgeColor = 0xFF4D5D69;
			}
			graphics.text(font, Component.literal(badge), nx + 3, ny + 15, badgeColor, false);
		}

		// 3. Bottom Inspector Panel
		int panelY = y0 + 141;
		graphics.fill(x0 + 8, panelY, x0 + imageWidth - 8, y0 + imageHeight - 6, PANEL);
		graphics.outline(x0 + 8, panelY, imageWidth - 16, 39, 0xFF284252);

		TechTree.Node inspect = hovered != null ? hovered : TechTree.byIndex(activeIdx);
		if (inspect != null) {
			boolean done = (mask & inspect.bit()) != 0;
			boolean can = TechTree.canResearch(mask, inspect, aiTier);
			String hdr = inspect.title() + " — " + inspect.subtitle();
			graphics.text(font, Component.literal(hdr), x0 + 13, panelY + 5, done ? GREEN : CYAN, false);

			String detail;
			if (done) {
				detail = "Researched! Recipes unlocked in Crafting Table.";
			} else if (can && inspect.index() == activeIdx) {
				detail = String.format(Locale.ROOT, "Active: %d/%d CP  |  AI Speed: %.1fx  |  Cluster: %d FLOPS",
						Math.min(inspect.cost(), prog), inspect.cost(), TechTree.aiResearchMultiplier(aiTier), menu.flops());
			} else if (can) {
				detail = "Click node to research (" + inspect.cost() + " CP needed)";
			} else {
				TechTree.Node req = inspect.requires() != null ? TechTree.byId(inspect.requires()) : null;
				String reqName = req != null ? req.title() : "Previous Tech";
				detail = inspect.minAiTier() > 0 && aiTier < inspect.minAiTier()
						? "Requires: " + reqName + " + AI Tier " + inspect.minAiTier() + " (Hyperscale 405B+)"
						: "Requires: " + reqName;
			}
			graphics.text(font, Component.literal(detail), x0 + 13, panelY + 17, TEXT, false);

			String bonus = aiTier > 0
					? String.format(Locale.ROOT, "AI Tier %d Active: %.1fx Research Speed, +%d%% Legacy GPU FLOPS",
							aiTier, TechTree.aiResearchMultiplier(aiTier), (int) Math.round((TechTree.legacyHardwareMultiplier(aiTier) - 1.0) * 100))
					: "Tip: Start with 256 KB GPUs -> Research AI Training to 2x-20x speed!";
			graphics.text(font, Component.literal(bonus), x0 + 13, panelY + 28, DIM, false);
		} else {
			graphics.text(font, Component.literal("All " + TechTree.NODES.size() + " Computing Technologies Researched!"), x0 + 13, panelY + 8, GREEN, false);
			graphics.text(font, Component.literal("Every GPU tier, AI Training, AI Alchemy, and Singularity machine is unlocked."), x0 + 13, panelY + 22, DIM, false);
		}
	}

	private static String shortNodeLabel(String id) {
		return switch (id) {
			case "voodoo_16mb" -> "16MB GPU";
			case "ecc_memory" -> "ECC RAM";
			case "thermal_engineering" -> "Cooling";
			case "gtx_1gb" -> "1GB GPU";
			case "autonomous_systems" -> "Drones";
			case "rtx_8gb" -> "8GB RTX";
			case "ai_foundations" -> "AI Train!";
			case "ai_commerce" -> "Slop/VC";
			case "tensor_24gb" -> "24GB GPU";
			case "ai_weapons" -> "AI Synth";
			case "tpu_128gb" -> "128GB TPU";
			case "frontier_agi" -> "1TB AGI";
			case "cryo_cooling" -> "Cryo Twr";
			case "quantum_cryo" -> "Exascale";
			case "ai_alchemy" -> "Alchemy";
			default -> id;
		};
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		// Drawn custom in extractBackground.
	}
}
