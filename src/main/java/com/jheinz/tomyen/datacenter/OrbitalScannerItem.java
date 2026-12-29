package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.tungsten.Tungsten;
import com.jheinz.tomyen.uranium.Uranium;

/**
 * AI Deep-Ground & Orbital Scanner: taps into your linked Data Center cluster to run a Neuralink-style through-wall
 * 3D X-Ray & ESP pulse across huge radii (up to 48m, scaling with FLOPS & AI Tier) for vanilla + TOMYEN ores,
 * Ancient Debris, spawners, loot chests, and hostile mobs/bosses!
 */
public class OrbitalScannerItem extends Item {
	public static final int MODE_ORES = 0;
	public static final int MODE_RARE = 1;
	public static final int MODE_STRUCTURES = 2;
	public static final int MODE_HOSTILES = 3;

	public OrbitalScannerItem(Properties properties) {
		super(properties);
	}

	public static String modeName(int mode) {
		return switch (Math.floorMod(mode, 4)) {
			case MODE_ORES -> "Valuable Ores";
			case MODE_RARE -> "Rare & Ancient Debris";
			case MODE_STRUCTURES -> "Spawners & Loot";
			case MODE_HOSTILES -> "Hostiles & Bosses";
			default -> "Valuable Ores";
		};
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}

		int mode = Math.floorMod(stack.getOrDefault(DataCenters.SCAN_MODE, MODE_ORES), 4);
		if (player.isShiftKeyDown()) {
			mode = (mode + 1) % 4;
			stack.set(DataCenters.SCAN_MODE, mode);
			sp.sendOverlayMessage(Component.literal("AI Scanner Mode: " + modeName(mode)).withStyle(ChatFormatting.AQUA));
			serverLevel.playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
			return InteractionResult.SUCCESS;
		}

