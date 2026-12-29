package com.jheinz.tomyen.casino;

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
 * Full Authentic Vegas Diegetic 3x2 Craps Table (24 bet zones, zero GUI!):
 * <ul>
 *   <li>Pass Line, Don't Pass, Field.</li>
 *   <li>Buy/Place 4, 5, 6, 8, 9, 10 — STAY UP on the number when hit (paying profit straight to your rail!).</li>
 *   <li>Lay (Lose) 4, 5, 6, 8, 9, 10 — win when 7 rolls before that number!</li>
 *   <li>Small (Little 2-6, 30:1), All (Make 'Em All 2-12, 150:1), Tall (Big 8-12, 30:1) with live hit tracker!</li>
 *   <li>Any 7 (4:1), Hard 4 (7:1), Hard 10 (7:1), Hard 6 (9:1), Hard 8 (9:1) — Hardways stay up on win!</li>
 *   <li>The Horn (2, 3, 11, 12 — 27:4 on 2/12, 3:1 on 3/11).</li>
 *   <li>Real 3D rigid-body physics dice — look directly over the dice wherever they rest and click to throw!</li>
 * </ul>
 */
public class CrapsTableBlockEntity extends DiegeticTableBlockEntity {
	public static final int BET_PASS = 0;
	public static final int BET_DONT_PASS = 1;
	public static final int BET_FIELD = 2;

	public static final int BET_PLACE_4 = 3;
	public static final int BET_PLACE_5 = 4;
	public static final int BET_PLACE_6 = 5;
	public static final int BET_PLACE_8 = 6;
	public static final int BET_PLACE_9 = 7;
	public static final int BET_PLACE_10 = 8;

	public static final int BET_LAY_4 = 9;
	public static final int BET_LAY_5 = 10;
	public static final int BET_LAY_6 = 11;
	public static final int BET_LAY_8 = 12;
	public static final int BET_LAY_9 = 13;
	public static final int BET_LAY_10 = 14;

	public static final int BET_SMALL = 15;
	public static final int BET_ALL = 16;
	public static final int BET_TALL = 17;

	public static final int BET_ANY_7 = 18;
	public static final int BET_HARD_4 = 19;
	public static final int BET_HARD_10 = 20;
	public static final int BET_HARD_6 = 21;
	public static final int BET_HARD_8 = 22;
	public static final int BET_HORN = 23;
	public static final int BET_COUNT = 24;

	public static final int[] POINT_NUMS = {4, 5, 6, 8, 9, 10};
	public static final int SMALL_MASK = (1 << 2) | (1 << 3) | (1 << 4) | (1 << 5) | (1 << 6);
	public static final int TALL_MASK = (1 << 8) | (1 << 9) | (1 << 10) | (1 << 11) | (1 << 12);
	public static final int ALL_MASK = SMALL_MASK | TALL_MASK;

	public static final int ROLL_DURATION = CrapsDicePhysics.SIM_TICKS;
	public static final float RAIL_U0 = 0.10f, RAIL_V0 = 0.08f, RAIL_U1 = 1.12f, RAIL_V1 = 0.34f;
	private static final float DIE_PICK_RADIUS = 0.17f;

	private final int[] bets = new int[BET_COUNT];
	private int point; // 0 = OFF (come-out), else 4/5/6/8/9/10
	private int atsHitMask; // bitmask of rolled numbers 2..6 & 8..12 since last 7!
	private boolean rolling;
	private int rollTicks;
	private long rollSeed;
	private float rollStartU1 = CrapsDicePhysics.DEFAULT_U1;
	private float rollStartV1 = CrapsDicePhysics.DEFAULT_V1;
	private float rollStartU2 = CrapsDicePhysics.DEFAULT_U2;
	private float rollStartV2 = CrapsDicePhysics.DEFAULT_V2;
	private float die1U = CrapsDicePhysics.DEFAULT_U1;
	private float die1V = CrapsDicePhysics.DEFAULT_V1;
	private float die2U = CrapsDicePhysics.DEFAULT_U2;
	private float die2V = CrapsDicePhysics.DEFAULT_V2;
	private int die1 = 6;
	private int die2 = 5;
	private transient boolean @Nullable [] bounceTicks;

	public CrapsTableBlockEntity(BlockPos pos, BlockState state) {
		super(Casinos.CRAPS_ENTITY, pos, state);
	}

	@Override
	public float[] railBounds() {
		return new float[] {RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1};
	}

	public int betAt(int spot) {
		return spot >= 0 && spot < BET_COUNT ? bets[spot] : 0;
	}

	public int point() { return point; }
	public int atsHitMask() { return atsHitMask; }
	public boolean isRolling() { return rolling; }
	public int rollTicks() { return rollTicks; }
	public long rollSeed() { return rollSeed; }

	public float rollStartU1() { return rollStartU1; }
	public float rollStartV1() { return rollStartV1; }
	public float rollStartU2() { return rollStartU2; }
	public float rollStartV2() { return rollStartV2; }

	public float die1U() { return die1U; }
	public float die1V() { return die1V; }
	public float die2U() { return die2U; }
	public float die2V() { return die2V; }

	public int die1() { return die1; }
	public int die2() { return die2; }

	public static float[] betBounds(int spot) {
		if (spot >= BET_PLACE_4 && spot <= BET_PLACE_10) {
			int i = spot - BET_PLACE_4;
			float u0 = 0.10f + i * 0.312f;
			return new float[] {u0, 1.20f, u0 + 0.300f, 1.60f};
		}
		if (spot >= BET_LAY_4 && spot <= BET_LAY_10) {
			int i = spot - BET_LAY_4;
			float u0 = 0.10f + i * 0.312f;
			return new float[] {u0, 1.63f, u0 + 0.300f, 1.88f};
		}
		return switch (spot) {
			case BET_PASS -> new float[] {0.10f, 0.38f, 1.96f, 0.62f};
			case BET_DONT_PASS -> new float[] {0.10f, 0.65f, 0.98f, 0.90f};
			case BET_FIELD -> new float[] {1.02f, 0.65f, 1.96f, 0.90f};
			case BET_SMALL -> new float[] {0.10f, 0.94f, 0.70f, 1.16f};
			case BET_ALL -> new float[] {0.73f, 0.94f, 1.33f, 1.16f};
			case BET_TALL -> new float[] {1.36f, 0.94f, 1.96f, 1.16f};
			case BET_ANY_7 -> new float[] {2.04f, 1.62f, 2.90f, 1.88f};
			case BET_HARD_4 -> new float[] {2.04f, 1.32f, 2.45f, 1.59f};
			case BET_HARD_10 -> new float[] {2.49f, 1.32f, 2.90f, 1.59f};
			case BET_HARD_6 -> new float[] {2.04f, 1.02f, 2.45f, 1.29f};
			case BET_HARD_8 -> new float[] {2.49f, 1.02f, 2.90f, 1.29f};
			case BET_HORN -> new float[] {2.04f, 0.72f, 2.90f, 0.99f};
			default -> new float[] {1.0f, 1.0f, 1.1f, 1.1f};
		};
	}

	public static String betLabel(int spot) {
		return switch (spot) {
			case BET_PASS -> "PASS LINE (1:1)";
			case BET_DONT_PASS -> "DON'T PASS (1:1)";
			case BET_FIELD -> "FIELD 2,3,4,9,10,11,12 (2x on 2,12)";
			case BET_PLACE_4 -> "BUY 4 (2:1, stays up)";
			case BET_PLACE_5 -> "PLACE 5 (7:5, stays up)";
			case BET_PLACE_6 -> "PLACE 6 (7:6, stays up)";
			case BET_PLACE_8 -> "PLACE 8 (7:6, stays up)";
			case BET_PLACE_9 -> "PLACE 9 (7:5, stays up)";
			case BET_PLACE_10 -> "BUY 10 (2:1, stays up)";
			case BET_LAY_4 -> "LAY / LOSE 4 (1:2 on 7)";
			case BET_LAY_5 -> "LAY / LOSE 5 (2:3 on 7)";
			case BET_LAY_6 -> "LAY / LOSE 6 (5:6 on 7)";
			case BET_LAY_8 -> "LAY / LOSE 8 (5:6 on 7)";
			case BET_LAY_9 -> "LAY / LOSE 9 (2:3 on 7)";
			case BET_LAY_10 -> "LAY / LOSE 10 (1:2 on 7)";
			case BET_SMALL -> "SMALL / LITTLE 2-6 (30:1)";
			case BET_ALL -> "ALL / MAKE 'EM ALL (150:1)";
			case BET_TALL -> "TALL / BIG 8-12 (30:1)";
			case BET_ANY_7 -> "ANY 7 (4:1)";
			case BET_HARD_4 -> "HARD 4 [2+2] (7:1)";
			case BET_HARD_10 -> "HARD 10 [5+5] (7:1)";
			case BET_HARD_6 -> "HARD 6 [3+3] (9:1)";
			case BET_HARD_8 -> "HARD 8 [4+4] (9:1)";
			case BET_HORN -> "THE HORN [2,3,11,12]";
			default -> "";
		};
	}

	private static boolean inBox(double u, double v, float u0, float v0, float u1, float v1) {
		return u >= u0 && u <= u1 && v >= v0 && v <= v1;
	}

	private static int hitBet(double u, double v) {
		for (int i = 0; i < BET_COUNT; i++) {
			float[] b = betBounds(i);
			if (inBox(u, v, b[0], b[1], b[2], b[3])) return i;
		}
		return -1;
	}

	/** True when the player's crosshair is aimed directly over either physical die on the table! */
	public boolean isOverDice(double u, double v) {
		if (rolling) return false;
		double d1Sq = (u - die1U) * (u - die1U) + (v - die1V) * (v - die1V);
		double d2Sq = (u - die2U) * (u - die2U) + (v - die2V) * (v - die2V);
		double rSq = DIE_PICK_RADIUS * DIE_PICK_RADIUS;
		return d1Sq <= rSq || d2Sq <= rSq;
	}

	private float[] diceHoverBox(double u, double v) {
		float dist = (float) Math.hypot(die2U - die1U, die2V - die1V);
		float pad = 0.11f;
		if (dist < 0.55f) {
			return new float[] {
					Math.min(die1U, die2U) - pad, Math.min(die1V, die2V) - pad,
					Math.max(die1U, die2U) + pad, Math.max(die1V, die2V) + pad
			};
		}
		double d1Sq = (u - die1U) * (u - die1U) + (v - die1V) * (v - die1V);
		double d2Sq = (u - die2U) * (u - die2U) + (v - die2V) * (v - die2V);
		float cx = d1Sq <= d2Sq ? die1U : die2U;
		float cz = d1Sq <= d2Sq ? die1V : die2V;
		return new float[] {cx - pad, cz - pad, cx + pad, cz + pad};
	}

	private String atsProgress(int mask) {
		int hit = Integer.bitCount(atsHitMask & mask);
		int total = Integer.bitCount(mask);
		return hit + "/" + total;
	}

	@Override
	public @Nullable HoverZone hoverAt(double u, double v, ItemStack held, boolean sneaking) {
		// Priority 1: Directly over the physical 3D dice!
		if (isOverDice(u, v)) {
			float[] db = diceHoverBox(u, v);
			String pTxt = point == 0 ? "COME-OUT (Puck OFF)" : "POINT IS " + point;
			return new HoverZone("THROW DICE  [" + die1 + " + " + die2 + " = " + (die1 + die2) + "]",
					"R-Click: Throw across table! (" + pTxt + ")",
					0xFF5555, db[0], db[1], db[2], db[3]);
		}
		if (inBox(u, v, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1)) {
			return buildRailHover(u, held, sneaking, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1);
		}
		int spot = hitBet(u, v);
		if (spot >= 0) {
			float[] b = betBounds(spot);
			int placed = bets[spot];
			String extra = "";
			if (spot == BET_SMALL) extra = " [" + atsProgress(SMALL_MASK) + "]";
			else if (spot == BET_ALL) extra = " [" + atsProgress(ALL_MASK) + "]";
			else if (spot == BET_TALL) extra = " [" + atsProgress(TALL_MASK) + "]";

			String title = betLabel(spot) + extra + (placed > 0 ? "  [$" + placed + "]" : "");
			String hint = rolling ? "Dice rolling across the felt!"
					: sneaking && !CasinoChipItem.isChip(held) && placed > 0 ? "Shift+R-Click: Pull $" + placed + " down to rail"
					: CasinoChipItem.isChip(held) ? "R-Click: Bet $" + CasinoChipItem.valueOf(held)
					: railChips() > 0 ? "R-Click: Bet $1 from rail" : "Hold Casino Chips to bet";
			int accent = (spot >= BET_LAY_4 && spot <= BET_LAY_10) ? 0xFF7766
					: (spot >= BET_SMALL && spot <= BET_TALL) ? 0xFFD84D
					: (spot == BET_HORN) ? 0xFF9944
					: 0x4CFF88;
			return new HoverZone(title, hint, accent, b[0], b[1], b[2], b[3]);
		}
		return null;
	}

	@Override
	public void onTableInteract(ServerPlayer player, ItemStack held, double u, double v) {
		if (!(level instanceof ServerLevel sl)) return;
		Vec3 fx = TableCoords.tableToWorld(worldPosition, facing(), u, TableCoords.SURFACE_Y + 0.1, v);

		// 1. Click directly over the 3D dice to throw them across the table!
		if (isOverDice(u, v)) {
			if (rolling) return;
			rolling = true;
			rollTicks = 0;
			rollStartU1 = die1U;
			rollStartV1 = die1V;
			rollStartU2 = die2U;
			rollStartV2 = die2V;
			rollSeed = sl.getRandom().nextLong();
			if (rollSeed == 0L) rollSeed = 1L;

			CrapsDicePhysics.Outcome out = CrapsDicePhysics.simulateOutcome(
					rollSeed, rollStartU1, rollStartV1, rollStartU2, rollStartV2);
			die1 = out.die1();
			die2 = out.die2();
			die1U = out.endU1();
			die1V = out.endV1();
			die2U = out.endU2();
			die2V = out.endV2();
			bounceTicks = out.bounceTicks();

			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75f, 1.55f);
			showBanner("SHOOTER ROLLS...", 0x45E8FF, ROLL_DURATION);
			sync();
			return;
		}

		if (inBox(u, v, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1)) {
			if (handleRailTrayClick(player, held, u, RAIL_U0, RAIL_U1)) {
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.55f, 1.6f);
			} else {
				player.sendOverlayMessage(Component.literal("Buy Chips 1:1 with Emeralds at a Cashier Cage!").withStyle(ChatFormatting.YELLOW));
			}
			return;
		}

		int spot = hitBet(u, v);
		if (spot >= 0) {
			if (rolling) return;
			if (player.isShiftKeyDown() && !CasinoChipItem.isChip(held) && bets[spot] > 0) {
				addRailPayout(bets[spot]);
				bets[spot] = 0;
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.BLOCKS, 0.6f, 1.4f);
				sync();
				return;
			}
			int wager = consumeWager(player, held);
			if (wager <= 0) {
				player.sendOverlayMessage(Component.literal("Hold Casino Chips (or stack on rail) to bet!").withStyle(ChatFormatting.YELLOW));
				return;
			}
			bets[spot] += wager;
			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, 1.75f);
			sync();
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CrapsTableBlockEntity table) {
		if (!(level instanceof ServerLevel sl)) return;
		table.tickBanner();
		if (!table.rolling) return;

		table.rollTicks++;
		if (table.bounceTicks != null && table.rollTicks < table.bounceTicks.length && table.bounceTicks[table.rollTicks]) {
			CrapsDicePhysics.Frame fr = CrapsDicePhysics.sampleAtTime(
					table.rollSeed, table.rollStartU1, table.rollStartV1, table.rollStartU2, table.rollStartV2, table.rollTicks);
			float avgU = (fr.d1().u() + fr.d2().u()) * 0.5f;
			float avgV = (fr.d1().v() + fr.d2().v()) * 0.5f;
			Vec3 w = TableCoords.tableToWorld(pos, table.facing(), avgU, TableCoords.SURFACE_Y + 0.12, avgV);
			float vol = Math.max(0.25f, 0.72f - table.rollTicks * 0.011f);
			sl.playSound(null, w.x, w.y, w.z, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS,
					vol, 1.05f + (table.rollTicks % 5) * 0.08f);
		}
		table.sync();

		if (table.rollTicks >= ROLL_DURATION) {
			table.resolveRoll(sl);
		}
	}

	private void resolveRoll(ServerLevel sl) {
		rolling = false;
		bounceTicks = null;
		int sum = die1 + die2;
		boolean hard = die1 == die2;
		int won = 0;
		int lost = 0;
		String bonusNote = "";

		// 1. Single-roll bets: FIELD, ANY 7, THE HORN
		if (bets[BET_FIELD] > 0) {
			int b = bets[BET_FIELD];
			bets[BET_FIELD] = 0;
			if (sum == 2 || sum == 12) won += b * 3; // 2:1
			else if (sum == 3 || sum == 4 || sum == 9 || sum == 10 || sum == 11) won += b * 2; // 1:1
			else lost += b;
		}
		if (bets[BET_ANY_7] > 0) {
			int b = bets[BET_ANY_7];
			bets[BET_ANY_7] = 0;
			if (sum == 7) won += b * 5; // 4:1
			else lost += b;
		}
		if (bets[BET_HORN] > 0) {
			int b = bets[BET_HORN];
			bets[BET_HORN] = 0;
			if (sum == 2 || sum == 12) {
				// Authentic Horn 27:4 profit (+ bet back), min 7:1 on small bets
				int profit = Math.max(b * 7, (int) Math.round(b * 6.75));
				won += b + profit;
			} else if (sum == 3 || sum == 11) {
				// Authentic Horn 3:1 profit (+ bet back)
				won += b * 4;
			} else {
				lost += b;
			}
		}

		// 2. Hardways (4, 6, 8, 10) — STAY UP on a hard win (profit paid to rail!), lose on 7 or easy roll!
		int[] hardSpots = {BET_HARD_4, BET_HARD_6, BET_HARD_8, BET_HARD_10};
		int[] hardNums = {4, 6, 8, 10};
		int[] hardMult = {7, 9, 9, 7};
		for (int i = 0; i < hardSpots.length; i++) {
			int spot = hardSpots[i];
			int b = bets[spot];
			if (b <= 0) continue;
			if (sum == hardNums[i] && hard) {
				won += b * hardMult[i]; // Profit goes to rail; bet STAYS UP on Hardway!
			} else if (sum == 7 || sum == hardNums[i]) {
				lost += b;
				bets[spot] = 0;
			}
		}

		// 3. Buy / Place bets (4, 5, 6, 8, 9, 10) — STAY UP on the number when hit!
		//    Working whenever hit; only cleared on a point-phase 7-out!
		for (int i = 0; i < POINT_NUMS.length; i++) {
			int spot = BET_PLACE_4 + i;
			int b = bets[spot];
			if (b <= 0) continue;
			if (sum == POINT_NUMS[i]) {
				// 4 & 10: Buy true 2:1 (minus 5% vig on big bets); 5 & 9: 7:5; 6 & 8: 7:6
				int profit = switch (POINT_NUMS[i]) {
					case 4, 10 -> Math.max(1, b * 2 - (b / 20));
					case 5, 9 -> Math.max(1, (int) Math.round(b * 1.4));
					default -> Math.max(1, (int) Math.round(b * (7.0 / 6.0)));
				};
				won += profit; // Profit goes straight to rail — original bet STAYS UP on the number!
			} else if (sum == 7 && point != 0) {
				lost += b;
				bets[spot] = 0;
			}
		}

		// 4. Lay / Lose bets (4, 5, 6, 8, 9, 10) — ALWAYS working: win on 7, lose if the number rolls!
		for (int i = 0; i < POINT_NUMS.length; i++) {
			int spot = BET_LAY_4 + i;
			int b = bets[spot];
			if (b <= 0) continue;
			if (sum == 7) {
				int profit = switch (POINT_NUMS[i]) {
					case 4, 10 -> Math.max(1, (int) Math.round(b * 0.5) - (b / 40)); // 1:2
					case 5, 9 -> Math.max(1, (int) Math.round(b * (2.0 / 3.0)) - (b / 40)); // 2:3
					default -> Math.max(1, (int) Math.round(b * (5.0 / 6.0)) - (b / 40)); // 5:6
				};
				won += b + profit;
				bets[spot] = 0;
			} else if (sum == POINT_NUMS[i]) {
				lost += b;
				bets[spot] = 0;
			}
		}

		// 5. Small (Little 2-6) / Tall (Big 8-12) / All (Make 'Em All 2-12) bonus bets!
		if (sum == 7) {
			// Any 7 wipes Small/Tall/All progress & bets!
			atsHitMask = 0;
			for (int s : new int[] {BET_SMALL, BET_ALL, BET_TALL}) {
				if (bets[s] > 0) {
					lost += bets[s];
					bets[s] = 0;
				}
			}
		} else {
			atsHitMask |= (1 << sum);
			if (bets[BET_SMALL] > 0 && (atsHitMask & SMALL_MASK) == SMALL_MASK) {
				won += bets[BET_SMALL] * 31; // 30:1!
				bets[BET_SMALL] = 0;
				bonusNote = " SMALL HIT (30:1)!";
			}
			if (bets[BET_TALL] > 0 && (atsHitMask & TALL_MASK) == TALL_MASK) {
				won += bets[BET_TALL] * 31; // 30:1!
				bets[BET_TALL] = 0;
				bonusNote += " TALL HIT (30:1)!";
			}
			if (bets[BET_ALL] > 0 && (atsHitMask & ALL_MASK) == ALL_MASK) {
				won += bets[BET_ALL] * 151; // 150:1!
				bets[BET_ALL] = 0;
				bonusNote = " MAKE 'EM ALL (150:1)!";
			}
			if ((atsHitMask & ALL_MASK) == ALL_MASK) {
				atsHitMask = 0; // Reset after completing the full board!
			}
		}

		// 6. Pass Line & Don't Pass + Point state machine
		String statusNote;
		if (point == 0) {
			if (sum == 7 || sum == 11) {
				if (bets[BET_PASS] > 0) { won += bets[BET_PASS] * 2; bets[BET_PASS] = 0; }
				if (bets[BET_DONT_PASS] > 0) { lost += bets[BET_DONT_PASS]; bets[BET_DONT_PASS] = 0; }
				statusNote = "NATURAL " + sum + "!";
			} else if (sum == 2 || sum == 3 || sum == 12) {
				if (bets[BET_PASS] > 0) { lost += bets[BET_PASS]; bets[BET_PASS] = 0; }
				if (bets[BET_DONT_PASS] > 0) {
					if (sum == 12) {
						addRailPayout(bets[BET_DONT_PASS]);
					} else {
						won += bets[BET_DONT_PASS] * 2;
					}
					bets[BET_DONT_PASS] = 0;
				}
				statusNote = "CRAPS " + sum + "!";
			} else {
				point = sum;
				statusNote = "POINT SET: " + point;
			}
		} else {
			if (sum == point) {
				if (bets[BET_PASS] > 0) { won += bets[BET_PASS] * 2; bets[BET_PASS] = 0; }
				if (bets[BET_DONT_PASS] > 0) { lost += bets[BET_DONT_PASS]; bets[BET_DONT_PASS] = 0; }
				statusNote = "HIT POINT " + point + "!";
				point = 0;
			} else if (sum == 7) {
				if (bets[BET_PASS] > 0) { lost += bets[BET_PASS]; bets[BET_PASS] = 0; }
				if (bets[BET_DONT_PASS] > 0) { won += bets[BET_DONT_PASS] * 2; bets[BET_DONT_PASS] = 0; }
				statusNote = "SEVEN OUT!";
				point = 0;
			} else {
				statusNote = "ROLLED " + sum + " (POINT " + point + ")";
			}
		}

		addRailPayout(won);
		Vec3 center = TableCoords.tableToWorld(worldPosition, facing(), 1.5, TableCoords.SURFACE_Y + 0.25, 1.0);
		if (won > 0) {
			showBanner(statusNote + bonusNote + "  +$" + won + "!", 0x4CFF88, 120);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.45f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y, center.z, 24, 0.7, 0.25, 0.4, 0.04);
		} else if (lost > 0) {
			showBanner(statusNote + "  (-$" + lost + ")", 0xFF5555, 100);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.5f, 0.9f);
		} else {
			showBanner(statusNote, 0xFFD84D, 90);
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.55f, 1.25f);
		}
		sync();
	}

	@Override
	public int activeBetChips() {
		int sum = 0;
		for (int b : bets) sum += b;
		return sum;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		saveRail(output);
		output.putInt("point", point);
		output.putInt("ats_mask", atsHitMask);
		output.putBoolean("rolling", rolling);
		output.putInt("roll_ticks", rollTicks);
		output.putLong("roll_seed", rollSeed);
		output.putFloat("rs_u1", rollStartU1);
		output.putFloat("rs_v1", rollStartV1);
		output.putFloat("rs_u2", rollStartU2);
		output.putFloat("rs_v2", rollStartV2);
		output.putFloat("d1_u", die1U);
		output.putFloat("d1_v", die1V);
		output.putFloat("d2_u", die2U);
		output.putFloat("d2_v", die2V);
		output.putInt("die1", die1);
		output.putInt("die2", die2);
		output.putIntArray("bets", bets);
		output.putString("banner", lastBanner);
		output.putInt("banner_col", lastBannerColor);
		output.putInt("banner_t", bannerTimer);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		loadRail(input);
		point = input.getIntOr("point", 0);
		atsHitMask = input.getIntOr("ats_mask", 0);
		rolling = input.getBooleanOr("rolling", false);
		rollTicks = input.getIntOr("roll_ticks", 0);
		rollSeed = input.getLongOr("roll_seed", 0L);
		rollStartU1 = input.getFloatOr("rs_u1", CrapsDicePhysics.DEFAULT_U1);
		rollStartV1 = input.getFloatOr("rs_v1", CrapsDicePhysics.DEFAULT_V1);
		rollStartU2 = input.getFloatOr("rs_u2", CrapsDicePhysics.DEFAULT_U2);
		rollStartV2 = input.getFloatOr("rs_v2", CrapsDicePhysics.DEFAULT_V2);
		die1U = input.getFloatOr("d1_u", CrapsDicePhysics.DEFAULT_U1);
		die1V = input.getFloatOr("d1_v", CrapsDicePhysics.DEFAULT_V1);
		die2U = input.getFloatOr("d2_u", CrapsDicePhysics.DEFAULT_U2);
		die2V = input.getFloatOr("d2_v", CrapsDicePhysics.DEFAULT_V2);
		die1 = input.getIntOr("die1", 6);
		die2 = input.getIntOr("die2", 5);
		int[] loaded = input.getIntArray("bets").orElse(new int[0]);
		for (int i = 0; i < BET_COUNT; i++) {
			bets[i] = i < loaded.length ? loaded[i] : 0;
		}
		lastBanner = input.getStringOr("banner", "");
		lastBannerColor = input.getIntOr("banner_col", 0xFFD84D);
		bannerTimer = input.getIntOr("banner_t", 0);
	}
}
