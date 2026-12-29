package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Interactive control console menu for the AI Base Overclock & World Controller. */
public class WorldControllerMenu extends AbstractContainerMenu {
	public static final int BTN_SUPPRESS = 0;
	public static final int BTN_ACCEL = 1;
	public static final int BTN_WEATHER = 2;
	public static final int BTN_TIME = 3;

	private final @Nullable WorldControllerBlockEntity controller;
	private final ContainerData data;

	public WorldControllerMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null, new SimpleContainerData(WorldControllerBlockEntity.DATA_COUNT));
	}

	public WorldControllerMenu(int containerId, Inventory inventory,
			@Nullable WorldControllerBlockEntity controller, ContainerData data) {
		super(DataCenters.WORLD_CONTROLLER_MENU, containerId);
		checkContainerDataCount(data, WorldControllerBlockEntity.DATA_COUNT);
		this.controller = controller;
		this.data = data;
		addDataSlots(data);
	}

	public int flops() {
		return (data.get(WorldControllerBlockEntity.DATA_FLOPS_HIGH) << 15)
				| (data.get(WorldControllerBlockEntity.DATA_FLOPS_LOW) & 0x7FFF);
	}

	public int aiTier() {
		return data.get(WorldControllerBlockEntity.DATA_TIER);
	}

	public boolean suppressMobs() {
		return data.get(WorldControllerBlockEntity.DATA_SUPPRESS) != 0;
	}

	public boolean accelerateTicks() {
		return data.get(WorldControllerBlockEntity.DATA_ACCEL) != 0;
	}

	public int weatherMode() {
		return data.get(WorldControllerBlockEntity.DATA_WEATHER);
	}

	public int timeMode() {
		return data.get(WorldControllerBlockEntity.DATA_TIME);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (controller == null || !(player instanceof ServerPlayer sp)) {
			return true;
		}
		switch (id) {
			case BTN_SUPPRESS -> controller.toggleSuppress(sp);
			case BTN_ACCEL -> controller.toggleAccel(sp);
			case BTN_WEATHER -> controller.cycleWeather(sp);
			case BTN_TIME -> controller.cycleTime(sp);
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return controller == null || (!controller.isRemoved()
				&& player.distanceToSqr(controller.getBlockPos().getX() + 0.5,
						controller.getBlockPos().getY() + 0.5,
						controller.getBlockPos().getZ() + 0.5) <= 64.0);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}
}
