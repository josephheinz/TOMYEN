package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 3x2 Diegetic Blackjack Table — stack chips in the bet circle and click DEAL, HIT, STAND, or DOUBLE right on the felt! */
public class BlackjackTableBlock extends AbstractCasinoTableBlock {
	public BlackjackTableBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BlackjackTableBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel
				? createTickerHelper(type, Casinos.BLACKJACK_ENTITY, BlackjackTableBlockEntity::serverTick) : null;
	}
}
