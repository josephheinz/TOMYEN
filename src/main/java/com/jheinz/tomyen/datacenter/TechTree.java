package com.jheinz.tomyen.datacenter;

import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.item.Item;

/**
 * Computing Tech Tree definition: 12 researchable milestones across 5 eras from 256 KB VGA cards to 1 TB Frontier AGI.
 * Beginner parts (Server Rack, Cluster Terminal, Fiber Cable, Data Linker, Silicon Wafer, CPU Node, 256 KB GPU) are
 * always unlocked; every advanced GPU and AI machine must be researched by feeding Compute Points into the Tech Tree.
 */
public final class TechTree {
	public record Node(
			int index,
			String id,
			String title,
			String subtitle,
			int cost,
			int col,
			int row,
			@Nullable String requires,
			int minAiTier,
			List<Supplier<Item>> unlocks
	) {
		public Node(int index, String id, String title, String subtitle, int cost, int col, int row,
				@Nullable String requires, List<Supplier<Item>> unlocks) {
			this(index, id, title, subtitle, cost, col, row, requires, 0, unlocks);
		}

		public int bit() {
			return 1 << index;
		}
	}

	public static final String AI_TRAINING_NODE = "ai_foundations";
	public static final String AI_ALCHEMY_NODE = "ai_alchemy";

	public static final List<Node> NODES = List.of(
			new Node(0, "voodoo_16mb", "16 MB Voodoo 3D", "+12 FLOPS retro GPU", 120, 0, 0, null,
					List.of(() -> DataCenters.GPU_16MB)),
			new Node(1, "ecc_memory", "ECC Memory", "+25% Rack FLOPS RAM", 160, 0, 2, null,
					List.of(() -> DataCenters.RAM_MODULE)),
			new Node(2, "thermal_engineering", "Thermal Cooling", "Chiller & Overclock", 240, 1, 1, "voodoo_16mb",
					List.of(() -> DataCenters.LIQUID_CHILLER.asItem(), () -> DataCenters.OVERCLOCK_SWITCH.asItem())),
			new Node(3, "gtx_1gb", "1 GB GTX Blower", "+24 FLOPS blower GPU", 420, 1, 0, "voodoo_16mb",
					List.of(() -> DataCenters.GPU_1GB)),
			new Node(4, "autonomous_systems", "Smart Drones", "Storage, Drones & Swarm Remote", 600, 1, 2, "ecc_memory",
					List.of(() -> DataCenters.STORAGE_CORE.asItem(), () -> DataCenters.COMPUTE_DRONE_ITEM,
							() -> DataCenters.DRONE_CONTROLLER)),
			new Node(5, "rtx_8gb", "8 GB RTX Dual-Fan", "+48 FLOPS dual-fan GPU", 950, 2, 0, "gtx_1gb",
					List.of(() -> DataCenters.GPU_8GB)),
			new Node(6, AI_TRAINING_NODE, "AI Training", "AI + Auto-Fabricator & Scanner!", 1400, 2, 1, "rtx_8gb",
					List.of(() -> DataCenters.AUTO_FABRICATOR.asItem(), () -> DataCenters.ORBITAL_SCANNER)),
			new Node(7, "ai_commerce", "Dead Internet", "Slop, Kiosk, VC, Brainrot", 2000, 2, 2, AI_TRAINING_NODE,
					List.of(() -> DataCenters.SLOP_MILL.asItem(), () -> DataCenters.AI_KIOSK.asItem(),
							() -> DataCenters.VC_TERMINAL.asItem(), () -> DataCenters.BRAINROT_TOWER.asItem())),
			new Node(8, "tensor_24gb", "24 GB Tensor Blade", "+95 FLOPS triple-fan GPU", 2800, 3, 0, AI_TRAINING_NODE,
					List.of(() -> DataCenters.GPU_BLADE)),
			new Node(9, "ai_weapons", "AI Synthesis", "Enchant Synth, Co-Pilot, Turret", 4200, 3, 2, "tensor_24gb",
					List.of(() -> DataCenters.SAFETY_CHIP, () -> DataCenters.AI_SYNTHESIZER.asItem(),
							() -> DataCenters.AI_TURRET.asItem(), () -> DataCenters.DEEPFAKE_MASK,
							() -> DataCenters.ENCHANT_SYNTHESIZER.asItem(), () -> DataCenters.NEURAL_COPILOT)),
			new Node(10, "tpu_128gb", "128 GB TPU Pod", "+220 FLOPS + World Controller", 7000, 3, 1, "tensor_24gb",
					List.of(() -> DataCenters.TPU_BLADE, () -> DataCenters.WORLD_CONTROLLER.asItem())),
			new Node(11, "frontier_agi", "1 TB Frontier AGI", "+520 FLOPS AGI core", 15000, 4, 1, "tpu_128gb",
					List.of(() -> DataCenters.FRONTIER_CORE)),
			new Node(12, "cryo_cooling", "Cryo Cooling Tower", "+400-600 Cryo cooling", 3600, 4, 0, "tensor_24gb",
					List.of(() -> DataCenters.CRYO_TOWER.asItem())),
			new Node(13, "quantum_cryo", "Quantum Exascale", "4000+ Cool, 2x Sub-0, Uplink", 25000, 4, 2, "cryo_cooling",
					List.of(() -> DataCenters.QUANTUM_CRYO_CORE.asItem(), () -> DataCenters.CLUSTER_UPLINK.asItem())),
			new Node(14, AI_ALCHEMY_NODE, "AI Alchemy", "Transmute any item via FLOPS!", 40000, 5, 1, "frontier_agi", 4,
					List.of(() -> DataCenters.ALCHEMICAL_WEIGHTS_DRIVE, () -> DataCenters.TRANSMUTATION_TABLE.asItem()))
	);

