package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 3x2 Diegetic Craps Table — place chips on Pass, Don't Pass, Field, Point numbers or Hardways, then click the 3D dice to roll! */
public class CrapsTableBlock extends AbstractCasinoTableBlock {
	public CrapsTableBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CrapsTableBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, Casinos.CRAPS_ENTITY, CrapsTableBlockEntity::serverTick) : null;
	}
}
