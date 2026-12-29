package com.jheinz.tomyen.casino;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Diegetic European Roulette Table (0..36 + 1st/2nd/3rd 12 + 1-18/EVEN/RED/BLACK/ODD/19-36).
 * <ul>
 *   <li>46 bet spots: indices {@code 0..36} = straight numbers (35:1), {@code 37..39} = dozens (2:1),
 *       {@code 40..45} = 1-18, EVEN, RED, BLACK, ODD, 19-36 (1:1).</li>
 *   <li>Left side: spinning 3D wheel & bouncing ball (click to spin!).</li>
 *   <li>Front-left rail: physical player chip stack tray (look at chips & click to pick up or stack!).</li>
 * </ul>
 */
public class RouletteTableBlockEntity extends DiegeticTableBlockEntity {
	public static final int SPOT_COUNT = 46;
	public static final int SPOT_DOZEN_1 = 37;
	public static final int SPOT_DOZEN_2 = 38;
	public static final int SPOT_DOZEN_3 = 39;
	public static final int SPOT_LOW = 40;
	public static final int SPOT_EVEN = 41;
	public static final int SPOT_RED = 42;
	public static final int SPOT_BLACK = 43;
	public static final int SPOT_ODD = 44;
	public static final int SPOT_HIGH = 45;

	public static final int SPIN_DURATION = 85; // 4.25 seconds

	/** Authentic European single-zero wheel order. */
	public static final int[] WHEEL_ORDER = {
			0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
			5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
	};