	private TechTree() {
	}

	public static @Nullable Node byId(String id) {
		for (Node n : NODES) {
			if (n.id().equals(id)) {
				return n;
			}
		}
		return null;
	}

	public static @Nullable Node byIndex(int index) {
		return index >= 0 && index < NODES.size() ? NODES.get(index) : null;
	}

	/** Returns the Tech Tree node required to craft {@code item}, or {@code null} if it is a beginner / ungated item. */
	public static @Nullable Node requiredNode(Item item) {
		for (Node n : NODES) {
			for (Supplier<Item> sup : n.unlocks()) {
				if (sup.get() == item) {
					return n;
				}
			}
		}
		return null;
	}

	public static boolean isUnlocked(int mask, String nodeId) {
		Node n = byId(nodeId);
		return n != null && (mask & n.bit()) != 0;
	}

	public static boolean canResearch(int mask, Node node) {
		return canResearch(mask, node, ClusterStats.MAX_MODEL_TIER);
	}

	public static boolean canResearch(int mask, Node node, int aiTier) {
		if ((mask & node.bit()) != 0) {
			return false;
		}
		if (aiTier < node.minAiTier()) {
			return false;
		}
		if (node.requires() == null) {
			return true;
		}
		return isUnlocked(mask, node.requires());
	}

	/** Research speed multiplier provided by trained AI models! */
	public static double aiResearchMultiplier(int aiTier) {
		return switch (aiTier) {
			case 0 -> 1.0;
			case 1 -> 2.0;
			case 2 -> 3.5;
			case 3 -> 6.0;
			case 4 -> 10.0;
			default -> 20.0;
		};
	}

	/**
	 * Neural Quantization / DLSS optimization multiplier applied to older hardware (CPU Node, 256 KB, 16 MB, 1 GB,
	 * 8 GB GPUs) once you have trained an AI model — lets you do WAY more with your old hardware without extra heat!
	 */
	public static double legacyHardwareMultiplier(int aiTier) {
		return switch (aiTier) {
			case 0 -> 1.0;
			case 1 -> 1.4;
			case 2 -> 1.9;
			case 3 -> 2.5;
			case 4 -> 3.3;
			default -> 4.5;
		};
	}

	/**
	 * AI Thermal Scheduling heat reduction: trained AI models optimize workload heat up to -50% at Tier 5!
	 */
	public static double aiHeatMultiplier(int aiTier) {
		return switch (aiTier) {
			case 0 -> 1.0;
			case 1 -> 0.9;
			case 2 -> 0.8;
			case 3 -> 0.7;
			case 4 -> 0.6;
			default -> 0.5;
		};
	}

	public static boolean isLegacyHardware(Item item) {
		return item == DataCenters.CPU_NODE
				|| item == DataCenters.GPU_256KB
				|| item == DataCenters.GPU_16MB
				|| item == DataCenters.GPU_1GB
				|| item == DataCenters.GPU_8GB;
	}

	public static int allUnlockedMask() {
		return (1 << NODES.size()) - 1;
	}
}
