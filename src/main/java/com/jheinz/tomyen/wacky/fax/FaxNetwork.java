package com.jheinz.tomyen.wacky.fax;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.jheinz.tomyen.MyMod;

/**
 * World-wide persistent Fax Network ({@link SavedData} on the Overworld).
 * <ul>
 *   <li>Assigns every placed Fax Machine a unique 4-digit Fax Number ({@code 555-XXXX}).</li>
 *   <li>Tracks cross-dimensional {@link GlobalPos} endpoints for every Fax Machine.</li>
 *   <li>Safely queues incoming item stacks for unloaded destination Fax Machines until they load or are interacted with!</li>
 * </ul>
 */
public final class FaxNetwork extends SavedData {
	public static final Codec<FaxNetwork> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC)
					.optionalFieldOf("machines", Map.of())
					.forGetter(n -> n.machines),
			Codec.unboundedMap(Codec.STRING, ItemStack.CODEC.listOf())
					.optionalFieldOf("pending", Map.of())
					.forGetter(n -> n.pending))
			.apply(i, FaxNetwork::new));

	public static final SavedDataType<FaxNetwork> TYPE = new SavedDataType<>(
			MyMod.id("fax_network"), FaxNetwork::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<String, GlobalPos> machines = new HashMap<>();
	private final Map<String, List<ItemStack>> pending = new HashMap<>();

	public FaxNetwork() {
	}

	private FaxNetwork(Map<String, GlobalPos> machines, Map<String, List<ItemStack>> pending) {
		this.machines.putAll(machines);
		for (Map.Entry<String, List<ItemStack>> entry : pending.entrySet()) {
			List<ItemStack> copies = new ArrayList<>();
			for (ItemStack s : entry.getValue()) {
				if (!s.isEmpty()) {
					copies.add(s.copy());
				}
			}
			if (!copies.isEmpty()) {
				this.pending.put(entry.getKey(), copies);
			}
		}
	}

	public static FaxNetwork get(ServerLevel level) {
		ServerLevel overworld = level.getServer().overworld();
		return overworld.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Ensures this Fax Machine has a unique {@code 555-XXXX} number registered at its {@link GlobalPos}. */
	public String registerOrEnsure(ServerLevel level, BlockPos pos, String preferredNumber) {
		GlobalPos gp = GlobalPos.of(level.dimension(), pos.immutable());
		if (preferredNumber != null && !preferredNumber.isBlank()) {
			GlobalPos existing = machines.get(preferredNumber);
			if (existing == null || existing.equals(gp)) {
				machines.put(preferredNumber, gp);
				setDirty();
				return preferredNumber;
			}
		}
		for (Map.Entry<String, GlobalPos> e : machines.entrySet()) {
			if (e.getValue().equals(gp)) {
				return e.getKey();
			}
		}
		RandomSource rng = level.getRandom();
		String number = null;
		for (int tries = 0; tries < 256; tries++) {
			String candidate = String.format("555-%04d", 1000 + rng.nextInt(9000));
			if (!machines.containsKey(candidate)) {
				number = candidate;
				break;
			}
		}
		if (number == null) {
			number = String.format("555-%04d", (machines.size() + 1000) % 10000);
		}
		machines.put(number, gp);
		setDirty();
		return number;
	}

	/** Unregisters a broken Fax Machine and returns any pending queued items so they can drop safely. */
	public List<ItemStack> unregister(String number, GlobalPos expectedPos) {
		if (number == null || number.isBlank()) {
			return List.of();
		}
		GlobalPos existing = machines.get(number);
		if (existing != null && existing.equals(expectedPos)) {
			machines.remove(number);
			List<ItemStack> queued = pending.remove(number);
			setDirty();
			return queued != null ? queued : List.of();
		}
		return List.of();
	}

	public Optional<GlobalPos> lookup(String number) {
		if (number == null || number.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(machines.get(number));
	}

	public void enqueue(String targetNumber, ItemStack stack) {
		if (targetNumber == null || targetNumber.isBlank() || stack.isEmpty()) {
			return;
		}
		pending.computeIfAbsent(targetNumber, k -> new ArrayList<>()).add(stack.copy());
		setDirty();
	}

	public List<ItemStack> drainQueue(String number) {
		if (number == null || number.isBlank()) {
			return List.of();
		}
		List<ItemStack> items = pending.remove(number);
		if (items != null && !items.isEmpty()) {
			setDirty();
			return items;
		}
		return List.of();
	}

	public int pendingCount(String number) {
		List<ItemStack> items = pending.get(number);
		return items == null ? 0 : items.size();
	}
}