	private static final Set<Integer> RED_NUMS = Set.of(
			1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

	// Shared layout constants (table space u in [0,3], v in [0,2])
	public static final float WHEEL_CX = 0.54f;
	public static final float WHEEL_CZ = 1.16f;
	public static final float WHEEL_R = 0.42f;

	public static final float RAIL_U0 = 0.10f, RAIL_V0 = 0.08f, RAIL_U1 = 0.98f, RAIL_V1 = 0.36f;

	public static final float GRID_U0 = 1.24f;
	public static final float CELL_W = 0.135f; // 12 * 0.135 = 1.62 -> ends at 2.86
	public static final float GRID_V0 = 0.80f;
	public static final float CELL_H = 0.34f;  // 3 * 0.34 = 1.02 -> ends at 1.82

	private final int[] bets = new int[SPOT_COUNT];
	private boolean spinning;
	private int spinTicks;
	private int targetNumber = -1;
	private int lastNumber = -1;
	private int lastPayout;
	private int highlightTimer;

	public RouletteTableBlockEntity(BlockPos pos, BlockState state) {
		super(Casinos.ROULETTE_ENTITY, pos, state);
	}

	@Override
	public float[] railBounds() {
		return new float[] {RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1};
	}

	public static boolean isRed(int n) {
		return RED_NUMS.contains(n);
	}

	public static int wheelIndexOf(int number) {
		for (int i = 0; i < WHEEL_ORDER.length; i++) {
			if (WHEEL_ORDER[i] == number) return i;
		}
		return 0;
	}

	public int betAt(int spot) {
		return spot >= 0 && spot < SPOT_COUNT ? bets[spot] : 0;
	}

	public int totalWager() {
		int sum = 0;
		for (int b : bets) sum += b;
		return sum;
	}

	public boolean isSpinning() {
		return spinning;
	}

	public int spinTicks() {
		return spinTicks;
	}

	public int targetNumber() {
		return targetNumber;
	}

	public int lastNumber() {
		return lastNumber;
	}

	public boolean highlightWinner() {
		return highlightTimer > 0 && lastNumber >= 0;
	}

	/** Center (u, v) on the table for any bet spot 0..45 (used for 3D chip placement & felt labels). */
	public static float[] spotBounds(int spot) {
		if (spot == 0) {
			return new float[] {1.06f, GRID_V0, 1.24f, GRID_V0 + 3 * CELL_H};
		}
		if (spot >= 1 && spot <= 36) {
			int col = (spot - 1) / 3;
			int row = (spot - 1) % 3;
			float u0 = GRID_U0 + col * CELL_W;
			float v0 = GRID_V0 + row * CELL_H;
			return new float[] {u0, v0, u0 + CELL_W, v0 + CELL_H};
		}
		if (spot >= SPOT_DOZEN_1 && spot <= SPOT_DOZEN_3) {
			int idx = spot - SPOT_DOZEN_1;
			float u0 = GRID_U0 + idx * (4 * CELL_W);
			return new float[] {u0, 0.50f, u0 + 4 * CELL_W, 0.78f};
		}
		if (spot >= SPOT_LOW && spot <= SPOT_HIGH) {
			int idx = spot - SPOT_LOW;
			float u0 = GRID_U0 + idx * (2 * CELL_W);
			return new float[] {u0, 0.16f, u0 + 2 * CELL_W, 0.48f};
		}
		return new float[] {1.5f, 1.0f, 1.6f, 1.1f};
	}

	public static String spotLabel(int spot) {
		if (spot == 0) return "0 GREEN (35:1)";
		if (spot >= 1 && spot <= 36) return spot + (isRed(spot) ? " RED" : " BLACK") + " (35:1)";
		return switch (spot) {
			case SPOT_DOZEN_1 -> "1st 12 (2:1)";
			case SPOT_DOZEN_2 -> "2nd 12 (2:1)";
			case SPOT_DOZEN_3 -> "3rd 12 (2:1)";
			case SPOT_LOW -> "1 - 18 (1:1)";
			case SPOT_EVEN -> "EVEN (1:1)";
			case SPOT_RED -> "RED (1:1)";
			case SPOT_BLACK -> "BLACK (1:1)";
			case SPOT_ODD -> "ODD (1:1)";
			case SPOT_HIGH -> "19 - 36 (1:1)";
			default -> "";
		};
	}

	private static int hitSpot(double u, double v) {
		for (int s = 0; s < SPOT_COUNT; s++) {
			float[] b = spotBounds(s);
			if (u >= b[0] && u <= b[2] && v >= b[1] && v <= b[3]) {
				return s;
			}
		}
		return -1;
	}

	private static boolean inWheel(double u, double v) {
		double du = u - WHEEL_CX;
		double dv = v - WHEEL_CZ;
		return du * du + dv * dv <= (WHEEL_R + 0.06) * (WHEEL_R + 0.06);
	}

	private static boolean inRail(double u, double v) {
		return u >= RAIL_U0 && u <= RAIL_U1 && v >= RAIL_V0 && v <= RAIL_V1;
	}

	@Override
	public @Nullable HoverZone hoverAt(double u, double v, ItemStack held, boolean sneaking) {
		if (inRail(u, v)) {
			return buildRailHover(u, held, sneaking, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1);
		}
		if (inWheel(u, v)) {
			String title = spinning ? "WHEEL SPINNING..." : "ROULETTE WHEEL";
			String hint = spinning
					? "No more bets!"
					: totalWager() > 0 ? "R-Click: SPIN! ($" + totalWager() + " wagered)" : "Place chips on board, or R-Click to free-spin";
			return new HoverZone(title, hint, 0x45E8FF,
					WHEEL_CX - WHEEL_R, WHEEL_CZ - WHEEL_R, WHEEL_CX + WHEEL_R, WHEEL_CZ + WHEEL_R);
		}
		int spot = hitSpot(u, v);
		if (spot >= 0) {
			float[] b = spotBounds(spot);
			int placed = bets[spot];
			String title = spotLabel(spot) + (placed > 0 ? "  [$" + placed + "]" : "");
			String hint;
			if (spinning) {
				hint = "Spinning — bets locked";
			} else if (sneaking && !CasinoChipItem.isChip(held) && placed > 0) {
				hint = "Shift+R-Click: Take $" + placed + " bet back";
			} else if (CasinoChipItem.isChip(held)) {
				hint = "R-Click: Bet $" + CasinoChipItem.valueOf(held) + " Chip";
			} else if (railChips() > 0) {
				hint = "R-Click: Bet $1 from rail" + (placed > 0 ? " | Shift: Remove" : "");
			} else {
				hint = placed > 0 ? "Shift+R-Click: Pick up bet" : "Hold Casino Chips to bet";
			}
			int accent = spot == 0 ? 0x33FF66 : (spot <= 36 && isRed(spot)) || spot == SPOT_RED ? 0xFF4D4D : 0xFFD84D;
			return new HoverZone(title, hint, accent, b[0], b[1], b[2], b[3]);
		}
		return null;
	}

	@Override
	public void onTableInteract(ServerPlayer player, ItemStack held, double u, double v) {
		if (!(level instanceof ServerLevel sl)) return;
		Vec3 fxPos = TableCoords.tableToWorld(worldPosition, facing(), u, TableCoords.SURFACE_Y + 0.08, v);

		// 1. Rail chip tray: stack chips down or look at your chips & pick them up!
		if (inRail(u, v)) {
			if (handleRailTrayClick(player, held, u, RAIL_U0, RAIL_U1)) {
				sl.playSound(null, fxPos.x, fxPos.y, fxPos.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.55f, 1.6f);
			} else {
				player.sendOverlayMessage(Component.literal("Buy Chips 1:1 with Emeralds at a Cashier Cage!").withStyle(ChatFormatting.YELLOW));
			}
			return;
		}

		// 2. Click wheel to SPIN!
		if (inWheel(u, v)) {
			if (spinning) return;
			spinning = true;
			spinTicks = 0;
			targetNumber = sl.getRandom().nextInt(37);
			highlightTimer = 0;
			showBanner("NO MORE BETS!", 0x45E8FF, SPIN_DURATION);
			sl.playSound(null, fxPos.x, fxPos.y, fxPos.z, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.9f, 1.3f);
			sync();
			return;
		}

		// 3. Click any Roulette bet spot!
		int spot = hitSpot(u, v);
		if (spot >= 0) {
			if (spinning) {
				player.sendOverlayMessage(Component.literal("Wheel is spinning — no more bets!").withStyle(ChatFormatting.RED));
				return;
			}
			// Shift+Click with empty hand removes bet on that spot back to your rail/hand
			if (player.isShiftKeyDown() && !CasinoChipItem.isChip(held) && bets[spot] > 0) {
				int back = bets[spot];
				bets[spot] = 0;
				addRailPayout(back);
				sl.playSound(null, fxPos.x, fxPos.y, fxPos.z, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.BLOCKS, 0.6f, 1.4f);
				sync();
				return;
			}
			int wager = consumeWager(player, held);
			if (wager <= 0) {
				player.sendOverlayMessage(Component.literal("Hold Casino Chips (or stack them on your rail) to bet!")
						.withStyle(ChatFormatting.YELLOW));
				return;
			}
			bets[spot] += wager;
			sl.playSound(null, fxPos.x, fxPos.y, fxPos.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, 1.75f);
			sync();
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, RouletteTableBlockEntity table) {
		if (!(level instanceof ServerLevel sl)) return;
		table.tickBanner();
		if (table.highlightTimer > 0) {
			table.highlightTimer--;
			if (table.highlightTimer == 0) table.sync();
		}
		if (!table.spinning) return;

		table.spinTicks++;
		// Suspenseful ball-clicking sound as wheel slows down!
		int clickStep = table.spinTicks < 35 ? 3 : table.spinTicks < 60 ? 5 : table.spinTicks < 76 ? 8 : 12;
		if (table.spinTicks % clickStep == 0) {
			Vec3 w = TableCoords.tableToWorld(pos, table.facing(), WHEEL_CX, TableCoords.SURFACE_Y + 0.15, WHEEL_CZ);
			sl.playSound(null, w.x, w.y, w.z, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS,
					0.45f, 1.2f + (1.0f - (float) table.spinTicks / SPIN_DURATION) * 0.6f);
		}
		if (table.spinTicks % 2 == 0) {
			table.sync();
		}

		if (table.spinTicks >= SPIN_DURATION) {
			table.finishSpin(sl);
		}
	}

	private void finishSpin(ServerLevel sl) {
		spinning = false;
		lastNumber = targetNumber;
		highlightTimer = 140;

		int totalBet = totalWager();
		int payout = 0;

		// Straight up (35:1 -> 36x total return)
		payout += bets[lastNumber] * 36;
		if (lastNumber > 0) {
			// Dozens (2:1 -> 3x return)
			if (lastNumber <= 12) payout += bets[SPOT_DOZEN_1] * 3;
			else if (lastNumber <= 24) payout += bets[SPOT_DOZEN_2] * 3;
			else payout += bets[SPOT_DOZEN_3] * 3;

			// Even money (1:1 -> 2x return)
			if (lastNumber <= 18) payout += bets[SPOT_LOW] * 2;
			else payout += bets[SPOT_HIGH] * 2;
			if (lastNumber % 2 == 0) payout += bets[SPOT_EVEN] * 2;
			else payout += bets[SPOT_ODD] * 2;
			if (isRed(lastNumber)) payout += bets[SPOT_RED] * 2;
			else payout += bets[SPOT_BLACK] * 2;
		}

		// Clear board bets
		for (int i = 0; i < SPOT_COUNT; i++) bets[i] = 0;
		lastPayout = payout;
		addRailPayout(payout);

		String colStr = lastNumber == 0 ? "GREEN" : isRed(lastNumber) ? "RED" : "BLACK";
		Vec3 center = TableCoords.tableToWorld(worldPosition, facing(), 1.5, TableCoords.SURFACE_Y + 0.3, 1.0);
		if (payout > 0) {
			showBanner(lastNumber + " " + colStr + " — WON $" + payout + "!", 0x4CFF88, 120);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 1.4f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y, center.z, 24, 0.8, 0.3, 0.5, 0.04);
		} else if (totalBet > 0) {
			showBanner(lastNumber + " " + colStr + " — HOUSE WINS", 0xFF5555, 100);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.5f, 0.9f);
		} else {
			showBanner("LANDED: " + lastNumber + " " + colStr, 0xFFD84D, 100);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
		}
		sync();
	}

