package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Interactive Cluster Terminal dashboard (no inventory slots, pure telemetry + control buttons like TOMYEN's LoanMenu).
 * Button 0 = Train Next Tier, Button 1 = Emergency Kill-Switch, Button 2 = Set Primary Link, Button 3 = Unleash AGI.
 */
public class ClusterTerminalMenu extends AbstractContainerMenu {
	public static final int BTN_TRAIN = 0;
	public static final int BTN_KILL_SWITCH = 1;
	public static final int BTN_LINK_PRIMARY = 2;
	public static final int BTN_UNLEASH_AGI = 3;

	private final @Nullable ClusterTerminalBlockEntity terminal;
	private final ContainerData data;

	public ClusterTerminalMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null, new SimpleContainerData(ClusterTerminalBlockEntity.DATA_COUNT));
	}

	public ClusterTerminalMenu(int containerId, Inventory inventory, @Nullable ClusterTerminalBlockEntity terminal, ContainerData data) {
		super(DataCenters.CLUSTER_TERMINAL_MENU, containerId);
		checkContainerDataCount(data, ClusterTerminalBlockEntity.DATA_COUNT);
		this.terminal = terminal;
		this.data = data;
		addDataSlots(data);
	}

	public int flops() {
		return (data.get(ClusterTerminalBlockEntity.DATA_FLOPS_HIGH) << 15)
				| (data.get(ClusterTerminalBlockEntity.DATA_FLOPS) & 0x7FFF);
	}

	public int heat() {
		return data.get(ClusterTerminalBlockEntity.DATA_HEAT);
	}

	public int cooling() {
		return (data.get(ClusterTerminalBlockEntity.DATA_COOLING_HIGH) << 15)
				| (data.get(ClusterTerminalBlockEntity.DATA_COOLING) & 0x7FFF);
	}

	public int uplinks() {
		return data.get(ClusterTerminalBlockEntity.DATA_UPLINKS);
	}

	public boolean isSuperconducting() {
		return (flags() & 32) != 0;
	}

	public boolean isGridOverload() {
		return (flags() & 64) != 0;
	}

	public boolean isGridInfinite() {
		return (flags() & 128) != 0;
	}

	public boolean hasGridGenerator() {
		return (flags() & 256) != 0;
	}

	public int gridDrawWatts() {
		return (data.get(ClusterTerminalBlockEntity.DATA_GRID_DRAW_HI) << 15)
				| (data.get(ClusterTerminalBlockEntity.DATA_GRID_DRAW_LO) & 0x7FFF);
	}

	public int gridCapWatts() {
		return (data.get(ClusterTerminalBlockEntity.DATA_GRID_CAP_HI) << 15)
				| (data.get(ClusterTerminalBlockEntity.DATA_GRID_CAP_LO) & 0x7FFF);
	}

	public int gridEtaSec() {
		return (data.get(ClusterTerminalBlockEntity.DATA_GRID_ETA_HI) << 15)
				| (data.get(ClusterTerminalBlockEntity.DATA_GRID_ETA_LO) & 0x7FFF);
	}

	public int modelTier() {
		return Math.max(0, data.get(ClusterTerminalBlockEntity.DATA_MODEL_TIER));
	}

	public int trainingPercent() {
		return data.get(ClusterTerminalBlockEntity.DATA_TRAIN_PCT);
	}

	public int flags() {
		return data.get(ClusterTerminalBlockEntity.DATA_FLAGS);
	}

	public boolean isOnline() {
		return (flags() & 1) != 0;
	}

	public boolean isOverclocked() {
		return (flags() & 2) != 0;
	}

	public boolean hasSafetyChip() {
		return (flags() & 4) != 0;
	}

	public boolean isTraining() {
		return (flags() & 8) != 0;
	}

	public boolean isRogueAlert() {
		return (flags() & 16) != 0;
	}

	public int racks() {
		return data.get(ClusterTerminalBlockEntity.DATA_RACKS);
	}

	public int gpus() {
		return data.get(ClusterTerminalBlockEntity.DATA_GPUS);
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (terminal == null || !(player instanceof ServerPlayer serverPlayer)) {
			return true;
		}
		switch (buttonId) {
			case BTN_TRAIN -> terminal.startTraining(serverPlayer);
			case BTN_KILL_SWITCH -> terminal.triggerKillSwitch(serverPlayer);
			case BTN_LINK_PRIMARY -> {
				ClusterPos pos = new ClusterPos(serverPlayer.level().dimension(), terminal.getBlockPos().immutable());
				ClusterRegistry.setPrimary(serverPlayer.getUUID(), pos);
				terminal.setOwner(serverPlayer.getUUID());
				serverPlayer.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.primary_bound",
						terminal.getBlockPos().toShortString()).withStyle(ChatFormatting.AQUA));
			}
			case BTN_UNLEASH_AGI -> terminal.unleashSingularity((ServerLevel) serverPlayer.level(), serverPlayer);
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return terminal == null || (!terminal.isRemoved()
				&& player.distanceToSqr(terminal.getBlockPos().getX() + 0.5, terminal.getBlockPos().getY() + 0.5,
				terminal.getBlockPos().getZ() + 0.5) <= 64.0);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}
}
