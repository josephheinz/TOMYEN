package com.jheinz.tomyen.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Drinks nearby water source blocks to bank chilled coolant for its parent Data Center cluster.
 * Each source block consumed stores {@link #COOLANT_PER_BLOCK} cooling ticks; while coolant > 0 the chiller delivers
 * strong cooling power and vents steam plumes.
 */
public class LiquidChillerBlockEntity extends BlockEntity {
	public static final int BASE_AIR_COOLING = 10;
	public static final int LIQUID_COOLING = 42;
	private static final int COOLANT_PER_BLOCK = 240;
	private static final int MAX_COOLANT = 960;
	private static final int DRINK_RADIUS = 10;

	private int coolantTicks;
	private int scanCooldown;
	private boolean coolingLoad;

	public LiquidChillerBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.LIQUID_CHILLER_ENTITY, pos, state);
	}

	public int iceMultiplier() {
		if (level == null) {
			return 1;
		}
		int best = 1;
		for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
			BlockState ns = level.getBlockState(worldPosition.relative(dir));
			if (ns.is(Blocks.BLUE_ICE)) {
				return 5;
			} else if (ns.is(Blocks.PACKED_ICE)) {
				best = Math.max(best, 3);
			} else if (ns.is(Blocks.ICE)) {
				best = Math.max(best, 2);
			}
		}
		return best;
	}

	public int coolingOutput() {
		int base = coolantTicks > 0 ? LIQUID_COOLING : BASE_AIR_COOLING;
		return base * iceMultiplier();
	}

	public int coolantTicks() {
		return coolantTicks;
	}

	/** Called by the parent ClusterTerminal each second when the cluster is running and needs cooling. */
	public void requestCooling(boolean highHeat) {
		this.coolingLoad = true;
		if (coolantTicks > 0) {
			coolantTicks = Math.max(0, coolantTicks - (highHeat ? 25 : 12));
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, LiquidChillerBlockEntity chiller) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (chiller.scanCooldown > 0) {
			chiller.scanCooldown--;
		}
		if (chiller.coolingLoad && chiller.coolantTicks < MAX_COOLANT - COOLANT_PER_BLOCK && chiller.scanCooldown == 0) {
			chiller.scanCooldown = 40;
			if (chiller.drinkNearestWater(serverLevel, pos)) {
				chiller.coolantTicks = Math.min(MAX_COOLANT, chiller.coolantTicks + COOLANT_PER_BLOCK);
				chiller.setChanged();
			}
		}
		boolean active = chiller.coolingLoad && chiller.coolantTicks > 0;
		if (state.getValue(LiquidChillerBlock.ACTIVE) != active) {
			level.setBlock(pos, state.setValue(LiquidChillerBlock.ACTIVE, active), Block.UPDATE_ALL);
		}
		// Reset load flag every second; ClusterTerminal re-asserts it when active.
		if (serverLevel.getGameTime() % 40 == 0) {
			chiller.coolingLoad = false;
		}
	}

	/** Finds and consumes the nearest water source block (preferring surface water) within {@link #DRINK_RADIUS}. */
	private boolean drinkNearestWater(ServerLevel level, BlockPos origin) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (int dy = 2; dy >= -4; dy--) {
			for (int dx = -DRINK_RADIUS; dx <= DRINK_RADIUS; dx++) {
				for (int dz = -DRINK_RADIUS; dz <= DRINK_RADIUS; dz++) {
					BlockPos p = origin.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (s.getFluidState().isSource() && s.getFluidState().is(Fluids.WATER) && s.is(Blocks.WATER)) {
						double d = p.distSqr(origin);
						if (d < bestDist) {
							bestDist = d;
							best = p.immutable();
						}
					}
				}
			}
		}
		if (best == null) {
			return false;
		}
		// Literally drink the river dry!
		level.setBlock(best, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.sendParticles(ParticleTypes.SPLASH, best.getX() + 0.5, best.getY() + 0.6, best.getZ() + 0.5,
				12, 0.3, 0.2, 0.3, 0.08);
		level.sendParticles(ParticleTypes.CLOUD, origin.getX() + 0.5, origin.getY() + 1.2, origin.getZ() + 0.5,
				10, 0.25, 0.25, 0.25, 0.06);
		level.playSound(null, origin, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.65f, 0.8f);
		level.playSound(null, origin, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.45f, 1.3f);
		return true;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		coolantTicks = input.getIntOr("coolant", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("coolant", coolantTicks);
	}
}
