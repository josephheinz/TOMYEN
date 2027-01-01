package com.jheinz.tomyen.client.datacenter;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import com.jheinz.tomyen.datacenter.DataCenterNetworking;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.datacenter.GearReforge;
import com.jheinz.tomyen.datacenter.ServerRackBlockEntity;
import com.jheinz.tomyen.datacenter.TechTree;
import com.jheinz.tomyen.util.SkyblockTooltip;

/** Registers all Data Center & AI screens, HUDs, custom 3D entity models, renderers, networking, and tooltips. */
public final class DataCenterClient {
	private DataCenterClient() {
	}

	public static void initialize() {
		MenuScreens.register(DataCenters.SERVER_RACK_MENU, ServerRackScreen::new);
		MenuScreens.register(DataCenters.CLUSTER_TERMINAL_MENU, ClusterTerminalScreen::new);
		MenuScreens.register(DataCenters.AI_SYNTHESIZER_MENU, AiSynthesizerScreen::new);
		MenuScreens.register(DataCenters.STORAGE_CORE_MENU, StorageCoreScreen::new);
		MenuScreens.register(DataCenters.AUTO_FABRICATOR_MENU, AutoFabricatorScreen::new);
		MenuScreens.register(DataCenters.ENCHANT_SYNTHESIZER_MENU, EnchantSynthesizerScreen::new);
		MenuScreens.register(DataCenters.WORLD_CONTROLLER_MENU, WorldControllerScreen::new);
		MenuScreens.register(DataCenters.TRANSMUTATION_TABLE_MENU, TransmutationTableScreen::new);
		MenuScreens.register(DataCenters.FIBER_POWER_GENERATOR_MENU, FiberPowerGeneratorScreen::new);
		MenuScreens.register(DataCenters.REFORGE_ANVIL_MENU, ReforgeAnvilScreen::new);

		BlockEntityRendererRegistry.register(DataCenters.TRANSMUTATION_TABLE_ENTITY, TransmutationTableRenderer::new);
		BlockEntityRendererRegistry.register(DataCenters.REFORGE_ANVIL_ENTITY, ReforgeAnvilRenderer::new);

		ScannerHud.initialize();
		LevelRenderEvents.COLLECT_SUBMITS.register(ScannerVision::submit);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ScannerHud.clear());

		ModelLayerRegistry.registerModelLayer(ComputeDroneModel.LAYER, ComputeDroneModel::createLayer);
		ModelLayerRegistry.registerModelLayer(RogueMainframeModel.LAYER, RogueMainframeModel::createLayer);

