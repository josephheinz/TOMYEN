package com.jheinz.tomyen.neuralink;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.jheinz.tomyen.Ammo;
import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.MagazineContents;
import com.jheinz.tomyen.MagazineItem;
import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.energy.LaserRifleItem;
import com.jheinz.tomyen.energy.RailgunItem;
import com.jheinz.tomyen.energy.RayGunItem;
import com.jheinz.tomyen.industry.Industry;
import com.jheinz.tomyen.launcher.Launchers;
import com.jheinz.tomyen.launcher.RocketLauncherItem;
import com.jheinz.tomyen.minigun.MinigunItem;
import com.jheinz.tomyen.napalm.FlamethrowerItem;
import com.jheinz.tomyen.shotgun.ShotgunItem;

/**
 * Motor Cortex Auto-Loader:
 * <ul>
 *   <li>Automatically reloads empty firearms ({@link GunItem}) and energy weapons ({@link LaserRifleItem},
 *       {@link RailgunItem}) when matching magazines, ammo, or Uranium Power Cells are in inventory.</li>
 *   <li>Automatically refills a hotbar slot from matching blocks in the main inventory when the player places
 *       the last block of their held stack.</li>
 * </ul>
 */
public final class MotorCortex {
	private record SlotSnapshot(int slot, Item item, long lastBlockPlaceTick) {
	}

	private static final Map<UUID, SlotSnapshot> TRACKED = new HashMap<>();

	private MotorCortex() {
	}

	static void initialize() {
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (!world.isClientSide() && hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp
					&& NeuralinkItem.isActive(sp, NeuralinkModule.MOTOR_CORTEX)) {
				ItemStack held = sp.getMainHandItem();
				if (!held.isEmpty() && held.getItem() instanceof BlockItem blockItem) {
					TRACKED.put(sp.getUUID(), new SlotSnapshot(sp.getInventory().getSelectedSlot(), blockItem, world.getGameTime()));
				}
			}
			return InteractionResult.PASS;
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TRACKED.remove(handler.getPlayer().getUUID()));
	}

	static void tick(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || !NeuralinkItem.isActive(player, NeuralinkModule.MOTOR_CORTEX)) {
			TRACKED.remove(player.getUUID());
			return;
		}
		tickBlockRefill(player);
		if (player.tickCount % 4 == 0) {
			tickAutoReload(player);
		}
	}

	private static void tickBlockRefill(ServerPlayer player) {
		Inventory inv = player.getInventory();
		int selected = inv.getSelectedSlot();
		ItemStack current = inv.getItem(selected);
		SlotSnapshot prev = TRACKED.get(player.getUUID());

		if (prev != null && prev.slot() == selected && current.isEmpty()
				&& player.level().getGameTime() - prev.lastBlockPlaceTick() <= 4L) {
			// Find a matching block stack in main inventory (slots 9..35)
			for (int i = 9; i < 36; i++) {
				ItemStack candidate = inv.getItem(i);
				if (!candidate.isEmpty() && candidate.is(prev.item())) {
					inv.setItem(selected, candidate.copy());
					inv.setItem(i, ItemStack.EMPTY);
					inv.setChanged();
					player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
							SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.35f, 1.55f);
					TRACKED.remove(player.getUUID());
					return;
				}
			}
			TRACKED.remove(player.getUUID());
		} else if (prev != null && (prev.slot() != selected || player.level().getGameTime() - prev.lastBlockPlaceTick() > 4L)) {
			TRACKED.remove(player.getUUID());
		}
	}

	private static void tickAutoReload(ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		if (held.isEmpty() || !(held.getItem() instanceof GunItem gun)) {
			return;
		}
		if (player.getCooldowns().isOnCooldown(held)) {
			return;
		}
		if (gun instanceof RayGunItem || gun instanceof MinigunItem) {
			return;
		}

		// Laser Rifle: auto-load Uranium Power Cell when empty
		if (gun instanceof LaserRifleItem) {
			if (LaserRifleItem.charge(held) <= 0 && hasItem(player, EnergyWeapons.URANIUM_POWER_CELL)) {
				gun.reload(player, held);
			}
			return;
		}

		// Railgun: auto-load steel/tungsten rail slugs when empty
		if (gun instanceof RailgunItem) {
			if (RailgunItem.slugs(held) <= 0
					&& (hasItem(player, EnergyWeapons.TUNGSTEN_RAIL_SLUG) || hasItem(player, EnergyWeapons.STEEL_RAIL_SLUG))) {
				gun.reload(player, held);
			}
			return;
		}

		// RPG-7: auto-load PG-7 rocket when shouldered and empty
		if (gun instanceof RocketLauncherItem) {
			if (RocketLauncherItem.shouldered(held, player.level()) && RocketLauncherItem.loadedRocket(held) == null) {
				for (Item rocket : Launchers.ROCKETS) {
					if (hasItem(player, rocket)) {
						gun.reload(player, held);
						return;
					}
				}
			}
			return;
		}

		// Flamethrower: auto-swap Napalm Canister when empty
		if (gun instanceof FlamethrowerItem) {
			MagazineContents loaded = held.get(ModComponents.LOADED_MAGAZINE);
			if ((loaded == null || loaded.isEmpty()) && hasItem(player, Industry.NAPALM_CANISTER)) {
				gun.reload(player, held);
			}
			return;
		}

		// Shotguns: start loading if tube is dry and not already loading
		if (gun instanceof ShotgunItem) {
			if (ShotgunItem.loading(held)) {
				return;
			}
			MagazineContents loaded = held.get(ModComponents.LOADED_MAGAZINE);
			if ((loaded == null || loaded.isEmpty()) && hasMatchingAmmo(player, gun)) {
				gun.reload(player, held);
			}
			return;
		}

		// Standard firearms (magazines or single-round cylinders)
		MagazineContents loaded = held.get(ModComponents.LOADED_MAGAZINE);
		if (loaded != null && !loaded.isEmpty()) {
			return;
		}
		if (hasLoadedMagazine(player, gun) || (gun.stats().singleRounds() && hasMatchingAmmo(player, gun))) {
			gun.reload(player, held);
		}
	}

	private static boolean hasItem(ServerPlayer player, Item item) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(item)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasLoadedMagazine(ServerPlayer player, GunItem gun) {
		if (gun.magazines().isEmpty()) {
			return false;
		}
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.getItem() instanceof MagazineItem mag && gun.magazines().contains(mag) && MagazineItem.rounds(stack) > 0) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasMatchingAmmo(ServerPlayer player, GunItem gun) {
		if (gun.ammo().isEmpty()) {
			return false;
		}
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			for (Ammo a : gun.ammo()) {
				if (stack.is(a.item())) {
					return true;
				}
			}
		}
		return false;
	}
}
