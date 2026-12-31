package com.jheinz.tomyen.worldevents.cheese;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Surface worldgen feature for rare Moon Cheese Meteorite crash sites (counterpart of
 * {@link com.jheinz.tomyen.meteorite.MeteoriteCrashSiteFeature}).
 */
public record CheeseMeteoriteCrashSiteFeature(IntProvider craterRadius, IntProvider coreRadius) implements Feature {
	public static final MapCodec<CheeseMeteoriteCrashSiteFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			IntProviders.codec(3, 8).fieldOf("crater_radius").forGetter(CheeseMeteoriteCrashSiteFeature::craterRadius),
			IntProviders.codec(2, 5).fieldOf("core_radius").forGetter(CheeseMeteoriteCrashSiteFeature::coreRadius))
			.apply(i, CheeseMeteoriteCrashSiteFeature::new));

	@Override
	public MapCodec<CheeseMeteoriteCrashSiteFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		int core = coreRadius.sample(random);
		int crater = Math.max(craterRadius.sample(random), core + 2);
		return CheeseMeteoriteGenerator.place(level, random, origin.getX(), origin.getZ(), crater, core, false, Block.UPDATE_CLIENTS);
	}
}
