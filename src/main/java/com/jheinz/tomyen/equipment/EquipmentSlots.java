package com.jheinz.tomyen.equipment;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import com.jheinz.tomyen.MyMod;

/**
 * Persistent 4-slot Skyblock-style equipment storage attached to every {@link Player}:
 * <ol>
 *   <li>Slot 0: Necklace</li>
 *   <li>Slot 1: Ring 1</li>
 *   <li>Slot 2: Ring 2</li>
 *   <li>Slot 3: Belt / Cloak</li>
 * </ol>
 * Survives death via {@code copyOnDeath()} and syncs to the owning client so screens, keybinds, and tooltips stay live.
 */
public final class EquipmentSlots {
	public static final int NECKLACE = 0;
	public static final int RING_1 = 1;
	public static final int RING_2 = 2;
	public static final int BELT_CLOAK = 3;
	public static final int COUNT = 4;

	public static final AttachmentType<ItemContainerContents> EQUIPMENT = AttachmentRegistry.<ItemContainerContents>builder()
			.persistent(ItemContainerContents.CODEC)
			.copyOnDeath()
			.syncWith(ItemContainerContents.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(MyMod.id("equipment"));

	private EquipmentSlots() {
	}

	/** Copies the player's 4 equipment slots into a fresh 4-element list. */
	public static NonNullList<ItemStack> copyOf(Player player) {
		NonNullList<ItemStack> items = NonNullList.withSize(COUNT, ItemStack.EMPTY);
		ItemContainerContents contents = player.getAttachedOrElse(EQUIPMENT, ItemContainerContents.EMPTY);
		contents.copyInto(items);
		return items;
	}

	/** Returns the stack in equipment slot {@code index} (0..3), or {@link ItemStack#EMPTY}. */
	public static ItemStack get(Player player, int index) {
		if (index < 0 || index >= COUNT) {
			return ItemStack.EMPTY;
		}
		return copyOf(player).get(index);
	}

	/** Writes the full 4-slot list back to the player's Fabric Attachment and returns the stored contents. */
	public static ItemContainerContents saveAndGet(Player player, NonNullList<ItemStack> items) {
		ItemContainerContents contents = ItemContainerContents.fromItems(items);
		if (contents.equals(ItemContainerContents.EMPTY)) {
			player.removeAttached(EQUIPMENT);
			return ItemContainerContents.EMPTY;
		}
		player.setAttached(EQUIPMENT, contents);
		return contents;
	}

	/** Writes the full 4-slot list back to the player's Fabric Attachment. */
	public static void save(Player player, NonNullList<ItemStack> items) {
		saveAndGet(player, items);
	}

	/** True if {@code stack} is a valid wearable accessory for equipment slot {@code index}. */
	public static boolean accepts(int index, ItemStack stack) {
		if (stack.isEmpty() || !(stack.getItem() instanceof AccessoryItem accessory)) {
			return false;
		}
		return accessory.slotType() == EquipmentSlotType.forIndex(index);
	}

	/** True if the player currently has {@code item} equipped in any of the 4 equipment slots. */
	public static boolean has(Player player, Item item) {
		for (ItemStack stack : copyOf(player)) {
			if (stack.is(item)) {
				return true;
			}
		}
		return false;
	}

	/** True if the player has any of the given items equipped. */
	public static boolean hasAny(Player player, Item... items) {
		for (ItemStack stack : copyOf(player)) {
			for (Item item : items) {
				if (stack.is(item)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Equips or swaps an {@link AccessoryItem} held in {@code hand} straight into its matching slot
	 * (filling an empty Ring slot first before swapping Ring 1) and plays a crisp equip chime.
	 */
	public static boolean equipFromHand(ServerPlayer player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!(held.getItem() instanceof AccessoryItem accessory)) {
			return false;
		}
		NonNullList<ItemStack> items = copyOf(player);
		int targetSlot = chooseSlot(items, accessory.slotType());
		ItemStack previous = items.get(targetSlot).copy();
		ItemStack toEquip = held.copyWithCount(1);
		items.set(targetSlot, toEquip);
		save(player, items);
		player.inventoryMenu.broadcastChanges();

		if (held.getCount() <= 1) {
			player.setItemInHand(hand, previous);
		} else {
			held.shrink(1);
			if (!previous.isEmpty() && !player.getInventory().add(previous)) {
				player.drop(previous, false, Prediction.SERVER_ONLY);
			}
		}

		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8f, 1.15f);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.35f);
		player.sendOverlayMessage(Component.translatable("message.tomyen.equipment.equipped",
				toEquip.getHoverName(), slotTitle(targetSlot)).withStyle(ChatFormatting.GOLD));
		return true;
	}

	private static int chooseSlot(NonNullList<ItemStack> items, EquipmentSlotType type) {
		return switch (type) {
			case NECKLACE -> NECKLACE;
			case BELT_CLOAK -> BELT_CLOAK;
			case RING -> {
				if (items.get(RING_1).isEmpty()) {
					yield RING_1;
				}
				if (items.get(RING_2).isEmpty()) {
					yield RING_2;
				}
				yield RING_1;
			}
		};
	}

	public static Component slotTitle(int index) {
		return switch (index) {
			case NECKLACE -> Component.translatable("equipment.tomyen.slot.necklace");
			case RING_1 -> Component.translatable("equipment.tomyen.slot.ring_1");
			case RING_2 -> Component.translatable("equipment.tomyen.slot.ring_2");
			default -> Component.translatable("equipment.tomyen.slot.belt_cloak");
		};
	}

	// --- Combined / Tinker-aware Effect Queries ----------------------------------------------------------------

	public static boolean hasForgeheart(Player p) {
		return has(p, Equipment.FORGEHEART_PENDANT);
	}

	public static boolean hasBloodmoon(Player p) {
		return hasAny(p, Equipment.BLOODMOON_FANG, Equipment.SANGUINE_RELIQUARY);
	}

	public static boolean hasApothecary(Player p) {
		return hasAny(p, Equipment.APOTHECARY_VIAL_CHAIN, Equipment.SANGUINE_RELIQUARY);
	}

	public static boolean hasOverclocked(Player p) {
		return has(p, Equipment.OVERCLOCKED_CORE_LOCKET);
	}

	public static boolean hasTidecaller(Player p) {
		return has(p, Equipment.TIDECALLER_PEARL);
	}

	public static boolean hasCursedBrass(Player p) {
		return hasAny(p, Equipment.CURSED_BRASS_MEDALLION, Equipment.SANGUINE_RELIQUARY);
	}

	public static boolean hasHighRoller(Player p) {
		return hasAny(p, Equipment.HIGH_ROLLER_SIGNET, Equipment.JACKPOT_PROSPECTOR_RING);
	}

	public static boolean hasMinerVein(Player p) {
		return hasAny(p, Equipment.MINER_VEIN_RING, Equipment.JACKPOT_PROSPECTOR_RING);
	}

	public static boolean hasStaticCoil(Player p) {
		return has(p, Equipment.STATIC_COIL_RING);
	}

	public static boolean hasTaxCollector(Player p) {
		return hasAny(p, Equipment.TAX_COLLECTOR_SIGNET, Equipment.JACKPOT_PROSPECTOR_RING);
	}

	public static boolean hasBountyHunter(Player p) {
		return has(p, Equipment.BOUNTY_HUNTER_BAND);
	}

	public static boolean hasStarlight(Player p) {
		return hasAny(p, Equipment.STARLIGHT_SIGNET, Equipment.RIFTWALKER_MANTLE);
	}

	public static boolean hasAnglerLucky(Player p) {
		return has(p, Equipment.ANGLER_LUCKY_BAND);
	}

	public static boolean hasGlassJaw(Player p) {
		return has(p, Equipment.GLASS_JAW_RING);
	}

	public static boolean hasBunker(Player p) {
		return has(p, Equipment.BUNKER_RING);
	}

	public static boolean hasMagnet(Player p) {
		return hasAny(p, Equipment.MAGNET_BELT, Equipment.SCAVENGERS_COMBAT_RIG);
	}

	public static boolean hasBandolier(Player p) {
		return hasAny(p, Equipment.TACTICAL_BANDOLIER, Equipment.SCAVENGERS_COMBAT_RIG);
	}

	public static boolean hasToolbelt(Player p) {
		return hasAny(p, Equipment.GREASE_MONKEY_TOOLBELT, Equipment.SCAVENGERS_COMBAT_RIG);
	}

	public static boolean hasPhaseCloak(Player p) {
		return hasAny(p, Equipment.PHASE_STEP_CLOAK, Equipment.RIFTWALKER_MANTLE);
	}

	public static boolean hasFaeCape(Player p) {
		return hasAny(p, Equipment.FAE_WING_CAPE, Equipment.RIFTWALKER_MANTLE);
	}

	public static boolean hasHazardBelt(Player p) {
		return has(p, Equipment.HAZARD_BELT);
	}

	public static boolean hasSmugglerSash(Player p) {
		return has(p, Equipment.SMUGGLER_SASH);
	}

	/**
	 * Live {@link SimpleContainer} backed directly by the player's {@link #EQUIPMENT} attachment.
	 * Automatically stays synchronized when the player's attachment updates externally (NBT load,
	 * respawn {@code copyOnDeath()}, or right-click quick-equip), and writes every slot edit back
	 * immediately so server effects, client tooltips, and {@link net.minecraft.world.inventory.InventoryMenu}
	 * always stay in lockstep.
	 */
	public static class EquipmentContainer extends SimpleContainer {
		private final Player owner;
		private ItemContainerContents lastSynced;

		public EquipmentContainer(Player owner) {
			super(COUNT);
			this.owner = owner;
			syncFromAttachment();
		}

		private void syncFromAttachment() {
			ItemContainerContents current = owner.getAttachedOrElse(EQUIPMENT, ItemContainerContents.EMPTY);
			if (current == lastSynced) {
				return;
			}
			NonNullList<ItemStack> items = getItems();
			for (int i = 0; i < COUNT; i++) {
				items.set(i, ItemStack.EMPTY);
			}
			current.copyInto(items);
			lastSynced = current;
		}

		@Override
		public ItemStack getItem(int index) {
			syncFromAttachment();
			return super.getItem(index);
		}

		@Override
		public void setItem(int index, ItemStack stack) {
			syncFromAttachment();
			super.setItem(index, stack);
		}

		@Override
		public ItemStack removeItem(int index, int count) {
			syncFromAttachment();
			return super.removeItem(index, count);
		}

		@Override
		public ItemStack removeItemNoUpdate(int index) {
			syncFromAttachment();
			ItemStack removed = super.removeItemNoUpdate(index);
			lastSynced = saveAndGet(owner, getItems());
			return removed;
		}

		@Override
		public boolean isEmpty() {
			syncFromAttachment();
			return super.isEmpty();
		}

		@Override
		public void setChanged() {
			super.setChanged();
			lastSynced = saveAndGet(owner, getItems());
		}

		@Override
		public void stopOpen(ContainerUser user) {
			super.stopOpen(user);
			setChanged();
		}
	}
}
