package com.jheinz.tomyen.datacenter;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * AI Base Overclock & World Controller BlockEntity:
 * <ul>
 *   <li><b>Mob Suppression Field</b> (200+ FLOPS): despawns natural unnamed non-boss hostiles in 24..96m radius!</li>
 *   <li><b>Base Tick Accelerator</b> (500+ FLOPS): speeds up nearby crops, saplings, furnaces & brewing stands up to 12x!</li>
 *   <li><b>Weather Lock</b> (1,000+ FLOPS, AI Tier 2+): Free / Clear / Rain / Thunder!</li>
 *   <li><b>Time Lock</b> (2,500+ FLOPS, AI Tier 3+): Free / Noon / Midnight!</li>
 * </ul>
 */
public class WorldControllerBlockEntity extends BlockEntity implements MenuProvider {
	public static final int DATA_FLOPS_LOW = 0;
	public static final int DATA_FLOPS_HIGH = 1;
	public static final int DATA_TIER = 2;
	public static final int DATA_SUPPRESS = 3;
	public static final int DATA_ACCEL = 4;
	public static final int DATA_WEATHER = 5; // 0=Free, 1=Clear, 2=Rain, 3=Thunder
	public static final int DATA_TIME = 6;    // 0=Free, 1=Noon, 2=Midnight
	public static final int DATA_COUNT = 7;

	private boolean suppressMobs = true;
	private boolean accelerateTicks = true;
	private int weatherMode;
	private int timeMode;

	private int cachedFlops;
	private int cachedTier;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case DATA_FLOPS_LOW -> cachedFlops & 0x7FFF;
				case DATA_FLOPS_HIGH -> (cachedFlops >>> 15) & 0x7FFF;
				case DATA_TIER -> cachedTier;
				case DATA_SUPPRESS -> suppressMobs ? 1 : 0;
				case DATA_ACCEL -> accelerateTicks ? 1 : 0;
				case DATA_WEATHER -> weatherMode;
				case DATA_TIME -> timeMode;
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

