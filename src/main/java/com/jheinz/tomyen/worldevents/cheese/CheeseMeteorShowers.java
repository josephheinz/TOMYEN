package com.jheinz.tomyen.worldevents.cheese;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;

/**
 * Rare night-sky Moon Cheese Meteorite falls + {@code /cheesemeteor [player]} operator command.
 */
public final class CheeseMeteorShowers {
	public static final GameRule<Boolean> CHEESE_METEOR_SHOWERS = GameRuleBuilder.forBoolean(true)
			.category(GameRuleCategory.SPAWNING)
			.buildAndRegister(MyMod.id("cheese_meteor_showers"));
	public static final GameRule<Integer> CHEESE_METEOR_CHANCE = GameRuleBuilder.forInteger(3)
			.category(GameRuleCategory.SPAWNING)
			.range(0, 100)
			.buildAndRegister(MyMod.id("cheese_meteor_chance"));

	private static final int CHECK_INTERVAL = 100;
	private static final int CHECKS_PER_NIGHT = 110;
	private static final int MIN_DISTANCE = 56;
	private static final int MAX_DISTANCE = 116;
	private static final int FALL_HEIGHT = 100;
	private static final int WARNING_RANGE = 192;

	private CheeseMeteorShowers() {
	}

	static void initialize() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level.OVERWORLD
					|| level.getGameTime() % CHECK_INTERVAL != 0
					|| !level.getGameRules().get(CHEESE_METEOR_SHOWERS)
					|| !level.isDarkOutside()
					|| level.isRaining()) {
				return;
			}
			float chance = level.getGameRules().get(CHEESE_METEOR_CHANCE) / 100.0f / CHECKS_PER_NIGHT;
			for (ServerPlayer player : level.players()) {
				if (!player.isSpectator() && level.getRandom().nextFloat() < chance) {
					launch(level, player, false);
				}
			}
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("cheesemeteor")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							return runCommand(ctx.getSource(), player);
						})
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> {
									ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
									return runCommand(ctx.getSource(), target);
								}))));
	}

	private static int runCommand(net.minecraft.commands.CommandSourceStack source, ServerPlayer target) {
		if (!(target.level() instanceof ServerLevel level)) {
			return 0;
		}
		if (!launch(level, target, true)) {
			source.sendFailure(Component.translatable("commands.tomyen.cheesemeteor.failed"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("commands.tomyen.cheesemeteor.launched", target.getDisplayName())
				.withStyle(ChatFormatting.GOLD), true);
		return 1;
	}

	/**
	 * Launches a Moon Cheese Meteorite streaking down near {@code player}.
	 * When {@code closeView} is true (from {@code /cheesemeteor}), targets 28-44 blocks ahead of the player so they can
	 * watch it streak across the sky and carve its crater right in front of them.
	 */
	public static boolean launch(ServerLevel level, ServerPlayer player, boolean closeView) {
		RandomSource random = level.getRandom();
		double angle;
		int startDist;
		int minDist;
		if (closeView) {
			double lookRad = Math.toRadians(player.getYRot() + 90.0f);
			angle = lookRad + (random.nextDouble() - 0.5) * 0.5;
			startDist = 30 + random.nextInt(15);
			minDist = 16;
		} else {
			angle = random.nextDouble() * Mth.TWO_PI;
			startDist = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE + 1);
			minDist = MIN_DISTANCE / 2;
		}

		for (int distance = startDist; distance >= minDist; distance = Math.max(minDist - 1, distance / 2)) {
			int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
			int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
			BlockPos target = new BlockPos(x, 0, z);
			if (!level.isPositionEntityTicking(target)) {
				continue;
			}
			Vec3 to = new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5);
			double back = distance * (0.35 + random.nextDouble() * 0.25);
			double side = (random.nextDouble() - 0.5) * (closeView ? 32.0 : 56.0);
			Vec3 from = new Vec3(
					to.x - Math.cos(angle) * back - Math.sin(angle) * side,
					Math.min(level.getMaxY() - 2, to.y + (closeView ? 75.0 : FALL_HEIGHT)),
					to.z - Math.sin(angle) * back + Math.cos(angle) * side);
			if (!level.isPositionEntityTicking(BlockPos.containing(from))) {
				continue;
			}
			level.addFreshEntity(new CheeseMeteorEntity(level, from, to));
			Component warning = Component.translatable("message.tomyen.cheese_meteor_falling").withStyle(ChatFormatting.YELLOW);
			for (ServerPlayer nearby : level.players()) {
				if (nearby.distanceToSqr(from) < WARNING_RANGE * WARNING_RANGE || nearby.distanceToSqr(to) < WARNING_RANGE * WARNING_RANGE) {
					nearby.sendOverlayMessage(warning);
				}
			}
			return true;
		}
		return false;
	}
}