		EntityRendererRegistry.register(DataCenters.COMPUTE_DRONE, ComputeDroneRenderer::new);
		EntityRendererRegistry.register(DataCenters.VC_INVESTOR, VcInvestorRenderer::new);
		EntityRendererRegistry.register(DataCenters.ROGUE_MAINFRAME, RogueMainframeRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(DataCenterNetworking.TechTreeSync.TYPE,
				(payload, context) -> context.client().execute(() -> TechTreeClientCache.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(DataCenterNetworking.ScannerResults.TYPE,
				(payload, context) -> context.client().execute(() -> ScannerHud.apply(payload)));

		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Item item = stack.getItem();
			int baseFlops = baseFlopsFor(item);
			int heat = heatFor(item);
			int watts = ServerRackBlockEntity.cardWatts(stack);
			if (baseFlops > 0) {
				int aiTier = TechTreeClientCache.highestAiTier();
				if (aiTier > 0 && TechTree.isLegacyHardware(item)) {
					int boosted = (int) Math.round(baseFlops * TechTree.legacyHardwareMultiplier(aiTier));
					lines.add(Component.literal("• Compute: " + baseFlops + " -> " + boosted + " FLOPS")
							.withStyle(ChatFormatting.AQUA));
					lines.add(Component.literal("• AI Optimized  |  Heat: +" + heat + "  |  Power: " + watts + " W")
							.withStyle(ChatFormatting.GRAY));
				} else {
					lines.add(Component.literal("• Compute: +" + baseFlops + " FLOPS")
							.withStyle(ChatFormatting.AQUA));
					lines.add(Component.literal("• Heat: +" + heat + "  |  Power: " + watts + " W")
							.withStyle(ChatFormatting.GRAY));
				}
			} else if (watts > 0) {
				lines.add(Component.literal("• Rack Power Draw: +" + watts + " W")
						.withStyle(ChatFormatting.GRAY));
			}
			TechTree.Node req = TechTree.requiredNode(item);
			if (req != null) {
				if (TechTreeClientCache.isUnlocked(req.id())) {
					lines.add(Component.literal("• Tech: " + req.title() + " [OK]")
							.withStyle(ChatFormatting.GREEN));
				} else {
					lines.add(Component.literal("• LOCKED: " + req.title())
							.withStyle(ChatFormatting.RED));
					lines.add(Component.literal("  Research in Cluster Terminal")
							.withStyle(ChatFormatting.DARK_GRAY));
				}
			} else if (item == DataCenters.GPU_256KB || item == DataCenters.CPU_NODE) {
				lines.add(Component.literal("• Starter Hardware (Tech Tree)")
						.withStyle(ChatFormatting.YELLOW));
			}
			if (item == DataCenters.LIQUID_CHILLER.asItem()) {
				lines.add(Component.literal("• Cooling: +42 (Water) / +10 (Dry)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Ice Boost: 2x / 3x / 5x")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("  (Ice / Packed / Blue Ice)")
						.withStyle(ChatFormatting.DARK_GRAY));
			} else if (item == DataCenters.CRYO_TOWER.asItem()) {
				lines.add(Component.literal("• Cooling: +400 Base")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• +600 next to Packed/Blue Ice")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.QUANTUM_CRYO_CORE.asItem()) {
				lines.add(Component.literal("• Cooling: +4,000 (+6,000 Blue Ice)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Sub-Zero (< 0C): 2.0x FLOPS")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			} else if (item == DataCenters.CLUSTER_UPLINK.asItem()) {
				lines.add(Component.literal("• +50% Cluster FLOPS per Uplink")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.literal("• Stacks up to 25x Exascale")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.AUTO_FABRICATOR.asItem()) {
				lines.add(Component.literal("• Auto-crafts any 3x3 recipe")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Pulls from chests / Storage Core")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("• Scales with FLOPS (up to 32/op)")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.ENCHANT_SYNTHESIZER.asItem()) {
				lines.add(Component.literal("• Imprint 22 max-level enchants")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.literal("• Fuse gear (no anvil XP cap!)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Purge curses from items")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.WORLD_CONTROLLER.asItem()) {
				lines.add(Component.literal("• Suppress hostile spawns (96m)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Overclock crops/furnaces (12x)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Weather Lock (T2) & Time (T3)")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.TRANSMUTATION_TABLE.asItem()) {
				lines.add(Component.literal("• Transmute ANY item from cluster FLOPS")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Sample Scan: -25% compute cost")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Needs AI Alchemy + cluster (32m)")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.FIBER_POWER_GENERATOR.asItem()) {
				lines.add(Component.literal("• Powers linked Server Racks over Fiber")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Output: 2,500 W peak (stackable)")
						.withStyle(ChatFormatting.GREEN));
				lines.add(Component.literal("• 1 Uranium Fuel Rod = 1,000 Wh (Hopper OK)")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Core Slot: Alien Reactor (+2kW) / Fusion (+10kW)")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			} else if (item == DataCenters.REFORGE_ANVIL.asItem()) {
				lines.add(Component.literal("• Compute-powered Skyblock Reforging")
						.withStyle(ChatFormatting.GOLD));
				lines.add(Component.literal("• Roll reforges, apply Stones & Calibrate to 100%")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Ascend gear rarity up to DIVINE via FLOPS")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			} else if (GearReforge.ReforgeType.forStone(stack) != null) {
				GearReforge.ReforgeType stoneRef = GearReforge.ReforgeType.forStone(stack);
				lines.add(Component.literal("Reforge Stone").withStyle(ChatFormatting.DARK_GRAY));
				lines.add(Component.literal("Applies: ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(stoneRef.displayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
				if (stoneRef.bonusTitle() != null && stoneRef.bonusDesc() != null) {
					lines.add(Component.literal(stoneRef.bonusTitle()).withStyle(ChatFormatting.GOLD));
					lines.add(Component.literal(stoneRef.bonusDesc()).withStyle(ChatFormatting.GRAY));
				}
				lines.add(Component.literal("Use in a Neural Reforge Anvil").withStyle(ChatFormatting.AQUA));
			} else if (item == DataCenters.ORBITAL_SCANNER) {
				lines.add(Component.literal("• Right-Click: 3D X-Ray & ESP Pulse")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Sneak+Click: Cycle scan mode")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("• Ores, Debris, Spawners, Bosses")
						.withStyle(ChatFormatting.DARK_GRAY));
			} else if (item == DataCenters.DRONE_CONTROLLER) {
				lines.add(Component.literal("• Right-Click: Sync drones (64m)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Sneak+Click: Cycle Swarm mode")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("• Click Storage Core to bind drops")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("• Includes 16x16 Chunk Quarry")
						.withStyle(ChatFormatting.DARK_GRAY));
			} else if (item == DataCenters.COMPUTE_DRONE_ITEM) {
				lines.add(Component.literal("• Click Storage Core to bind drops")
						.withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal("• Click Terminal to bind cluster")
						.withStyle(ChatFormatting.DARK_GRAY));
			} else if (item == DataCenters.DATA_LINKER) {
				lines.add(Component.literal("• Click Terminal or Storage Core")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Then click a Drone or Kiosk")
						.withStyle(ChatFormatting.GRAY));
			} else if (item == DataCenters.NEURAL_COPILOT) {
				lines.add(Component.literal("Keep active in inventory:")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.literal("• +15%-60% Combat Damage (T1)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Auto-Totem Shield & Stim (T2)")
						.withStyle(ChatFormatting.AQUA));
				lines.add(Component.literal("• Auto-Zap Projectiles (T3)")
						.withStyle(ChatFormatting.AQUA));
			}
			var linkedStorage = stack.get(DataCenters.LINKED_STORAGE);
			if (linkedStorage != null) {
				lines.add(Component.literal("• Storage Core: " + linkedStorage.pos().toShortString())
						.withStyle(ChatFormatting.GREEN));
			}
			var linkedTerm = stack.get(DataCenters.LINKED_TERMINAL);
			if (linkedTerm != null && item != DataCenters.DEEPFAKE_MASK) {
				lines.add(Component.literal("• Cluster: " + linkedTerm.pos().toShortString())
						.withStyle(ChatFormatting.AQUA));
			}
			GearReforge reforge = GearReforge.of(stack);
			if (reforge != null) {
				String catLabel = GearReforge.categoryLabel(stack);
				String footer = reforge.ascended()
						? "✦ " + reforge.rarity().label() + " " + catLabel + " ✦"
						: reforge.rarity().label() + " " + catLabel;
				insertBeforeAdvanced(lines, Component.empty(),
						Component.literal(footer).withStyle(reforge.rarity().color(), ChatFormatting.BOLD));
			} else if (item instanceof SkyblockTooltip.SkyblockItem sb) {
				GearReforge.ReforgeRarity baseRarity = GearReforge.ReforgeRarity.baseFor(stack);
				insertBeforeAdvanced(lines, Component.empty(),
						Component.literal(baseRarity.label() + " " + sb.skyblockCategory())
								.withStyle(baseRarity.color(), ChatFormatting.BOLD));
			}
		});
	}

	/** Inserts Skyblock rarity footers above F3+H advanced lines (registry ID, component count) so they stay framed cleanly. */
	private static void insertBeforeAdvanced(java.util.List<Component> lines, Component spacer, Component footer) {
		int idx = lines.size();
		for (int i = 1; i < lines.size(); i++) {
			String raw = lines.get(i).getString();
			if (raw.contains(":") && !raw.contains(" ") && raw.indexOf(':') > 0) {
				idx = i;
				break;
			}
		}
		lines.add(idx, spacer);
		lines.add(idx + 1, footer);
	}

	private static int baseFlopsFor(Item item) {
		if (item == DataCenters.GPU_256KB) return 4;
		if (item == DataCenters.CPU_NODE) return 6;
		if (item == DataCenters.GPU_16MB) return 12;
		if (item == DataCenters.GPU_1GB) return 24;
		if (item == DataCenters.GPU_8GB) return 48;
		if (item == DataCenters.GPU_BLADE) return 95;
		if (item == DataCenters.TPU_BLADE) return 220;
		if (item == DataCenters.FRONTIER_CORE) return 520;
		return 0;
	}

	private static int heatFor(Item item) {
		if (item == DataCenters.GPU_256KB) return 2;
		if (item == DataCenters.CPU_NODE) return 4;
		if (item == DataCenters.GPU_16MB) return 6;
		if (item == DataCenters.GPU_1GB) return 12;
		if (item == DataCenters.GPU_8GB) return 20;
		if (item == DataCenters.GPU_BLADE) return 32;
		if (item == DataCenters.TPU_BLADE) return 52;
		if (item == DataCenters.FRONTIER_CORE) return 88;
		return 0;
	}
}
