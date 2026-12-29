package com.jheinz.tomyen.casino;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Base class for 3x2 diegetic Casino Table BlockEntities (Roulette, Blackjack, Craps).
 *
 * <p>Tracks exact per-denomination chip stacks in the player's rail tray ({@code $1, $5, $25, $100})
 * so depositing chips NEVER auto-converts them into higher denominations, and supports Shift+Right-Click
 * to deposit an entire held stack or pick up all rail chips at once!
 */
public abstract class DiegeticTableBlockEntity extends BlockEntity {
	public record HoverZone(String title, String hint, int accentRgb, float u0, float v0, float u1, float v1,
			CasinoChipLayout.@Nullable StackBounds chipBox) {
		public HoverZone(String title, String hint, int accentRgb, float u0, float v0, float u1, float v1) {
			this(title, hint, accentRgb, u0, v0, u1, v1, null);
		}
	}

	/** Denomination order: index 0=$1, 1=$5, 2=$25, 3=$100, 4=$500, 5=$1,000, 6=$5,000. */
	public static final int[] DENOM_VALUES = {1, 5, 25, 100, 500, 1000, 5000};
	public static final int DENOM_COUNT = DENOM_VALUES.length;

	/** Exact physical chip counts sitting in the player's front-rail tray. */
	protected final int[] railCounts = new int[DENOM_COUNT];
	protected String lastBanner = "";
	protected int lastBannerColor = 0xFFD84D;
	protected int bannerTimer;

	protected DiegeticTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public Direction facing() {
		BlockState s = getBlockState();
		return s.hasProperty(AbstractCasinoTableBlock.FACING)
				? s.getValue(AbstractCasinoTableBlock.FACING)
				: Direction.SOUTH;
	}

	public static int denomIndex(int value) {
		return switch (value) {
			case 1 -> 0;
			case 5 -> 1;
			case 25 -> 2;
			case 100 -> 3;
			case 500 -> 4;
			case 1000 -> 5;
			case 5000 -> 6;
			default -> 0;
		};
	}

	public static Item denomItem(int idx) {
		return switch (idx) {
			case 1 -> Casinos.CHIP_5;
			case 2 -> Casinos.CHIP_25;
			case 3 -> Casinos.CHIP_100;
			case 4 -> Casinos.CHIP_500;
			case 5 -> Casinos.CHIP_1000;
			case 6 -> Casinos.CHIP_5000;
			default -> Casinos.CHIP_1;
		};
	}

	public int railCount(int idx) {
		return idx >= 0 && idx < DENOM_COUNT ? railCounts[idx] : 0;
	}

	public int[] railCountsCopy() {
		return railCounts.clone();
	}

	/** Total dollar value of all physical chips currently stacked in the rail tray. */
	public int railChips() {
		long sum = 0L;
		for (int i = 0; i < DENOM_COUNT; i++) {
			sum += (long) railCounts[i] * DENOM_VALUES[i];
		}
		return (int) Math.min(Integer.MAX_VALUE, sum);
	}

	/** Adds exact count of a single denomination WITHOUT converting to higher denominations. */
	protected void addRailExact(int denomIdx, int count) {
		if (denomIdx >= 0 && denomIdx < DENOM_COUNT && count > 0) {
			railCounts[denomIdx] += count;
		}
	}

	/** Adds a dollar payout/refund from the house into the rail in optimal denominations. */
	protected void addRailPayout(int totalValue) {
		int rem = Math.max(0, totalValue);
		for (int i = DENOM_COUNT - 1; i >= 0 && rem > 0; i--) {
			int cnt = rem / DENOM_VALUES[i];
			rem %= DENOM_VALUES[i];
			railCounts[i] += cnt;
		}
	}

	/**
	 * Deducts {@code amount} dollars from the rail tray (used when betting directly from the rail),
	 * preserving exact denominations whenever possible and only making change when required.
	 */
	protected boolean takeRailValue(int amount) {
		if (amount <= 0 || railChips() < amount) return false;
		int rem = amount;
		for (int i = DENOM_COUNT - 1; i >= 0 && rem > 0; i--) {
			int v = DENOM_VALUES[i];
			int use = Math.min(railCounts[i], rem / v);
			railCounts[i] -= use;
			rem -= use * v;
		}
		if (rem == 0) return true;
		for (int i = 0; i < DENOM_COUNT; i++) {
			if (railCounts[i] > 0 && DENOM_VALUES[i] > rem) {
				railCounts[i]--;
				int change = DENOM_VALUES[i] - rem;
				addRailPayout(change);
				return true;
			}
		}
		return false;
	}

	/** Returns {@code {u0, v0, u1, v1}} of this table's player chip rail tray. */
	public abstract float[] railBounds();

