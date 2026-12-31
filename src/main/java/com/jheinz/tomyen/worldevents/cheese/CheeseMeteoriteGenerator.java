package com.jheinz.tomyen.worldevents.cheese;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Builds Moon Cheese Meteorite crash sites, mirroring {@link com.jheinz.tomyen.meteorite.MeteoriteGenerator}'s
 * exact crater bowl + raised rim + layered geode sphere architecture:
 * <ul>
 * <li>Scorched crater depression ringed by blackstone, basalt, and coarse dirt</li>
 * <li>Outer toasted shell of {@link MoonCheese#CRUSTED_MOON_CHEESE}</li>
 * <li>Rich buttery inner core of {@link MoonCheese#MOON_CHEESE_BLOCK} exposed through a top breach/crack</li>
 * <li>Tiny hollow Swiss-cheese air pockets at the very heart of the core</li>
 * </ul>
 */
public final class CheeseMeteoriteGenerator {
	private static final int WATER = Integer.MIN_VALUE;
	private static final int NO_GROUND = Integer.MIN_VALUE + 1;
	private static final int SURFACE_SEARCH = 48;
	private static final int CLEAR_HEIGHT = 32;
	private static final int SAMPLES = 16;
	private static final int MAX_REACH = 14;

	private static final byte NONE = 0, SHELL = 1, CHEESE = 2, POCKET = 3;

	private CheeseMeteoriteGenerator() {
	}

	/**
	 * Digs a Moon Cheese Meteorite crash site centred on this column, with a cheese geode core of
	 * {@code coreRadius + 0.5} seated in the crater bowl.
	 */
	public static boolean place(WorldGenLevel level, RandomSource random, int x, int z, int craterRadius, int coreRadius, boolean fresh, int flags) {
		OptionalInt base = siteLevel(level, x, z, craterRadius, fresh);
		if (base.isEmpty()) {
			return false;
		}
		int h = base.getAsInt();
		int depth = Math.max(2, Math.round(craterRadius * 0.5f));
		List<BlockPos> floor = dig(level, random, x, z, h, craterRadius, depth, fresh, flags);
		core(level, random, new BlockPos(x, h - depth + 1, z), coreRadius, true, true, flags);
		ejecta(level, random, x, z, craterRadius, fresh, flags);
		if (fresh) {
			for (BlockPos pos : floor) {
				BlockPos above = pos.above();
				if (random.nextFloat() < 0.08f && level.getBlockState(above).isAir()) {
					level.setBlock(above, BaseFireBlock.getState(level, above), flags);
				}
			}
		}
		return true;
	}

	/** Places just the Moon Cheese geode core on the surface without digging (used when mobGriefing is off). */
	public static void placeCoreOnly(WorldGenLevel level, RandomSource random, int x, int z, int coreRadius, int flags) {
		int g = ground(level, x, z);
		if (g != WATER && g != NO_GROUND) {
			core(level, random, new BlockPos(x, g + 1, z), coreRadius, true, false, flags);
		}
	}

	private static OptionalInt siteLevel(WorldGenLevel level, int x, int z, int radius, boolean anySlope) {
		int centre = ground(level, x, z);
		if (centre == WATER || centre == NO_GROUND) {
			return OptionalInt.empty();
		}
		int min = centre, max = centre, sum = centre, count = 1;
		for (int i = 0; i < SAMPLES; i++) {
			double angle = i * Mth.TWO_PI / SAMPLES;
			double r = i % 2 == 0 ? radius + 1 : radius * 0.5;
			int g = ground(level, x + (int) Math.round(Math.cos(angle) * r), z + (int) Math.round(Math.sin(angle) * r));
			if (g == WATER || g == NO_GROUND && !anySlope) {
				return OptionalInt.empty();
			}
			if (g == NO_GROUND) {
				continue;
			}
			min = Math.min(min, g);
			max = Math.max(max, g);
			if (i % 2 == 0) {
				sum += g;
				count++;
			}
		}
		if (!anySlope && max - min > radius * 3 / 2) {
			return OptionalInt.empty();
		}
		return OptionalInt.of(Math.round((float) sum / count));
	}

	private static List<BlockPos> dig(WorldGenLevel level, RandomSource random, int x, int z, int h, int radius, int depth, boolean fresh, int flags) {
		int rimWidth = Math.max(2, radius / 3);
		int rimHeight = radius >= 6 ? 2 : 1;
		int reach = Math.min(MAX_REACH, radius + rimWidth + 3);
		double phase2 = random.nextDouble() * Mth.TWO_PI, phase3 = random.nextDouble() * Mth.TWO_PI;
		double lobe2 = 0.04 + random.nextDouble() * 0.06, lobe3 = random.nextDouble() * 0.05;
		List<BlockPos> floor = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				double dist = Math.sqrt(dx * dx + dz * dz);
				if (dist > reach + 0.5) {
					continue;
				}
				double theta = Math.atan2(dz, dx);
				double edge = radius * (1.0 + lobe2 * Math.sin(2 * theta + phase2) + lobe3 * Math.sin(3 * theta + phase3));
				double d = dist / edge;
				int cx = x + dx, cz = z + dz;
				int g = ground(level, cx, cz);
				if (g == WATER || g == NO_GROUND) {
					continue;
				}
				if (d <= 1.0) {
					int floorY = h - (int) Math.round(depth * (1.0 - d * d));
					int top = Math.max(g, level.getHeight(Heightmap.Types.WORLD_SURFACE, cx, cz) - 1);
					for (int y = floorY + 1; y <= Math.min(top, floorY + CLEAR_HEIGHT); y++) {
						pos.set(cx, y, cz);
						if (!level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
						}
					}
					for (int y = g + 1; y < floorY; y++) {
						level.setBlock(pos.set(cx, y, cz), underlayer(random), flags);
					}
					level.setBlock(pos.set(cx, floorY, cz), floorBlock(random, d, fresh), flags);
					level.setBlock(pos.set(cx, floorY - 1, cz), underlayer(random), flags);
					if (random.nextBoolean() && level.getBlockState(pos.set(cx, floorY - 2, cz)).isSolid()) {
						level.setBlock(pos, underlayer(random), flags);
					}
					floor.add(new BlockPos(cx, floorY, cz));
				} else {
					double t = (dist - edge) / rimWidth;
					clearDebris(level, cx, g + 1, cz, flags);
					if (t <= 1.0) {
						int raise = (int) Math.round(rimHeight * (1.0 - t) + random.nextFloat() * 0.6 - 0.3);
						BlockState fill = bared(level.getBlockState(pos.set(cx, g, cz)));
						for (int i = 1; i <= raise; i++) {
							level.setBlock(pos.set(cx, g + i, cz),
									i == raise ? rimTop(random) : random.nextFloat() < 0.6f ? fill : underlayer(random), flags);
						}
						if (raise <= 0 && random.nextFloat() < 0.6f) {
							level.setBlock(pos.set(cx, g, cz), rimTop(random), flags);
						}
					} else if (random.nextFloat() < 0.45 * (1.0 - (t - 1.0) * rimWidth / 3.0)) {
						pos.set(cx, g, cz);
						if (isSoil(level.getBlockState(pos))) {
							level.setBlock(pos, random.nextFloat() < 0.7f ? Blocks.COARSE_DIRT.defaultBlockState() : rimTop(random), flags);
						}
					}
				}
			}
		}
		return floor;
	}

	/**
	 * Layered Moon Cheese geode sphere:
	 * <ul>
	 * <li>Outer toasted crust of {@link MoonCheese#CRUSTED_MOON_CHEESE}</li>
	 * <li>Rich inner core of {@link MoonCheese#MOON_CHEESE_BLOCK}</li>
	 * <li>When {@code crack} is true, the top-side crust splits open so glowing golden Moon Cheese blocks peek out</li>
	 * <li>Tiny Swiss-cheese air pockets scattered in the innermost heart</li>
	 * </ul>
	 */
	private static void core(WorldGenLevel level, RandomSource random, BlockPos centre, int radius, boolean crack, boolean carve, int flags) {
		double outer = radius + 0.5;
		int n = (int) Math.ceil(outer);
		double p1 = random.nextDouble() * Mth.TWO_PI, p2 = random.nextDouble() * Mth.TWO_PI;
		double breachAngle = random.nextDouble() * Mth.TWO_PI;
		double bx = Math.cos(breachAngle), bz = Math.sin(breachAngle);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -n; dx <= n; dx++) {
			for (int dy = -n; dy <= n; dy++) {
				for (int dz = -n; dz <= n; dz++) {
					double dist = Math.sqrt(dx * dx + dy * 1.12 * dy * 1.12 + dz * dz);
					double e = dist;
					if (dist > 0) {
						e += 0.28 * Math.sin(3.0 * dx / dist + p1) * Math.cos(2.0 * dz / dist + p2)
								+ 0.14 * Math.sin(2.5 * dy / dist + p1);
					}
					if (e > outer) {
						continue;
					}
					byte layer;
					if (e > outer - 1.15) {
						layer = SHELL;
					} else if (e <= outer - 2.65 && random.nextFloat() < 0.35f) {
						layer = POCKET;
					} else {
						layer = CHEESE;
					}
					// Expose a golden wedge of pure Moon Cheese peeking out of the upper shell (matches V2 concept!)
					if (crack && layer == SHELL && dy >= 1 && dx * bx + dz * bz > 0.2 && Math.abs(-dx * bz + dz * bx) < 1.35) {
						layer = (dy >= n - 1 && dist > outer - 0.65) ? POCKET : CHEESE;
					}
					pos.setWithOffset(centre, dx, dy, dz);
					if (!carve && !level.getBlockState(pos).canBeReplaced()) {
						continue;
					}
					BlockState state = switch (layer) {
						case SHELL -> (random.nextFloat() < 0.08f ? MoonCheese.MOON_CHEESE_BLOCK : MoonCheese.CRUSTED_MOON_CHEESE).defaultBlockState();
						case CHEESE -> MoonCheese.MOON_CHEESE_BLOCK.defaultBlockState();
						default -> Blocks.AIR.defaultBlockState();
					};
					level.setBlock(pos, state, flags);
				}
			}
		}
	}

	private static void ejecta(WorldGenLevel level, RandomSource random, int x, int z, int radius, boolean fresh, int flags) {
		int count = radius + random.nextInt(radius + 1);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			double dist = Math.min(MAX_REACH, radius * (1.15 + random.nextDouble() * 0.75));
			int ex = x + (int) Math.round(Math.cos(angle) * dist), ez = z + (int) Math.round(Math.sin(angle) * dist);
			int g = ground(level, ex, ez);
			if (g == WATER || g == NO_GROUND) {
				continue;
			}
			int pile = random.nextFloat() < 0.3f ? 2 : 1;
			for (int j = 1; j <= pile; j++) {
				pos.set(ex, g + j, ez);
				if (!level.getBlockState(pos).canBeReplaced()) {
					break;
				}
				level.setBlock(pos, debris(random, fresh), flags);
			}
			pos.move(Direction.UP);
			if (level.getBlockState(pos).canBeReplaced() && !level.getBlockState(pos).isAir()) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
			}
		}
	}

	private static int ground(WorldGenLevel level, int x, int z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
		for (int i = 0; i < SURFACE_SEARCH && pos.getY() > level.getMinY(); i++, pos.move(Direction.DOWN)) {
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty() || state.is(BlockTags.ICE)) {
				return WATER;
			}
			if (state.isSolid() && !isDebris(state)) {
				return pos.getY();
			}
		}
		return NO_GROUND;
	}

	private static boolean isDebris(BlockState state) {
		return state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.REPLACEABLE_BY_TREES)
				|| state.is(Blocks.CACTUS) || state.is(Blocks.BAMBOO) || state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)
				|| state.is(Blocks.BEE_NEST) || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.RED_MUSHROOM_BLOCK)
				|| state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.SNOW);
	}

	private static void clearDebris(WorldGenLevel level, int x, int fromY, int z, int flags) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = fromY; y < fromY + CLEAR_HEIGHT; y++) {
			BlockState state = level.getBlockState(pos.set(x, y, z));
			if (state.isAir()) {
				continue;
			}
			if (!isDebris(state) || !state.getFluidState().isEmpty()) {
				return;
			}
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
		}
	}

	private static boolean isSoil(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(BlockTags.TERRACOTTA) || state.is(Blocks.SNOW_BLOCK);
	}

	private static BlockState bared(BlockState ground) {
		if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.MOSS_BLOCK)
				|| !isSoil(ground)) {
			return Blocks.DIRT.defaultBlockState();
		}
		return ground;
	}

	private static BlockState floorBlock(RandomSource random, double d, boolean fresh) {
		float r = random.nextFloat();
		if (d < 0.75) {
			return (r < (fresh ? 0.18f : 0.08f) ? Blocks.MAGMA_BLOCK : r < 0.48f ? Blocks.BLACKSTONE : r < 0.72f ? Blocks.BASALT
					: r < 0.88f ? Blocks.SMOOTH_BASALT : Blocks.COARSE_DIRT).defaultBlockState();
		}
		return (r < 0.32f ? Blocks.BLACKSTONE : r < 0.48f ? Blocks.BASALT
				: r < 0.62f ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
	}

	private static BlockState underlayer(RandomSource random) {
		float r = random.nextFloat();
		return (r < 0.45f ? Blocks.BLACKSTONE : r < 0.8f ? Blocks.COARSE_DIRT : Blocks.TUFF).defaultBlockState();
	}

	private static BlockState rimTop(RandomSource random) {
		float r = random.nextFloat();
		return (r < 0.48f ? Blocks.COARSE_DIRT : r < 0.66f ? Blocks.GRAVEL : r < 0.80f ? Blocks.BLACKSTONE
				: r < 0.92f ? Blocks.BASALT : MoonCheese.CRUSTED_MOON_CHEESE).defaultBlockState();
	}

	private static BlockState debris(RandomSource random, boolean fresh) {
		float r = random.nextFloat();
		if (fresh && r < 0.08f) {
			return Blocks.MAGMA_BLOCK.defaultBlockState();
		}
		return (r < 0.48f ? MoonCheese.CRUSTED_MOON_CHEESE : r < 0.72f ? Blocks.BLACKSTONE
				: r < 0.86f ? Blocks.BASALT : Blocks.COARSE_DIRT).defaultBlockState();
	}
}
