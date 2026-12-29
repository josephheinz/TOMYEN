package com.jheinz.tomyen.datacenter;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.bank.Banking;
import com.jheinz.tomyen.bank.CollectorGolem;

/**
 * Tracks active VC startup funding rounds and triggers Angry VC Investor + Compliance Golem raids when the bubble pops!
 */
public class VcTerminalBlockEntity extends BlockEntity {
	private static final String[] ROUND_NAMES = {"Seed", "Series A", "Series B", "IPO", "Quarterly Earnings"};
	private static final int[] PAYOUTS = {24, 64, 140, 320, 128};
	private static final int[] BASE_TARGET_FLOPS = {80, 250, 800, 2500, 5000};
	private static final int QUARTER_TICKS = 6000; // 5 minutes per funding milestone
	private static final int COOLDOWN_TICKS = 12000; // 10 minutes cooldown after IPO/Earnings

	private int round;
	private boolean activeRound;
	private int ticksLeft;
	private int targetFlops;
	private int cooldownTicks;
	private @Nullable UUID founderId;

	public VcTerminalBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.VC_TERMINAL_ENTITY, pos, state);
	}

	public void pitchOrCheck(ServerPlayer player) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, worldPosition, 40.0);
		if (cluster == null || !cluster.stats().isOnline()) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.offline").withStyle(ChatFormatting.RED));
			return;
		}
		if (activeRound) {
			int idx = Math.min(round, ROUND_NAMES.length - 1);
			int secs = ticksLeft / 20;
			player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.vc_status",
					ROUND_NAMES[idx], cluster.stats().flops(), targetFlops, secs).withStyle(ChatFormatting.GOLD));
			return;
		}
		if (cooldownTicks > 0) {
			int secs = cooldownTicks / 20;
			player.sendOverlayMessage(Component.literal("Investors are reviewing your last quarter! Wait " + secs + "s before pitching again.")
					.withStyle(ChatFormatting.YELLOW));
			return;
		}

		int idx = Math.min(round, ROUND_NAMES.length - 1);
		int currentFlops = cluster.stats().flops();
		// Investors always demand real cluster growth: at least the round baseline OR 1.5x your current FLOPS!
		targetFlops = Math.max(BASE_TARGET_FLOPS[idx], (int) Math.round(currentFlops * 1.5) + 100);
		int bonus = player.getMainHandItem().is(DataCenters.AI_WHITEPAPER) ? 16 : 0;
		if (bonus > 0) {
			player.getMainHandItem().shrink(1);
		}
		int payout = PAYOUTS[idx] + bonus;
		int remaining = payout;
		while (remaining > 0) {
			int take = Math.min(64, remaining);
			ItemStack stack = new ItemStack(Items.EMERALD, take);
			DataCenters.giveOrDrop(player, stack);
			remaining -= take;
		}
		activeRound = true;
		ticksLeft = QUARTER_TICKS;
		founderId = player.getUUID();
		setChanged();

		serverLevel.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 1.3f);
		player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.vc_funded",
				ROUND_NAMES[idx], payout, targetFlops).withStyle(ChatFormatting.GREEN));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, VcTerminalBlockEntity vc) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (vc.cooldownTicks > 0) {
			vc.cooldownTicks--;
		}
		if (state.getValue(VcTerminalBlock.FUNDED) != vc.activeRound) {
			level.setBlock(pos, state.setValue(VcTerminalBlock.FUNDED, vc.activeRound), Block.UPDATE_ALL);
		}
		if (!vc.activeRound) {
			return;
		}
		vc.ticksLeft--;
		if (serverLevel.getGameTime() % 20 != 0) {
			return;
		}
		int idx = Math.min(vc.round, ROUND_NAMES.length - 1);
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 40.0);
		int currentFlops = cluster != null && cluster.stats().isOnline() ? cluster.stats().flops() : 0;
		int goal = Math.max(vc.targetFlops, BASE_TARGET_FLOPS[idx]);

		if (currentFlops >= goal) {
			vc.activeRound = false;
			vc.round = Math.min(vc.round + 1, ROUND_NAMES.length - 1);
			vc.cooldownTicks = vc.round >= ROUND_NAMES.length - 1 ? COOLDOWN_TICKS : 1200;
			vc.setChanged();
			serverLevel.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.9f, 1.0f);
			for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 48 * 48)) {
				p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.vc_milestone_hit",
						ROUND_NAMES[idx]).withStyle(ChatFormatting.AQUA));
			}
			return;
		}

		if (vc.ticksLeft <= 0) {
			vc.activeRound = false;
			vc.cooldownTicks = 2400;
			vc.setChanged();
			vc.triggerBubblePopRaid(serverLevel, pos, ROUND_NAMES[idx]);
		}
	}

	private void triggerBubblePopRaid(ServerLevel level, BlockPos pos, String roundName) {
		level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, 0.9f);
		for (ServerPlayer p : level.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 64 * 64)) {
			p.sendSystemMessage(Component.translatable("message.tomyen.datacenter.vc_bubble_pop", roundName)
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		}
		// Spawn 3 Angry VC Investors + 1 TOMYEN Bank Compliance Golem!
		for (int i = 0; i < 3; i++) {
			VcInvestorEntity investor = DataCenters.VC_INVESTOR.create(level, EntitySpawnReason.EVENT);
			if (investor != null) {
				double ox = (level.getRandom().nextDouble() - 0.5) * 14.0;
				double oz = (level.getRandom().nextDouble() - 0.5) * 14.0;
				investor.snapTo(pos.getX() + 0.5 + ox, pos.getY() + 1.0, pos.getZ() + 0.5 + oz, 0.0f, 0.0f);
				investor.setTargetCluster(pos);
				level.addFreshEntity(investor);
			}
		}
		CollectorGolem golem = Banking.COLLECTOR_GOLEM.create(level, EntitySpawnReason.EVENT);
		if (golem != null) {
			golem.snapTo(pos.getX() + 5.5, pos.getY() + 1.0, pos.getZ() + 5.5, 0.0f, 0.0f);
			if (founderId != null) {
				golem.setDebtor(founderId);
			}
			level.addFreshEntity(golem);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		round = input.getIntOr("round", 0);
		activeRound = input.getBooleanOr("active", false);
		ticksLeft = input.getIntOr("ticks_left", 0);
		targetFlops = input.getIntOr("target_flops", 0);
		cooldownTicks = input.getIntOr("cooldown_ticks", 0);
		String f = input.getStringOr("founder", "");
		if (!f.isEmpty()) {
			try {
				founderId = UUID.fromString(f);
			} catch (IllegalArgumentException ignored) {
				founderId = null;
			}
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("round", round);
		output.putBoolean("active", activeRound);
		output.putInt("ticks_left", ticksLeft);
		output.putInt("target_flops", targetFlops);
		output.putInt("cooldown_ticks", cooldownTicks);
		if (founderId != null) {
			output.putString("founder", founderId.toString());
		}
	}
}