	/**
	 * Resolves which physical denomination stack inside the rail tray the player's crosshair {@code u} is aiming at!
	 * Uses {@link CasinoChipLayout} so visual lanes and click lanes match 1:1.
	 */
	public int aimedRailDenom(double u, float railU0, float railU1) {
		float[] rb = railBounds();
		var stacks = CasinoChipLayout.computeRailStackBounds(railCounts, rb[0], rb[1], rb[2], rb[3]);
		if (stacks.isEmpty()) return -1;
		int bestDenom = stacks.getFirst().denomIdx();
		double bestDist = Double.MAX_VALUE;
		for (var sb : stacks) {
			double cx = (sb.u0() + sb.u1()) * 0.5;
			double dist = Math.abs(u - cx);
			if (dist < bestDist) {
				bestDist = dist;
				bestDenom = sb.denomIdx();
			}
		}
		return bestDenom;
	}

	/** Builds the dynamic hover prompt when aiming directly at a physical 3D chip stack in the rail! */
	public HoverZone buildPhysicalChipHover(CasinoChipLayout.StackBounds sb, ItemStack held, boolean sneaking) {
		int total = railChips();
		int dv = DENOM_VALUES[sb.denomIdx()];
		int cnt = railCounts[sb.denomIdx()];
		if (held.getItem() instanceof CasinoChipItem chip) {
			String title = "$" + dv + " STACK (x" + cnt + ") — Rail $" + total;
			String hint = sneaking
					? "Shift+R-Click: Deposit ALL " + held.getCount() + "x $" + chip.value() + " Chips"
					: "R-Click: Deposit 1x $" + chip.value() + " | Shift: Deposit ALL (" + held.getCount() + ")";
			return new HoverZone(title, hint, 0xFFD84D, sb.u0(), sb.v0(), sb.u1(), sb.v1(), sb);
		}
		String title = "$" + dv + " CHIPS (x" + cnt + ") — Total $" + total;
		String hint = sneaking
				? "Shift+R-Click: Pick up ENTIRE $" + dv + " Stack (x" + cnt + ")"
				: "R-Click: Pick up 1x $" + dv + " | Shift: Take Stack (x" + cnt + ")";
		return new HoverZone(title, hint, 0xFFD84D, sb.u0(), sb.v0(), sb.u1(), sb.v1(), sb);
	}

