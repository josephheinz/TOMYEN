package com.jheinz.tomyen.exoskeleton;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.station.ModMenus;

/**
 * The sockets of the exoskeleton in the player's hand, arranged in a 2-column industrial bay (up to 10 sockets:
 * 6 base on Mk I, 8 base on Mk II, +2 via Aux Socket Rails) over the centered player inventory. Every change is
 * written straight back to the suit; while the menu is open the suit can't be moved.
 */
public class ExoskeletonMenu extends AbstractContainerMenu {
	// 224x222 2-column industrial layout shared with ExoskeletonScreen.
	public static final int WIDTH = 224;
	public static final int HEIGHT = 222;
	public static final int SOCKET_ROWS = 5;
	public static final int COL_LEFT_X = 11;
	public static final int COL_RIGHT_X = 117;
	public static final int SOCKET_Y = 27;
	public static final int SOCKET_SPACING = 20;
	public static final int INVENTORY_X = 31;
	public static final int INVENTORY_Y = 140;

	private final Inventory inventory;
	private final InteractionHand hand;
	/** The inventory index of the exoskeleton being edited. */
	private final int deviceSlot;
	private final int socketCount;
	private final int inventoryStart;
	private final int hotbarStart;
	private final int inventoryEnd;
	private final SimpleContainer sockets;

	/** Client side: the server only opens this from an exoskeleton in hand, the main hand if it holds one. */
	public ExoskeletonMenu(int containerId, Inventory inventory) {
		this(containerId, inventory,
				inventory.player.getMainHandItem().getItem() instanceof ExoskeletonItem ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
	}

	public ExoskeletonMenu(int containerId, Inventory inventory, InteractionHand hand) {
		super(ModMenus.EXOSKELETON, containerId);
		this.inventory = inventory;
		this.hand = hand;
		this.deviceSlot = hand == InteractionHand.MAIN_HAND ? inventory.getSelectedSlot() : Inventory.SLOT_OFFHAND;
		this.socketCount = ExoskeletonItem.socketCount(device());
		this.inventoryStart = socketCount;
		this.hotbarStart = inventoryStart + 27;
		this.inventoryEnd = hotbarStart + 9;
		this.sockets = new SimpleContainer(socketCount) {
			@Override
			public void setChanged() {
				super.setChanged();
				ItemStack device = device();
				if (device.getItem() instanceof ExoskeletonItem) {
					device.set(ModComponents.EXOSKELETON_MODULES, ItemContainerContents.fromItems(getItems()));
				}
			}
		};
		device().getOrDefault(ModComponents.EXOSKELETON_MODULES, ItemContainerContents.EMPTY).copyInto(sockets.getItems());
		for (int i = 0; i < socketCount; i++) {
			addSlot(new SocketSlot(i, socketX(i), socketY(i)));
		}
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
	}

	public static int socketX(int socket) {
		return socket < SOCKET_ROWS ? COL_LEFT_X : COL_RIGHT_X;
	}

	public static int socketY(int socket) {
		return SOCKET_Y + (socket % SOCKET_ROWS) * SOCKET_SPACING;
	}

	public int socketCount() {
		return socketCount;
	}

	public int filledSockets() {
		int filled = 0;
		for (int i = 0; i < socketCount; i++) {
			if (!sockets.getItem(i).isEmpty()) {
				filled++;
			}
		}
		return filled;
	}

	public boolean isMk2() {
		return device().getItem() instanceof ExoskeletonItem exo && exo.isMk2();
	}

	public int bonusSockets() {
		return ExoskeletonItem.bonusSockets(device());
	}

	private ItemStack device() {
		return inventory.player.getItemInHand(hand);
	}

	/** Whether a slot holds the exoskeleton being edited (the screen marks it). */
	public boolean isDeviceSlot(Slot slot) {
		return slot.container == inventory && slot.getContainerSlot() == deviceSlot;
	}

	@Override
	public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
		boolean onDevice = slotIndex >= 0 && slotIndex < slots.size() && isDeviceSlot(slots.get(slotIndex));
		if (onDevice || (input == ContainerInput.SWAP && buttonNum == deviceSlot)) {
			return;
		}
		super.clicked(slotIndex, buttonNum, input, player);
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return !isDeviceSlot(slot) && super.canTakeItemForPickAll(stack, slot);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (index < inventoryStart) {
			if (!moveItemStackTo(stack, inventoryStart, inventoryEnd, true)) {
				return ItemStack.EMPTY;
			}
		} else if (!ExoSockets.fits(stack) || !moveItemStackTo(stack, 0, inventoryStart, false)) {
			boolean fromInventory = index < hotbarStart;
			if (!moveItemStackTo(stack, fromInventory ? hotbarStart : inventoryStart,
					fromInventory ? inventoryEnd : hotbarStart, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return device().getItem() instanceof ExoskeletonItem;
	}

	/** Takes one item: a module the suit doesn't have yet, or armor for a slot no other socket fills. */
	private class SocketSlot extends Slot {
		SocketSlot(int index, int x, int y) {
			super(sockets, index, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return ExoSockets.mayPlace(sockets.getItems(), getContainerSlot(), stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}
	}
}
