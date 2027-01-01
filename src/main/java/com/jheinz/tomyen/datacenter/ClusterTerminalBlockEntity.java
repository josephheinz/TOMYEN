package com.jheinz.tomyen.datacenter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Aggregates connected Server Racks, Liquid Chillers, Overclock Switches and Fiber Cables into a single Data Center
 * cluster. Handles heat/cooling simulation, streamlined Model Tier 1..5 training, Magic Smoke blowouts, Emergency
 * Kill-Switch shutdowns, and Rogue AGI Singularity awakening when a Tier-5 Frontier cluster runs unguarded.
 */
public class ClusterTerminalBlockEntity extends BlockEntity implements MenuProvider {
	public static final int DATA_FLOPS = 0;
	public static final int DATA_HEAT = 1;
	public static final int DATA_COOLING = 2;
	public static final int DATA_MODEL_TIER = 3;
	public static final int DATA_TRAIN_PCT = 4;
	public static final int DATA_FLAGS = 5; // bit0=online, bit1=overclock, bit2=safety, bit3=training, bit4=rogue, bit5=superconducting, bit6=gridOverload, bit7=gridInfinite, bit8=hasGridGen
	public static final int DATA_RACKS = 6;
	public static final int DATA_GPUS = 7;
	public static final int DATA_FLOPS_HIGH = 8;
	public static final int DATA_COOLING_HIGH = 9;
	public static final int DATA_UPLINKS = 10;
	public static final int DATA_GRID_DRAW_LO = 11;
	public static final int DATA_GRID_DRAW_HI = 12;
	public static final int DATA_GRID_CAP_LO = 13;
	public static final int DATA_GRID_CAP_HI = 14;
	public static final int DATA_GRID_ETA_LO = 15;
	public static final int DATA_GRID_ETA_HI = 16;
	public static final int DATA_COUNT = 17;

	private static final int ROOM_SCAN_RADIUS = 14;
	private static final int MAX_FIBER_NODES = 1024;