	/**
	 * Handles clicking directly on a physical 3D chip stack ({@code denomIdx}) on the rail!
	 * <ul>
	 *   <li>Holding chips: R-Click deposits 1; Shift+R-Click deposits ENTIRE held stack (no conversion!).</li>
	 *   <li>Empty hand: R-Click picks up 1 chip of that stack; Shift+R-Click picks up that ENTIRE denomination stack!</li>
	 * </ul>
	 */
	public void onPhysicalChipStackClick(ServerPlayer player, ItemStack held, int denomIdx) {
		if (!(level instanceof ServerLevel sl)) return;
		float[] rb = railBounds();
		Vec3 fx = TableCoords.tableToWorld(worldPosition, facing(),
				(rb[0] + rb[2]) * 0.5, TableCoords.SURFACE_Y + 0.15, (rb[1] + rb[3]) * 0.5);

		if (held.getItem() instanceof CasinoChipItem chip) {
			int count = player.isShiftKeyDown() ? held.getCount() : 1;
			int dIdx = denomIndex(chip.value());
			held.shrink(count);
			addRailExact(dIdx, count);
			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, 1.7f);
			sync();
			return;
		}
		if (denomIdx >= 0 && denomIdx < DENOM_COUNT && railCounts[denomIdx] > 0) {
			int take = player.isShiftKeyDown() ? railCounts[denomIdx] : 1;
			railCounts[denomIdx] -= take;
			int rem = take;
			while (rem > 0) {
				int batch = Math.min(64, rem);
				CasinoChipItem.giveOrDrop(player, new ItemStack(denomItem(denomIdx), batch));
				rem -= batch;
			}
			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.55f, 1.6f);
			sync();
		}
	}

	/** Builds the dynamic diegetic hover prompt for the rail chip tray! */
	protected HoverZone buildRailHover(double u, ItemStack held, boolean sneaking,
			float u0, float v0, float u1, float v1) {
		int total = railChips();
		if (held.getItem() instanceof CasinoChipItem chip) {
			String title = "CHIP RAIL ($" + total + ")";
			String hint = sneaking
					? "Shift+R-Click: Deposit ALL " + held.getCount() + "x $" + chip.value() + " Chips"
					: "R-Click: Deposit 1x $" + chip.value() + " | Shift: Deposit ALL (" + held.getCount() + ")";
			return new HoverZone(title, hint, 0xFFD84D, u0, v0, u1, v1);
		}
		if (total > 0) {
			int d = aimedRailDenom(u, u0, u1);
			int dv = d >= 0 ? DENOM_VALUES[d] : 1;
			int cnt = d >= 0 ? railCounts[d] : 0;
			String title = sneaking ? "CHIP RAIL ($" + total + ")" : "$" + dv + " STACK (x" + cnt + ") — Total $" + total;
			String hint = sneaking
					? "Shift+R-Click: Pick up ALL Rail Chips ($" + total + ")"
					: "R-Click: Pick up 1x $" + dv + " | Shift: Take ALL";
			return new HoverZone(title, hint, 0xFFD84D, u0, v0, u1, v1);
		}
		return new HoverZone("CHIP RAIL ($0)", "Hold Casino Chips — R-Click (1) or Shift+R-Click (ALL)", 0xFFD84D, u0, v0, u1, v1);
	}

	/**
	 * Handles clicking/interacting with the rail chip tray:
	 * <ul>
	 *   <li>Holding chips: R-Click deposits 1 chip; Shift+R-Click deposits the ENTIRE held stack — NEVER converts denoms!</li>
	 *   <li>Empty hand: R-Click picks up 1 chip of the exact stack you're looking at; Shift+R-Click takes ALL rail chips in their exact denoms!</li>
	 * </ul>
	 */
	protected boolean handleRailTrayClick(ServerPlayer player, ItemStack held, double u, float railU0, float railU1) {
		if (held.getItem() instanceof CasinoChipItem chip) {
			int count = player.isShiftKeyDown() ? held.getCount() : 1;
			int dIdx = denomIndex(chip.value());
			held.shrink(count);
			addRailExact(dIdx, count);
			sync();
			return true;
		}
		if (railChips() > 0) {
			if (player.isShiftKeyDown()) {
				// Return EVERY chip in its exact stored denomination (no conversion!)
				for (int d = DENOM_COUNT - 1; d >= 0; d--) {
					int cnt = railCounts[d];
					railCounts[d] = 0;
					while (cnt > 0) {
						int batch = Math.min(64, cnt);
						CasinoChipItem.giveOrDrop(player, new ItemStack(denomItem(d), batch));
						cnt -= batch;
					}
				}
			} else {
				// Pick up 1 chip of the exact stack the player is aiming at!
				int d = aimedRailDenom(u, railU0, railU1);
				if (d >= 0 && railCounts[d] > 0) {
					railCounts[d]--;
					CasinoChipItem.giveOrDrop(player, new ItemStack(denomItem(d), 1));
				}
			}
			sync();
			return true;
		}
		return false;
	}

	/**
	 * Pulls a wager from the player's held chip item OR (if empty-handed) directly from their stacked rail chips!
	 * Returns the chip value consumed (0 if player has neither).
	 */
	protected int consumeWager(ServerPlayer player, ItemStack held) {
		if (held.getItem() instanceof CasinoChipItem chip) {
			int count = player.isShiftKeyDown() ? Math.min(5, held.getCount()) : 1;
			int val = count * chip.value();
			held.shrink(count);
			return val;
		}
		int avail = railChips();
		if (avail > 0) {
			int val = player.isShiftKeyDown() ? Math.min(avail, 5) : 1;
			if (takeRailValue(val)) {
				return val;
			}
		}
		return 0;
	}

	public String lastBanner() {
		return bannerTimer > 0 ? lastBanner : "";
	}

	public int lastBannerColor() {
		return lastBannerColor;
	}

	protected void showBanner(String text, int rgb, int ticks) {
		this.lastBanner = text;
		this.lastBannerColor = rgb;
		this.bannerTimer = ticks;
	}

	protected void tickBanner() {
		if (bannerTimer > 0) {
			bannerTimer--;
			if (bannerTimer == 0) {
				lastBanner = "";
				sync();
			}
		}
	}

	public abstract @Nullable HoverZone hoverAt(double u, double v, ItemStack held, boolean sneaking);

	public abstract void onTableInteract(ServerPlayer player, ItemStack held, double u, double v);

	/** Active chips currently placed on betting spots (excluding rail chips). */
	public abstract int activeBetChips();

	/** Drops exact stored rail chip denominations + optimal breakdown of active bets when table is broken. */
	public void refundAllChips(ServerLevel level, BlockPos dropPos) {
		double x = dropPos.getX() + 0.5;
		double y = dropPos.getY() + 1.0;
		double z = dropPos.getZ() + 0.5;
		for (int d = DENOM_COUNT - 1; d >= 0; d--) {
			int cnt = railCounts[d];
			railCounts[d] = 0;
			while (cnt > 0) {
				int batch = Math.min(64, cnt);
				Containers.dropItemStack(level, x, y, z, new ItemStack(denomItem(d), batch));
				cnt -= batch;
			}
		}
		int active = activeBetChips();
		if (active > 0) {
			CasinoChipItem.dropChips(level, x, y, z, active);
		}
	}

	protected void saveRail(ValueOutput output) {
		output.putIntArray("rail_counts", railCounts);
	}

	protected void loadRail(ValueInput input) {
		for (int i = 0; i < DENOM_COUNT; i++) railCounts[i] = 0;
		int[] loaded = input.getIntArray("rail_counts").orElse(new int[0]);
		if (loaded.length > 0) {
			System.arraycopy(loaded, 0, railCounts, 0, Math.min(loaded.length, DENOM_COUNT));
		} else {
			int legacy = input.getIntOr("rail_chips", 0);
			if (legacy > 0) addRailPayout(legacy);
		}
	}

	public void sync() {
		setChanged();
		if (level instanceof ServerLevel sl) {
			sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
