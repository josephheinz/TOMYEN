package com.jheinz.tomyen.worldevents.fishrain;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fishing.fish.Fishes;

/**
 * Raining Fish: a rare Overworld rain event (~6% chance when rain begins, lasting 2-4 minutes) where fish tumble out
 * of the rainclouds and can be snagged mid-air with any fishing rod!
 * <p>
 * Operator commands: {@code /fishrain start [seconds]} and {@code /fishrain stop}.
 */
public final class RainingFish {
	public static final EntityType<SkyFishEntity> SKY_FISH = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id("sky_fish")),
			EntityType.Builder.<SkyFishEntity>of(SkyFishEntity::new, MobCategory.MISC)
					.noLootTable()
					.noSave()
					.sized(0.6f, 0.5f)
					.clientTrackingRange(8)
					.updateInterval(2)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id("sky_fish"))));

	/** ~6% chance when a rain storm begins. */
	private static final float START_CHANCE = 0.06f;
	/** 2 to 4 minutes (2400 - 4800 ticks). */
	private static final int MIN_DURATION_TICKS = 2400;
	private static final int MAX_DURATION_TICKS = 4800;
	private static final int DEFAULT_COMMAND_SECONDS = 180;
	private static final int SPAWN_INTERVAL_TICKS = 20;
	private static final int MAX_NEARBY_SKY_FISH = 16;

	private static final List<Item> COMMON_POOL = List.of(
			Items.COD,
			Items.SALMON,
			Items.TROPICAL_FISH,
			Items.PUFFERFISH,
			Fishes.BROOK_TROUT,
			Fishes.MUD_CATFISH,
			Fishes.PIKE,
			Fishes.MACKEREL,
			Fishes.PARROTFISH,
			Fishes.LARGEMOUTH_BASS,
			Fishes.BLUEGILL,
			Fishes.YELLOW_PERCH,
			Fishes.WALLEYE,
			Fishes.CRAPPIE,
			Fishes.RED_SNAPPER,
			Fishes.FLOUNDER,
			Fishes.MAHI_MAHI,
			Fishes.FISH_FISH);

	private static final List<Item> RARE_POOL = List.of(
			Fishes.SWORDFISH,
			Fishes.ANGLERFISH,
			Fishes.GLOWFIN_TETRA,
			Fishes.ICE_CHAR,
			Fishes.BOG_EEL,
			Fishes.STURGEON,
			Fishes.TUNA,
			Fishes.BARRACUDA,
			Fishes.PIXIE_MINNOW,
			Fishes.COMETFISH,
			Fishes.STARLIT_GAR,
			Fishes.MOONSCALE_KOI);

	private static boolean wasRaining;
	private static int activeTicksRemaining;
	private static int rainReCheckCooldown;

	private RainingFish() {
	}

	public static boolean isActive() {
		return activeTicksRemaining > 0;
	}

	public static void initialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> resetState());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> resetState());

		ServerTickEvents.END_LEVEL_TICK.register(RainingFish::tickOverworld);

		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("fishrain")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("start")
								.executes(ctx -> startCommand(ctx.getSource(), DEFAULT_COMMAND_SECONDS))
								.then(Commands.argument("seconds", IntegerArgumentType.integer(5, 1200))
										.executes(ctx -> startCommand(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds")))))
						.then(Commands.literal("stop")
								.executes(ctx -> stopCommand(ctx.getSource())))));
	}

	private static void resetState() {
		wasRaining = false;
		activeTicksRemaining = 0;
		rainReCheckCooldown = 0;
	}

	private static int startCommand(CommandSourceStack source, int seconds) {
		ServerLevel overworld = source.getServer().overworld();
		int durationTicks = seconds * 20;
		if (!overworld.isRaining()) {
			source.getServer().setWeatherParameters(0, Math.max(durationTicks + 200, 6000), true, false);
		}
		startEvent(overworld, durationTicks);
		source.sendSuccess(() -> Component.translatable("commands.tomyen.fishrain.started", seconds)
				.withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	private static int stopCommand(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		if (activeTicksRemaining <= 0) {
			source.sendFailure(Component.translatable("commands.tomyen.fishrain.not_active"));
			return 0;
		}
		stopEvent(overworld, true);
		source.sendSuccess(() -> Component.translatable("commands.tomyen.fishrain.stopped")
				.withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	public static void startEvent(ServerLevel overworld, int durationTicks) {
		boolean alreadyActive = activeTicksRemaining > 0;
		activeTicksRemaining = Math.max(activeTicksRemaining, durationTicks);
		wasRaining = true;
		if (!alreadyActive) {
			Component announce = Component.translatable("message.tomyen.raining_fish.start").withStyle(ChatFormatting.AQUA);
			for (ServerPlayer player : overworld.players()) {
				player.sendSystemMessage(announce);
				overworld.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.55f, 1.35f);
				overworld.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 1.0f, 0.85f);
			}
		}
	}

	public static void stopEvent(ServerLevel overworld, boolean announceEnd) {
		activeTicksRemaining = 0;
		if (announceEnd) {
			Component endMsg = Component.translatable("message.tomyen.raining_fish.end").withStyle(ChatFormatting.GRAY);
			for (ServerPlayer player : overworld.players()) {
				player.sendOverlayMessage(endMsg);
			}
		}
	}

	private static void tickOverworld(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		boolean raining = level.isRaining();

		if (activeTicksRemaining > 0) {
			if (!raining) {
				stopEvent(level, true);
				wasRaining = false;
				return;
			}
			activeTicksRemaining--;
			if (activeTicksRemaining == 0) {
				stopEvent(level, true);
				return;
			}
			if (level.getGameTime() % SPAWN_INTERVAL_TICKS == 0) {
				spawnRainFish(level);
			}
		} else if (raining) {
			if (!wasRaining) {
				// New rain storm started: ~6% chance for Raining Fish!
				rainReCheckCooldown = 6000;
				if (!level.players().isEmpty() && level.getRandom().nextFloat() < START_CHANCE) {
					int duration = MIN_DURATION_TICKS + level.getRandom().nextInt(MAX_DURATION_TICKS - MIN_DURATION_TICKS + 1);
					startEvent(level, duration);
				}
			} else if (--rainReCheckCooldown <= 0) {
				rainReCheckCooldown = 6000;
				if (!level.players().isEmpty() && level.getRandom().nextFloat() < START_CHANCE * 0.35f) {
					int duration = MIN_DURATION_TICKS + level.getRandom().nextInt(MAX_DURATION_TICKS - MIN_DURATION_TICKS + 1);
					startEvent(level, duration);
				}
			}
		}
		wasRaining = raining;
	}

	private static void spawnRainFish(ServerLevel level) {
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			int nearbyCount = level.getEntitiesOfClass(SkyFishEntity.class, player.getBoundingBox().inflate(36.0)).size();
			if (nearbyCount >= MAX_NEARBY_SKY_FISH) {
				continue;
			}
			int count = random.nextFloat() < 0.45f ? 2 : 1;
			for (int i = 0; i < count; i++) {
				double angle = random.nextDouble() * Mth.TWO_PI;
				double dist = 3.5 + random.nextDouble() * 14.5;
				double sx = player.getX() + Math.cos(angle) * dist;
				double sz = player.getZ() + Math.sin(angle) * dist;
				double sy = Math.min(level.getMaxY() - 2, player.getY() + 22.0 + random.nextDouble() * 12.0);
				BlockPos spawnPos = BlockPos.containing(sx, sy, sz);
				if (!level.isLoaded(spawnPos) || !level.canSeeSky(spawnPos) || !level.getBlockState(spawnPos).isAir()) {
					continue;
				}
				ItemStack fish = rollFish(random);
				level.addFreshEntity(new SkyFishEntity(level, sx, sy, sz, fish));
			}
		}
	}

	public static ItemStack rollFish(RandomSource random) {
		if (random.nextFloat() < 0.22f) {
			return new ItemStack(RARE_POOL.get(random.nextInt(RARE_POOL.size())));
		}
		return new ItemStack(COMMON_POOL.get(random.nextInt(COMMON_POOL.size())));
	}
}