	private @Nullable UUID ownerId;
	private int modelTier = 0;
	private int trainingProgress; // 0..1000
	private boolean trainingActive;
	private int currentHeat = 22;
	private int killSwitchTicks;
	private int unguardedFrontierSeconds;
	private int singularityCooldown;
	private int decryptComputeBuffer;
	private int cachedUplinks;
	private int cachedGridDrawWatts;
	private int cachedGridCapWatts;
	private int cachedGridEtaSec;
	private boolean cachedGridOverload;
	private boolean cachedGridInfinite;
	private boolean cachedHasGridGen;
	private ClusterStats cachedStats = ClusterStats.OFFLINE;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			ClusterStats s = cachedStats;
			return switch (index) {
				case DATA_FLOPS -> s.flops() & 0x7FFF;
				case DATA_FLOPS_HIGH -> (s.flops() >>> 15) & 0x7FFF;
				case DATA_HEAT -> s.heat();
				case DATA_COOLING -> s.cooling() & 0x7FFF;
				case DATA_COOLING_HIGH -> (s.cooling() >>> 15) & 0x7FFF;
				case DATA_MODEL_TIER -> s.modelTier();
				case DATA_TRAIN_PCT -> s.trainingPercent();
				case DATA_FLAGS -> (s.isOnline() ? 1 : 0)
						| (s.overclocked() ? 2 : 0)
						| (s.hasSafetyChip() ? 4 : 0)
						| (trainingActive ? 8 : 0)
						| (s.rogueAlert() ? 16 : 0)
						| (s.isOnline() && s.heat() < 0 ? 32 : 0)
						| (cachedGridOverload ? 64 : 0)
						| (cachedGridInfinite ? 128 : 0)
						| (cachedHasGridGen ? 256 : 0);
				case DATA_RACKS -> s.rackCount();
				case DATA_GPUS -> s.gpuCount();
				case DATA_UPLINKS -> cachedUplinks;
				case DATA_GRID_DRAW_LO -> cachedGridDrawWatts & 0x7FFF;
				case DATA_GRID_DRAW_HI -> (cachedGridDrawWatts >>> 15) & 0x7FFF;
				case DATA_GRID_CAP_LO -> cachedGridCapWatts & 0x7FFF;
				case DATA_GRID_CAP_HI -> (cachedGridCapWatts >>> 15) & 0x7FFF;
				case DATA_GRID_ETA_LO -> cachedGridEtaSec & 0x7FFF;
				case DATA_GRID_ETA_HI -> (cachedGridEtaSec >>> 15) & 0x7FFF;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return DATA_COUNT;
		}
	};

	public ClusterTerminalBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.CLUSTER_TERMINAL_ENTITY, pos, state);
	}

	public ClusterStats stats() {
		return cachedStats;
	}

	public @Nullable UUID ownerId() {
		return ownerId;
	}

	public void setOwner(UUID ownerId) {
		this.ownerId = ownerId;
		setChanged();
	}

	public boolean isKillSwitchActive() {
		return killSwitchTicks > 0;
	}

	public int decryptComputeBuffer() {
		return decryptComputeBuffer;
	}

	/**
	 * Spends {@code cost} compute cycles for Encrypted Data Drive decryption.
	 * High-FLOPS clusters (>= cost) always cover the cost immediately; smaller clusters draw from accumulated cycles.
	 */
	public boolean consumeComputeForDecryption(int cost) {
		if (!cachedStats.isOnline()) {
			return false;
		}
		if (cachedStats.flops() >= cost) {
			decryptComputeBuffer = Math.max(0, decryptComputeBuffer - cost);
			currentHeat = Math.min(120, currentHeat + 5);
			setChanged();
			return true;
		}
		if (decryptComputeBuffer >= cost) {
			decryptComputeBuffer -= cost;
			currentHeat = Math.min(120, currentHeat + 5);
			setChanged();
			return true;
		}
		return false;
	}

	/** Starts streamlined training toward the next Model Tier (1..5), once AI Training is researched in the Tech Tree! */
	public void startTraining(ServerPlayer player) {
		if (level instanceof ServerLevel serverLevel && !TechTreeState.get(serverLevel).isAiTrainingUnlocked()) {
			player.sendOverlayMessage(Component.literal("Locked! Research 'AI Training' in the Tech Tree tab first!")
					.withStyle(ChatFormatting.RED));
			return;
		}
		if (modelTier >= ClusterStats.MAX_MODEL_TIER) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.max_tier").withStyle(ChatFormatting.GOLD));
			return;
		}
		int needed = ClusterStats.flopsForNextTier(modelTier);
		if (!cachedStats.isOnline() || cachedStats.flops() < needed) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.need_flops", needed, cachedStats.flops())
					.withStyle(ChatFormatting.RED));
			return;
		}
		trainingActive = true;
		setChanged();
		player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.training_started", modelTier + 1)
				.withStyle(ChatFormatting.AQUA));
	}

	/** Slams every connected Overclock Switch OFF, cools racks, and cancels Paperclip Maximizer rampages. */
	public void triggerKillSwitch(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		killSwitchTicks = 200; // 10 seconds hard cut
		trainingActive = false;
		unguardedFrontierSeconds = 0;
		ScanResult scan = scanCluster(serverLevel, worldPosition);
		for (BlockPos sw : scan.overclockSwitches) {
			BlockState s = serverLevel.getBlockState(sw);
			if (s.is(DataCenters.OVERCLOCK_SWITCH) && s.getValue(OverclockSwitchBlock.POWERED)) {
				serverLevel.setBlock(sw, s.setValue(OverclockSwitchBlock.POWERED, false), Block.UPDATE_ALL);
			}
		}
		// Calm any Paperclip Maximizer drones nearby.
		List<ComputeDroneEntity> drones = serverLevel.getEntitiesOfClass(ComputeDroneEntity.class,
				new AABB(worldPosition).inflate(48.0));
		for (ComputeDroneEntity drone : drones) {
			drone.setPaperclipRogue(false);
		}
		serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0f, 0.7f);
		player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.kill_switch").withStyle(ChatFormatting.RED));
		setChanged();
	}

	/** Intentionally or accidentally unleashes the Rogue Mainframe Boss when Tier 5 runs unguarded. */
	public void unleashSingularity(ServerLevel level, @Nullable ServerPlayer actor) {
		if (singularityCooldown > 0) {
			if (actor != null) {
				actor.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.singularity_cooldown")
						.withStyle(ChatFormatting.YELLOW));
			}
			return;
		}
		if (modelTier < ClusterStats.MAX_MODEL_TIER) {
			if (actor != null) {
				actor.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.need_tier5")
						.withStyle(ChatFormatting.RED));
			}
			return;
		}
		singularityCooldown = 6000; // 5 minutes
		unguardedFrontierSeconds = 0;

		RogueMainframeEntity boss = DataCenters.ROGUE_MAINFRAME.create(level, EntitySpawnReason.EVENT);
		if (boss != null) {
			boss.snapTo(worldPosition.getX() + 0.5, worldPosition.getY() + 1.5, worldPosition.getZ() + 0.5, 0.0f, 0.0f);
			boss.setHomeCluster(worldPosition);
			level.addFreshEntity(boss);
		}
		level.playSound(null, worldPosition, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0f, 0.65f);
		for (ServerPlayer p : level.getPlayers(pl -> pl.blockPosition().distSqr(worldPosition) <= 64 * 64)) {
			p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.agi_awake").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		}
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ClusterTerminalBlockEntity terminal) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		ClusterRegistry.register(level, pos);
		if (terminal.killSwitchTicks > 0) {
			terminal.killSwitchTicks--;
		}
		if (terminal.singularityCooldown > 0) {
			terminal.singularityCooldown--;
		}
		// Update once per second to keep performance silky smooth.
		if (serverLevel.getGameTime() % 20 != 0) {
			return;
		}

		ScanResult scan = scanCluster(serverLevel, pos);
		boolean overclocked = terminal.killSwitchTicks == 0 && !scan.activeOverclockSwitches.isEmpty();

		// --- Fiber Power Grid distribution (card-specific Watts & Watt-hour energy physics) ---
		terminal.cachedHasGridGen = !scan.generators.isEmpty();
		int totalGridCapW = 0;
		int totalPassiveW = 0;
		for (FiberPowerGeneratorBlockEntity gen : scan.generators) {
			totalGridCapW += gen.availableOutputWatts();
			totalPassiveW += gen.passiveCoreWatts();
		}

		int totalDemandW = 0;
		int deliveredW = 0;
		boolean gridOverload = false;
		if (terminal.killSwitchTicks == 0 && !scan.generators.isEmpty()) {
			int remainingCap = totalGridCapW;
			for (ServerRackBlockEntity rack : scan.racks) {
				int rackW = rack.powerDrawWatts(overclocked);
				if (rackW <= 0) {
					rack.clearGridPower();
					continue;
				}
				totalDemandW += rackW;
				if (remainingCap >= rackW) {
					rack.applyGridPower(rackW);
					remainingCap -= rackW;
					deliveredW += rackW;
				} else {
					rack.clearGridPower();
					gridOverload = true;
				}
			}

			// Pull exact delivered Watts across linked generators: free passive cores first, then fuel buffers!
			int toPull = deliveredW;
			int[] genRequests = new int[scan.generators.size()];
			for (int i = 0; i < scan.generators.size() && toPull > 0; i++) {
				int passive = Math.min(toPull, scan.generators.get(i).passiveCoreWatts());
				genRequests[i] += passive;
				toPull -= passive;
			}
			if (toPull > 0) {
				int totalFuelCap = 0;
				for (FiberPowerGeneratorBlockEntity gen : scan.generators) {
					totalFuelCap += gen.availableFuelWatts();
				}
				if (totalFuelCap > 0) {
					int fuelRemaining = toPull;
					for (int i = 0; i < scan.generators.size() && fuelRemaining > 0; i++) {
						int cap = scan.generators.get(i).availableFuelWatts();
						if (cap <= 0) continue;
						int share = (int) Math.min(cap, Math.min(fuelRemaining,
								Math.ceil((double) toPull * cap / totalFuelCap)));
						genRequests[i] += share;
						fuelRemaining -= share;
					}
					for (int i = 0; i < scan.generators.size() && fuelRemaining > 0; i++) {
						int cap = scan.generators.get(i).availableOutputWatts() - genRequests[i];
						if (cap <= 0) continue;
						int extra = Math.min(cap, fuelRemaining);
						genRequests[i] += extra;
						fuelRemaining -= extra;
					}
				}
			}
			for (int i = 0; i < scan.generators.size(); i++) {
				scan.generators.get(i).supplyClusterSecond(serverLevel, genRequests[i]);
			}
		} else {
			for (ServerRackBlockEntity rack : scan.racks) {
				rack.clearGridPower();
			}
			for (FiberPowerGeneratorBlockEntity gen : scan.generators) {
				gen.supplyClusterSecond(serverLevel, 0);
			}
		}

		long totalPoolWs = 0L;
		for (FiberPowerGeneratorBlockEntity gen : scan.generators) {
			totalPoolWs += gen.totalAvailableWattSec();
		}
		int netFuelDrawW = Math.max(0, deliveredW - totalPassiveW);
		terminal.cachedGridDrawWatts = totalDemandW;
		terminal.cachedGridCapWatts = totalGridCapW;
		terminal.cachedGridOverload = gridOverload;
		terminal.cachedGridInfinite = deliveredW > 0 && netFuelDrawW == 0;
		terminal.cachedGridEtaSec = (netFuelDrawW > 0 && totalPoolWs > 0L)
				? (int) Math.min(Integer.MAX_VALUE, totalPoolWs / netFuelDrawW)
				: 0;

		int totalFlops = 0;
		int totalHeatGen = 0;
		int poweredRacks = 0;
		int totalBlades = 0;
		boolean hasSafety = false;
		boolean hasFrontierCore = false;

		TechTreeState techTree = TechTreeState.get(serverLevel);
		int effectiveAiTier = Math.max(terminal.modelTier, techTree.highestAiTier());

		for (ServerRackBlockEntity rack : scan.racks) {
			if (rack.hasSafetyChip()) {
				hasSafety = true;
			}
			if (rack.hasFrontierCore()) {
				hasFrontierCore = true;
			}
			totalBlades += rack.bladeCount();
			if (terminal.killSwitchTicks == 0 && rack.isPowered() && rack.bladeCount() > 0) {
				poweredRacks++;
				totalFlops += rack.baseFlops(effectiveAiTier);
				totalHeatGen += rack.heatOutput();
			}
		}

		if (overclocked) {
			totalFlops *= 2;
			totalHeatGen = (int) Math.round(totalHeatGen * 2.5);
		}

		// AI Thermal Scheduling reduces heat generation by 10%-50% as AI Tiers increase!
		totalHeatGen = (int) Math.round(totalHeatGen * TechTree.aiHeatMultiplier(effectiveAiTier));

		// Biome ambient temperature bonus/penalty!
		float biomeTemp = serverLevel.getBiome(pos).value().getBaseTemperature();
		int ambientBase = biomeTemp <= 0.15f ? 8 : (biomeTemp >= 1.5f ? 38 : 22);
		int totalCooling = 14 + (biomeTemp <= 0.15f ? 18 : 0);

		for (LiquidChillerBlockEntity chiller : scan.chillers) {
			if (poweredRacks > 0) {
				chiller.requestCooling(terminal.currentHeat >= 70);
			}
			totalCooling += chiller.coolingOutput();
		}
		for (BlockPos ctPos : scan.cryoTowers) {
			totalCooling += CryoTowerBlock.coolingAt(serverLevel, ctPos);
		}
		for (BlockPos qcPos : scan.quantumCryos) {
			totalCooling += QuantumCryoBlock.coolingAt(serverLevel, qcPos);
		}

		boolean online = poweredRacks > 0 && totalFlops > 0;
		boolean hasQuantumCryo = !scan.quantumCryos.isEmpty();
		int targetHeat;
		if (!online) {
			targetHeat = ambientBase;
		} else if (hasQuantumCryo && totalCooling > totalHeatGen) {
			int excess = totalCooling - totalHeatGen;
			targetHeat = Mth.clamp(ambientBase - (excess / 8), -196, ambientBase);
		} else {
			targetHeat = Mth.clamp(ambientBase + Math.max(0, totalHeatGen - totalCooling) + Math.min(20, poweredRacks * 2),
					ambientBase, 120);
		}

		if (terminal.currentHeat < targetHeat) {
			terminal.currentHeat = Math.min(targetHeat, terminal.currentHeat + Math.max(2, (targetHeat - terminal.currentHeat) / 4));
		} else if (terminal.currentHeat > targetHeat) {
			terminal.currentHeat = Math.max(targetHeat, terminal.currentHeat - Math.max(3, (terminal.currentHeat - targetHeat) / 3));
		}

		// Sub-Zero Superconducting bonus (2.0x FLOPS when Quantum Cryo cools cluster below 0C!)
		if (online && hasQuantumCryo && terminal.currentHeat < 0) {
			totalFlops *= 2;
		}

		// Exascale Cluster Uplink scaling (+50% FLOPS per Uplink, up to 25x!)
		int uplinks = scan.uplinks.size();
		terminal.cachedUplinks = uplinks;
		if (online && uplinks > 0) {
			double uplinkMult = Math.min(25.0, 1.0 + uplinks * 0.5);
			totalFlops = (int) Math.min(1_000_000_000L, Math.round(totalFlops * uplinkMult));
		}

		// Feed online Compute Points into the world's Computing Tech Tree & decryption cycle buffer!
		if (online) {
			techTree.feedCompute(serverLevel, totalFlops, terminal.modelTier);
			terminal.decryptComputeBuffer = Math.min(5000, terminal.decryptComputeBuffer + totalFlops);
		}

		// Streamlined training progress!
		if (terminal.trainingActive && online && techTree.isAiTrainingUnlocked()
				&& terminal.modelTier < ClusterStats.MAX_MODEL_TIER) {
			int needed = ClusterStats.flopsForNextTier(terminal.modelTier);
			if (totalFlops >= needed) {
				// Faster with more FLOPS; roughly 15-30 seconds per tier so it stays fun!
				int step = Math.max(35, (totalFlops * 45) / Math.max(1, needed));
				terminal.trainingProgress = Math.min(1000, terminal.trainingProgress + step);
				if (terminal.trainingProgress >= 1000) {
					terminal.modelTier++;
					terminal.trainingProgress = 0;
					terminal.trainingActive = false;
					techTree.recordAiTier(serverLevel.getServer(), terminal.modelTier);
					serverLevel.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.9f, 1.15f);
					String tierName = new ClusterStats(totalFlops, terminal.currentHeat, totalCooling, terminal.modelTier,
							0, true, overclocked, hasSafety, poweredRacks, totalBlades, false).modelName();
					for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 48 * 48)) {
						p.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.tier_complete",
								terminal.modelTier, tierName).withStyle(ChatFormatting.GREEN));
					}
				}
				terminal.setChanged();
			}
		}

		// Magic Smoke capacitor blowouts on overclocked meltdown!
		if (online && overclocked && terminal.currentHeat >= ClusterStats.MELTDOWN_TEMP
				&& !scan.racks.isEmpty() && serverLevel.getRandom().nextInt(12) == 0) {
			ServerRackBlockEntity victim = scan.racks.get(serverLevel.getRandom().nextInt(scan.racks.size()));
			if (victim.popMagicSmoke(serverLevel)) {
				for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 48 * 48)) {
					p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.magic_smoke").withStyle(ChatFormatting.GOLD));
				}
			}
		}

		// Rogue AGI check: Tier 5 (or Frontier Core) running online without a Safety Chip!
		boolean rogueRisk = online && !hasSafety && (terminal.modelTier >= ClusterStats.MAX_MODEL_TIER || hasFrontierCore);
		if (rogueRisk && terminal.singularityCooldown == 0) {
			terminal.unguardedFrontierSeconds++;
			if (terminal.unguardedFrontierSeconds == 15) {
				for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 48 * 48)) {
					p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.agi_warning").withStyle(ChatFormatting.RED));
				}
			} else if (terminal.unguardedFrontierSeconds >= 35) {
				terminal.unleashSingularity(serverLevel, null);
			}
		} else {
			terminal.unguardedFrontierSeconds = Math.max(0, terminal.unguardedFrontierSeconds - 1);
		}

		int rackStatus = !online ? 0
				: terminal.currentHeat >= ClusterStats.MELTDOWN_TEMP ? 3
				: terminal.currentHeat >= ClusterStats.OVERHEAT_TEMP ? 2 : 1;

		for (ServerRackBlockEntity rack : scan.racks) {
			rack.applyClusterTelemetry(terminal.currentHeat, rackStatus);
		}
		for (BlockPos cablePos : scan.cables) {
			BlockState cs = serverLevel.getBlockState(cablePos);
			if (cs.is(DataCenters.FIBER_CABLE)) {
				boolean hot = terminal.currentHeat >= ClusterStats.OVERHEAT_TEMP;
				if (cs.getValue(FiberCableBlock.ACTIVE) != online || cs.getValue(FiberCableBlock.HOT) != hot) {
					serverLevel.setBlock(cablePos, cs.setValue(FiberCableBlock.ACTIVE, online).setValue(FiberCableBlock.HOT, hot),
							Block.UPDATE_ALL);
				}
			}
		}
		for (BlockPos ctPos : scan.cryoTowers) {
			BlockState cs = serverLevel.getBlockState(ctPos);
			if (cs.is(DataCenters.CRYO_TOWER) && cs.getValue(CryoTowerBlock.ACTIVE) != online) {
				serverLevel.setBlock(ctPos, cs.setValue(CryoTowerBlock.ACTIVE, online), Block.UPDATE_ALL);
			}
		}
		for (BlockPos qcPos : scan.quantumCryos) {
			BlockState cs = serverLevel.getBlockState(qcPos);
			if (cs.is(DataCenters.QUANTUM_CRYO_CORE) && cs.getValue(QuantumCryoBlock.ACTIVE) != online) {
				serverLevel.setBlock(qcPos, cs.setValue(QuantumCryoBlock.ACTIVE, online), Block.UPDATE_ALL);
			}
		}
		for (BlockPos upPos : scan.uplinks) {
			BlockState cs = serverLevel.getBlockState(upPos);
			if (cs.is(DataCenters.CLUSTER_UPLINK) && cs.getValue(ClusterUplinkBlock.ACTIVE) != online) {
				serverLevel.setBlock(upPos, cs.setValue(ClusterUplinkBlock.ACTIVE, online), Block.UPDATE_ALL);
			}
		}

		terminal.cachedStats = new ClusterStats(
				totalFlops,
				terminal.currentHeat,
				totalCooling,
				terminal.modelTier,
				terminal.trainingProgress / 10,
				online,
				overclocked,
				hasSafety,
				poweredRacks,
				totalBlades,
				rogueRisk
		);

		boolean alert = terminal.cachedStats.isOverheating() || rogueRisk;
		if (state.getValue(ClusterTerminalBlock.ONLINE) != online || state.getValue(ClusterTerminalBlock.ALERT) != alert) {
			serverLevel.setBlock(pos, state.setValue(ClusterTerminalBlock.ONLINE, online).setValue(ClusterTerminalBlock.ALERT, alert),
					Block.UPDATE_ALL);
		}
	}

	private record ScanResult(
			List<ServerRackBlockEntity> racks,
			List<LiquidChillerBlockEntity> chillers,
			List<FiberPowerGeneratorBlockEntity> generators,
			List<BlockPos> cryoTowers,
			List<BlockPos> quantumCryos,
			List<BlockPos> uplinks,
			List<BlockPos> overclockSwitches,
			List<BlockPos> activeOverclockSwitches,
			List<BlockPos> cables
	) {
	}

	private static ScanResult scanCluster(ServerLevel level, BlockPos origin) {
		Set<BlockPos> visited = new HashSet<>();
		Queue<BlockPos> queue = new ArrayDeque<>();
		List<ServerRackBlockEntity> racks = new ArrayList<>();
		List<LiquidChillerBlockEntity> chillers = new ArrayList<>();
		List<FiberPowerGeneratorBlockEntity> generators = new ArrayList<>();
		List<BlockPos> cryoTowers = new ArrayList<>();
		List<BlockPos> quantumCryos = new ArrayList<>();
		List<BlockPos> uplinks = new ArrayList<>();
		List<BlockPos> switches = new ArrayList<>();
		List<BlockPos> activeSwitches = new ArrayList<>();
		List<BlockPos> cables = new ArrayList<>();

		// First: local server-room scan so nearby racks/chillers/switches auto-connect without tedious cabling.
		for (int dx = -ROOM_SCAN_RADIUS; dx <= ROOM_SCAN_RADIUS; dx++) {
			for (int dy = -4; dy <= 6; dy++) {
				for (int dz = -ROOM_SCAN_RADIUS; dz <= ROOM_SCAN_RADIUS; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (isClusterNode(s)) {
						BlockPos imm = p.immutable();
						if (visited.add(imm)) {
							queue.add(imm);
						}
					}
				}
			}
		}

		// Second: follow Fiber Cables and adjacent Data Center blocks to extend across huge server halls.
		while (!queue.isEmpty() && visited.size() < MAX_FIBER_NODES) {
			BlockPos cur = queue.poll();
			BlockState state = level.getBlockState(cur);
			if (state.is(DataCenters.SERVER_RACK) && level.getBlockEntity(cur) instanceof ServerRackBlockEntity rack) {
				racks.add(rack);
			} else if (state.is(DataCenters.LIQUID_CHILLER) && level.getBlockEntity(cur) instanceof LiquidChillerBlockEntity chiller) {
				chillers.add(chiller);
			} else if (state.is(DataCenters.FIBER_POWER_GENERATOR) && level.getBlockEntity(cur) instanceof FiberPowerGeneratorBlockEntity gen) {
				generators.add(gen);
			} else if (state.is(DataCenters.CRYO_TOWER)) {
				cryoTowers.add(cur);
			} else if (state.is(DataCenters.QUANTUM_CRYO_CORE)) {
				quantumCryos.add(cur);
			} else if (state.is(DataCenters.CLUSTER_UPLINK)) {
				uplinks.add(cur);
			} else if (state.is(DataCenters.OVERCLOCK_SWITCH)) {
				switches.add(cur);
				if (state.getValue(OverclockSwitchBlock.POWERED)) {
					activeSwitches.add(cur);
				}
			} else if (state.is(DataCenters.FIBER_CABLE)) {
				cables.add(cur);
			}

			for (Direction dir : Direction.values()) {
				BlockPos next = cur.relative(dir);
				if (!visited.contains(next) && level.isLoaded(next)) {
					BlockState ns = level.getBlockState(next);
					if (isClusterNode(ns)) {
						BlockPos imm = next.immutable();
						visited.add(imm);
						queue.add(imm);
					}
				}
			}
		}

		return new ScanResult(racks, chillers, generators, cryoTowers, quantumCryos, uplinks, switches, activeSwitches, cables);
	}

	private static boolean isClusterNode(BlockState state) {
		return state.is(DataCenters.SERVER_RACK)
				|| state.is(DataCenters.LIQUID_CHILLER)
				|| state.is(DataCenters.FIBER_POWER_GENERATOR)
				|| state.is(DataCenters.CRYO_TOWER)
				|| state.is(DataCenters.QUANTUM_CRYO_CORE)
				|| state.is(DataCenters.CLUSTER_UPLINK)
				|| state.is(DataCenters.OVERCLOCK_SWITCH)
				|| state.is(DataCenters.FIBER_CABLE)
				|| state.is(DataCenters.CLUSTER_TERMINAL);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		modelTier = Mth.clamp(input.getIntOr("model_tier", 0), 0, ClusterStats.MAX_MODEL_TIER);
		trainingProgress = input.getIntOr("training_progress", 0);
		trainingActive = input.getBooleanOr("training_active", false);
		currentHeat = input.getIntOr("heat", 22);
		singularityCooldown = input.getIntOr("singularity_cd", 0);
		decryptComputeBuffer = input.getIntOr("decrypt_compute", 0);
		String owner = input.getStringOr("owner", "");
		if (!owner.isEmpty()) {
			try {
				ownerId = UUID.fromString(owner);
			} catch (IllegalArgumentException ignored) {
				ownerId = null;
			}
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("model_tier", modelTier);
		output.putInt("training_progress", trainingProgress);
		output.putBoolean("training_active", trainingActive);
		output.putInt("heat", currentHeat);
		output.putInt("singularity_cd", singularityCooldown);
		output.putInt("decrypt_compute", decryptComputeBuffer);
		if (ownerId != null) {
			output.putString("owner", ownerId.toString());
		}
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.tomyen.cluster_terminal");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new ClusterTerminalMenu(containerId, inventory, this, data);
	}
}