	public WorldControllerBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.WORLD_CONTROLLER_ENTITY, pos, state);
	}

	public static int suppressionRadius(int flops, int tier) {
		return Math.min(96, 24 + tier * 10 + (flops >= 100_000 ? 22 : flops >= 10_000 ? 14 : flops >= 2_000 ? 8 : 0));
	}

	public static int accelMultiplier(int flops, int tier) {
		return Math.min(12, 2 + tier + (flops >= 100_000 ? 5 : flops >= 20_000 ? 3 : flops >= 3_000 ? 1 : 0));
	}

	public void toggleSuppress(ServerPlayer player) {
		suppressMobs = !suppressMobs;
		setChanged();
		player.sendOverlayMessage(Component.literal("Mob Suppression: " + (suppressMobs ? "ENABLED" : "OFF"))
				.withStyle(suppressMobs ? ChatFormatting.GREEN : ChatFormatting.GRAY));
	}

	public void toggleAccel(ServerPlayer player) {
		accelerateTicks = !accelerateTicks;
		setChanged();
		player.sendOverlayMessage(Component.literal("Base Tick Accelerator: " + (accelerateTicks ? "ENABLED" : "OFF"))
				.withStyle(accelerateTicks ? ChatFormatting.AQUA : ChatFormatting.GRAY));
	}

	public void cycleWeather(ServerPlayer player) {
		weatherMode = (weatherMode + 1) % 4;
		setChanged();
		String name = switch (weatherMode) {
			case 1 -> "LOCK CLEAR";
			case 2 -> "LOCK RAIN";
			case 3 -> "LOCK THUNDER";
			default -> "FREE";
		};
		player.sendOverlayMessage(Component.literal("Weather Control: " + name).withStyle(ChatFormatting.YELLOW));
	}

	public void cycleTime(ServerPlayer player) {
		timeMode = (timeMode + 1) % 3;
		setChanged();
		String name = switch (timeMode) {
			case 1 -> "LOCK NOON";
			case 2 -> "LOCK MIDNIGHT";
			default -> "FREE";
		};
		player.sendOverlayMessage(Component.literal("Solar Time Control: " + name).withStyle(ChatFormatting.GOLD));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, WorldControllerBlockEntity ctrl) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		long time = serverLevel.getGameTime();
		if (time % 20 == 0) {
			ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 48.0);
			boolean online = cluster != null && cluster.stats().isOnline();
			ctrl.cachedFlops = online ? cluster.stats().flops() : 0;
			ctrl.cachedTier = online ? cluster.stats().modelTier() : 0;
			boolean active = online && ctrl.cachedFlops >= 200
					&& (ctrl.suppressMobs || ctrl.accelerateTicks || ctrl.weatherMode > 0 || ctrl.timeMode > 0);
			if (state.getValue(WorldControllerBlock.ACTIVE) != active) {
				level.setBlock(pos, state.setValue(WorldControllerBlock.ACTIVE, active), Block.UPDATE_ALL);
			}
		}

		int flops = ctrl.cachedFlops;
		int tier = ctrl.cachedTier;
		if (flops < 200) {
			return;
		}

		// 1. Hostile Mob Spawn Suppression Field
		if (ctrl.suppressMobs && time % 10 == 0) {
			int radius = suppressionRadius(flops, tier);
			List<Monster> hostiles = serverLevel.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(radius),
					m -> m.isAlive() && !m.hasCustomName() && !m.isPersistenceRequired()
							&& m.getMaxHealth() < 80.0f && !(m instanceof RogueMainframeEntity));
			int removed = 0;
			for (Monster m : hostiles) {
				if (removed >= 12) break;
				serverLevel.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 1.0, m.getZ(), 4, 0.2, 0.4, 0.2, 0.02);
				m.discard();
				removed++;
			}
		}

		// 2. Base Tick Accelerator (crops, saplings, furnaces, brewing stands)
		if (ctrl.accelerateTicks && flops >= 500 && time % 5 == 0) {
			int r = Math.min(24, 10 + tier * 2);
			int bonus = accelMultiplier(flops, tier);
			// Accelerate random crops/saplings/cane/bamboo around the controller
			int cropSamples = bonus * 10;
			for (int i = 0; i < cropSamples; i++) {
				int dx = serverLevel.getRandom().nextInt(r * 2 + 1) - r;
				int dy = serverLevel.getRandom().nextInt(7) - 3;
				int dz = serverLevel.getRandom().nextInt(r * 2 + 1) - r;
				BlockPos p = pos.offset(dx, dy, dz);
				if (!serverLevel.isLoaded(p)) continue;
				BlockState bs = serverLevel.getBlockState(p);
				Block b = bs.getBlock();
				if (b instanceof CropBlock || b instanceof SaplingBlock || b instanceof SugarCaneBlock
						|| b instanceof BambooStalkBlock || b instanceof NetherWartBlock) {
					bs.randomTick(serverLevel, p, serverLevel.getRandom());
					if (serverLevel.getRandom().nextInt(8) == 0) {
						serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
								1, 0.2, 0.2, 0.2, 0.01);
					}
				}
			}
			// Accelerate furnaces & brewing stands within 10 blocks
			int mr = Math.min(12, 6 + tier);
			for (int dx = -mr; dx <= mr; dx++) {
				for (int dy = -3; dy <= 3; dy++) {
					for (int dz = -mr; dz <= mr; dz++) {
						BlockPos p = pos.offset(dx, dy, dz);
						if (!serverLevel.isLoaded(p)) continue;
						BlockEntity be = serverLevel.getBlockEntity(p);
						if (be instanceof AbstractFurnaceBlockEntity furnace) {
							BlockState bs = serverLevel.getBlockState(p);
							for (int k = 0; k < bonus; k++) {
								AbstractFurnaceBlockEntity.serverTick(serverLevel, p, bs, furnace);
							}
						} else if (be instanceof BrewingStandBlockEntity stand) {
							BlockState bs = serverLevel.getBlockState(p);
							for (int k = 0; k < bonus; k++) {
								BrewingStandBlockEntity.serverTick(serverLevel, p, bs, stand);
							}
						}
					}
				}
			}
		}

		// 3. Weather Lock (AI Tier 2+, 1,000+ FLOPS)
		if (ctrl.weatherMode > 0 && tier >= 2 && flops >= 1000 && time % 40 == 0) {
			MinecraftServer server = serverLevel.getServer();
			ServerLevel overworld = server.overworld();
			switch (ctrl.weatherMode) {
				case 1 -> {
					if (overworld.isRaining() || overworld.isThundering()) {
						server.setWeatherParameters(12000, 0, false, false);
					}
				}
				case 2 -> {
					if (!overworld.isRaining() || overworld.isThundering()) {
						server.setWeatherParameters(0, 12000, true, false);
					}
				}
				case 3 -> {
					if (!overworld.isThundering()) {
						server.setWeatherParameters(0, 12000, true, true);
					}
				}
			}
		}

		// 4. Time Lock (AI Tier 3+, 2,500+ FLOPS)
		if (ctrl.timeMode > 0 && tier >= 3 && flops >= 2500 && time % 20 == 0) {
			MinecraftServer server = serverLevel.getServer();
			Holder<WorldClock> clock = server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK)
					.getOrThrow(WorldClocks.OVERWORLD);
			long dayTime = server.clockManager().getInstance(clock).totalTicks();
			long targetTime = ctrl.timeMode == 1 ? 6000L : 18000L;
			long currentOfDay = Math.floorMod(dayTime, 24000L);
			if (Math.abs(currentOfDay - targetTime) > 100L) {
				server.clockManager().setTotalTicks(clock, dayTime - currentOfDay + targetTime);
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		suppressMobs = input.getIntOr("suppress_mobs", 1) != 0;
		accelerateTicks = input.getIntOr("accel_ticks", 1) != 0;
		weatherMode = input.getIntOr("weather_mode", 0);
		timeMode = input.getIntOr("time_mode", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("suppress_mobs", suppressMobs ? 1 : 0);
		output.putInt("accel_ticks", accelerateTicks ? 1 : 0);
		output.putInt("weather_mode", weatherMode);
		output.putInt("time_mode", timeMode);
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.tomyen.world_controller");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new WorldControllerMenu(containerId, inventory, this, data);
	}
}
