package com.jheinz.tomyen.worldevents.cheese;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Rich buttery golden Moon Cheese Block: gently drifts glowing lunar cheese-dust motes into the air above it.
 */
public class MoonCheeseBlock extends Block {
	private static final DustParticleOptions CHEESE_DUST = new DustParticleOptions(0xF7D348, 0.75f);

	public MoonCheeseBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		super.animateTick(state, level, pos, random);
		if (random.nextInt(5) == 0 && level.getBlockState(pos.above()).isAir()) {
			double x = pos.getX() + 0.15 + random.nextDouble() * 0.7;
			double y = pos.getY() + 1.02 + random.nextDouble() * 0.25;
			double z = pos.getZ() + 0.15 + random.nextDouble() * 0.7;
			level.addParticle(CHEESE_DUST, x, y, z, 0.0, 0.03, 0.0);
		}
	}
}