	@Override
	public int activeBetChips() {
		return totalWager();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		saveRail(output);
		output.putBoolean("spinning", spinning);
		output.putInt("spin_ticks", spinTicks);
		output.putInt("target_num", targetNumber);
		output.putInt("last_num", lastNumber);
		output.putInt("last_payout", lastPayout);
		output.putInt("hl_timer", highlightTimer);
		output.putString("banner", lastBanner);
		output.putInt("banner_col", lastBannerColor);
		output.putInt("banner_t", bannerTimer);
		output.putIntArray("bets", bets);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		loadRail(input);
		spinning = input.getBooleanOr("spinning", false);
		spinTicks = input.getIntOr("spin_ticks", 0);
		targetNumber = input.getIntOr("target_num", -1);
		lastNumber = input.getIntOr("last_num", -1);
		lastPayout = input.getIntOr("last_payout", 0);
		highlightTimer = input.getIntOr("hl_timer", 0);
		lastBanner = input.getStringOr("banner", "");
		lastBannerColor = input.getIntOr("banner_col", 0xFFD84D);
		bannerTimer = input.getIntOr("banner_t", 0);
		int[] loaded = input.getIntArray("bets").orElse(new int[0]);
		for (int i = 0; i < SPOT_COUNT; i++) {
			bets[i] = i < loaded.length ? loaded[i] : 0;
		}
	}
}