		ClusterPos explicit = stack.get(DataCenters.LINKED_TERMINAL);
		ClusterTerminalBlockEntity cluster = explicit != null
				? ClusterRegistry.resolve(serverLevel.getServer(), explicit)
				: ClusterRegistry.forPlayer(sp);
		if (cluster == null || !cluster.stats().isOnline()) {
			sp.sendOverlayMessage(Component.literal("Scanner Offline — Bind a Cluster Terminal or link with Data Linker!")
					.withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}

		ClusterStats stats = cluster.stats();
		int flops = stats.flops();
		int tier = stats.modelTier();
		if (mode == MODE_RARE && (tier < 2 || flops < 500)) {
			sp.sendOverlayMessage(Component.literal("Rare/Debris X-Ray requires AI Tier 2 & 500 FLOPS!").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if ((mode == MODE_STRUCTURES || mode == MODE_HOSTILES) && tier < 1) {
			sp.sendOverlayMessage(Component.literal("Requires AI Tier 1+! Train an AI model in Cluster Terminal.")
					.withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}

		int radius = Math.min(48, 18 + tier * 5 + (flops >= 100_000 ? 10 : flops >= 10_000 ? 6 : flops >= 1_000 ? 3 : 0));
		int maxBlocks = Math.min(450, 120 + tier * 60 + (flops >= 50_000 ? 80 : 0));

		List<Candidate> found = new ArrayList<>();
		BlockPos origin = sp.blockPosition();

		if (mode == MODE_HOSTILES) {
			List<LivingEntity> entities = serverLevel.getEntitiesOfClass(LivingEntity.class,
					new AABB(origin).inflate(radius),
					e -> e != sp && e.isAlive() && (e instanceof Monster || e instanceof RogueMainframeEntity));
			for (LivingEntity e : entities) {
				e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 400, 0, false, false));
				boolean boss = e.getMaxHealth() >= 80.0f || e instanceof RogueMainframeEntity;
				int prio = boss ? 100 : 20;
				int col = boss ? 0xFF2A6D : 0xFF3B4F;
				String name = e.getDisplayName().getString();
				found.add(new Candidate(e.blockPosition(), name, col, prio, e.blockPosition().distSqr(origin)));
			}
		} else {
			int yMin = Math.max(serverLevel.getMinY(), origin.getY() - Math.min(32, radius));
			int yMax = Math.min(serverLevel.getMaxY() - 1, origin.getY() + Math.min(28, radius));
			BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
			int rSq = radius * radius;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (dx * dx + dz * dz > rSq) continue;
					int x = origin.getX() + dx;
					int z = origin.getZ() + dz;
					if (!serverLevel.isLoaded(cursor.set(x, origin.getY(), z))) continue;
					for (int y = yMin; y <= yMax; y++) {
						cursor.set(x, y, z);
						BlockState s = serverLevel.getBlockState(cursor);
						if (s.isAir() || s.is(Blocks.STONE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.NETHERRACK)
								|| s.is(Blocks.DIRT) || s.is(Blocks.WATER) || s.is(Blocks.LAVA)
								|| s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.SAND) || s.is(Blocks.GRAVEL)) {
							continue;
						}
						Candidate hit = classifyBlock(s, cursor, origin, mode);
						if (hit != null) {
							found.add(hit);
						}
					}
				}
			}
		}

		// Sort by highest priority first, then nearest distance; keep FULL ore veins so 3D X-Ray highlights every block!
		found.sort(Comparator.comparingInt(Candidate::priority).reversed().thenComparingDouble(Candidate::distSq));
		List<DataCenterNetworking.ScanHit> pings = new ArrayList<>(Math.min(maxBlocks, found.size()));
		for (int i = 0; i < Math.min(maxBlocks, found.size()); i++) {
			Candidate c = found.get(i);
			pings.add(new DataCenterNetworking.ScanHit(c.pos().immutable(), c.label(), c.color()));
		}

		DataCenterNetworking.sendScannerResults(sp, new DataCenterNetworking.ScannerResults(modeName(mode), radius, flops, pings));
		serverLevel.playSound(null, origin, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.55f, 1.85f);
		sp.sendOverlayMessage(Component.literal("AI X-Ray Pulse [" + modeName(mode) + ", " + radius + "m]: "
				+ pings.size() + " targets locked").withStyle(ChatFormatting.AQUA));
		int cooldown = Math.max(20, 80 - tier * 10 - (flops >= 10_000 ? 15 : 0));
		sp.getCooldowns().addCooldown(stack, cooldown);
		return InteractionResult.SUCCESS;
	}

	private static @Nullable Candidate classifyBlock(BlockState s, BlockPos pos, BlockPos origin, int mode) {
		if (mode == MODE_STRUCTURES) {
			if (s.is(Blocks.END_PORTAL_FRAME)) {
				return new Candidate(pos.immutable(), "End Portal", 0x00FFD5, 100, pos.distSqr(origin));
			}
			if (s.is(Blocks.SPAWNER) || s.is(Blocks.TRIAL_SPAWNER)) {
				return new Candidate(pos.immutable(), "Spawner", 0xFF44FF, 95, pos.distSqr(origin));
			}
			if (s.is(Blocks.VAULT)) {
				return new Candidate(pos.immutable(), "Trial Vault", 0xFFB020, 90, pos.distSqr(origin));
			}
			if (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.BARREL)) {
				return new Candidate(pos.immutable(), "Loot Chest", 0xFFD83D, 60, pos.distSqr(origin));
			}
			return null;
		}
		// Match Neuralink OreScanner exact color palette + include TOMYEN custom ores!
		if (s.is(Blocks.ANCIENT_DEBRIS)) {
			return new Candidate(pos.immutable(), "Ancient Debris", 0xFF6B2B, 100, pos.distSqr(origin));
		}
		if (s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
			return new Candidate(pos.immutable(), "Diamond Ore", 0x4DF5FF, 92, pos.distSqr(origin));
		}
		if (s.is(Uranium.URANIUM_ORES)) {
			return new Candidate(pos.immutable(), "Uranium Ore", 0x9CFF3A, 90, pos.distSqr(origin));
		}
		if (s.is(Tungsten.TUNGSTEN_ORE)) {
			return new Candidate(pos.immutable(), "Tungsten Ore", 0xA8B8D0, 88, pos.distSqr(origin));
		}
		if (s.is(Meteorites.METEORIC_IRON_ORE)) {
			return new Candidate(pos.immutable(), "Meteoric Iron", 0x9C8CFF, 86, pos.distSqr(origin));
		}
		if (s.is(Blocks.EMERALD_ORE) || s.is(Blocks.DEEPSLATE_EMERALD_ORE)) {
			return new Candidate(pos.immutable(), "Emerald Ore", 0x2DFF6A, 85, pos.distSqr(origin));
		}
		if (mode == MODE_RARE) {
			if (s.is(Blocks.BUDDING_AMETHYST)) {
				return new Candidate(pos.immutable(), "Budding Amethyst", 0xCC66FF, 75, pos.distSqr(origin));
			}
			return null;
		}
		if (s.is(BlockTags.GOLD_ORES)) {
			return new Candidate(pos.immutable(), "Gold Ore", 0xFFD83D, 65, pos.distSqr(origin));
		}
		if (s.is(Blocks.LAPIS_ORE) || s.is(Blocks.DEEPSLATE_LAPIS_ORE)) {
			return new Candidate(pos.immutable(), "Lapis Ore", 0x3A66FF, 55, pos.distSqr(origin));
		}
		if (s.is(Blocks.REDSTONE_ORE) || s.is(Blocks.DEEPSLATE_REDSTONE_ORE)) {
			return new Candidate(pos.immutable(), "Redstone Ore", 0xFF2A2A, 50, pos.distSqr(origin));
		}
		if (s.is(BlockTags.IRON_ORES)) {
			return new Candidate(pos.immutable(), "Iron Ore", 0xE8B898, 40, pos.distSqr(origin));
		}
		if (s.is(BlockTags.COPPER_ORES)) {
			return new Candidate(pos.immutable(), "Copper Ore", 0xFF7F3F, 30, pos.distSqr(origin));
		}
		if (s.is(Blocks.NETHER_QUARTZ_ORE)) {
			return new Candidate(pos.immutable(), "Nether Quartz", 0xF2EDE4, 28, pos.distSqr(origin));
		}
		return null;
	}

	private record Candidate(BlockPos pos, String label, int color, int priority, double distSq) {
	}
}
