package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Era-5 Quantum Cryo Core: provides +4,000 cooling (+6,000 next to Blue Ice) and unlocks Sub-Zero Superconducting
 * mode (< 0C), doubling the entire cluster's FLOPS output!
 */
public class QuantumCryoBlock extends Block {
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

	public static final int BASE_COOLING = 4000;
	public static final int BLUE_ICE_COOLING = 6000;

	public QuantumCryoBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
	}

	public static int coolingAt(Level level, BlockPos pos) {
		for (Direction dir : Direction.values()) {
			if (level.getBlockState(pos.relative(dir)).is(Blocks.BLUE_ICE)) {
				return BLUE_ICE_COOLING;
			}
		}
		return BASE_COOLING;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(ACTIVE)) {
			return;
		}
		if (random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.SNOWFLAKE,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9,
					pos.getY() + 0.6 + random.nextDouble() * 0.6,
					pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9,
					0.0, 0.03, 0.0);
			level.addParticle(ParticleTypes.END_ROD,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
					pos.getY() + 0.7,
					pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
					0.0, 0.04, 0.0);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE);
	}
}
