package com.jheinz.tomyen.casino;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Diegetic 3x2 Blackjack Table (zero GUI!):
 * <ul>
 *   <li>Cards encoded as {@code 0..51}: {@code rank = id % 13} (0=A, 1..9=2..10, 10=J, 11=Q, 12=K), {@code suit = id / 13} (0=♠, 1=♥, 2=♦, 3=♣).</li>
 *   <li>Natural Blackjack pays 3:2; standard win pays 1:1; Push refunds bet to your rail stack.</li>
 *   <li>Look directly at your rail chips, betting circle, or DEAL / HIT / STAND / DOUBLE felt plaques and right-click!</li>
 * </ul>
 */
public class BlackjackTableBlockEntity extends DiegeticTableBlockEntity {
	public static final int PHASE_BETTING = 0;
	public static final int PHASE_PLAYER = 1;
	public static final int PHASE_DEALER = 2;
	public static final int PHASE_SETTLED = 3;

	// Layout boxes in table space (u in [0,3], v in [0,2])
	public static final float RAIL_U0 = 0.10f, RAIL_V0 = 0.08f, RAIL_U1 = 0.88f, RAIL_V1 = 0.42f;
	public static final float BET_U0 = 1.02f, BET_V0 = 0.12f, BET_U1 = 1.54f, BET_V1 = 0.56f;

	public static final float DEAL_U0 = 1.66f, DEAL_V0 = 0.12f, DEAL_U1 = 2.42f, DEAL_V1 = 0.48f;
	public static final float HIT_U0 = 1.64f, HIT_V0 = 0.12f, HIT_U1 = 2.04f, HIT_V1 = 0.48f;
	public static final float STAND_U0 = 2.08f, STAND_V0 = 0.12f, STAND_U1 = 2.48f, STAND_V1 = 0.48f;
	public static final float DOUBLE_U0 = 2.52f, DOUBLE_V0 = 0.12f, DOUBLE_U1 = 2.90f, DOUBLE_V1 = 0.48f;

	private int phase = PHASE_BETTING;
	private int activeBet;
	private int lastBet;
	private int handSeq;
	private final List<Integer> playerHand = new ArrayList<>();
	private final List<Integer> dealerHand = new ArrayList<>();
	private int dealerStepTimer;

	public BlackjackTableBlockEntity(BlockPos pos, BlockState state) {
		super(Casinos.BLACKJACK_ENTITY, pos, state);
	}

	@Override
	public float[] railBounds() {
		return new float[] {RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1};
	}

	public int phase() {
		return phase;
	}

	public int activeBet() {
		return activeBet;
	}

	public int handSeq() {
		return handSeq;
	}

	public List<Integer> playerHand() {
		return playerHand;
	}

	public List<Integer> dealerHand() {
		return dealerHand;
	}

	public boolean isHoleCardHidden() {
		return phase == PHASE_PLAYER && dealerHand.size() >= 2;
	}

	public static String cardRank(int card) {
		return switch (card % 13) {
			case 0 -> "A";
			case 10 -> "J";
			case 11 -> "Q";
			case 12 -> "K";
			default -> Integer.toString((card % 13) + 1);
		};
	}

	public static String cardSuit(int card) {
		return switch ((card / 13) % 4) {
			case 0 -> "♠";
			case 1 -> "♥";
			case 2 -> "♦";
			default -> "♣";
		};
	}

	public static boolean isRedCard(int card) {
		int suit = (card / 13) % 4;
		return suit == 1 || suit == 2;
	}

	public static int handValue(List<Integer> hand) {
		int total = 0;
		int aces = 0;
		for (int c : hand) {
			int r = c % 13;
			if (r == 0) {
				aces++;
				total += 11;
			} else if (r >= 10) {
				total += 10;
			} else {
				total += r + 1;
			}
		}
		while (total > 21 && aces > 0) {
			total -= 10;
			aces--;
		}
		return total;
	}

	public static int cardPoints(int card) {
		int r = card % 13;
		if (r == 0) return 11;
		return r >= 10 ? 10 : r + 1;
	}

	private static boolean inBox(double u, double v, float u0, float v0, float u1, float v1) {
		return u >= u0 && u <= u1 && v >= v0 && v <= v1;
	}

	@Override
	public @Nullable HoverZone hoverAt(double u, double v, ItemStack held, boolean sneaking) {
		if (inBox(u, v, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1)) {
			return buildRailHover(u, held, sneaking, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1);
		}

		if (inBox(u, v, BET_U0, BET_V0, BET_U1, BET_V1)) {
			boolean canEditBet = phase == PHASE_BETTING || phase == PHASE_SETTLED;
			String title = "BETTING CIRCLE ($" + activeBet + ")";
			String hint = !canEditBet ? "Hand in progress"
					: sneaking && !CasinoChipItem.isChip(held) && activeBet > 0 ? "Shift+R-Click: Pull bet back"
					: CasinoChipItem.isChip(held) ? "R-Click: Bet $" + CasinoChipItem.valueOf(held)
					: railChips() > 0 ? "R-Click: Bet $1 from rail" : "Hold Casino Chips to bet";
			return new HoverZone(title, hint, 0x4CFF88, BET_U0, BET_V0, BET_U1, BET_V1);
		}

		if (phase == PHASE_BETTING || phase == PHASE_SETTLED) {
			if (inBox(u, v, DEAL_U0, DEAL_V0, DEAL_U1, DEAL_V1)) {
				String hint = activeBet > 0
						? "R-Click: Deal Cards ($" + activeBet + " bet)"
						: (lastBet > 0 && railChips() >= lastBet
								? "R-Click: Re-bet $" + lastBet + " & DEAL!"
								: "Place chips in Betting Circle first!");
				return new HoverZone("DEAL HAND", hint, 0x45E8FF, DEAL_U0, DEAL_V0, DEAL_U1, DEAL_V1);
			}
		} else if (phase == PHASE_PLAYER) {
			if (inBox(u, v, HIT_U0, HIT_V0, HIT_U1, HIT_V1)) {
				return new HoverZone("HIT", "R-Click: Draw another card (Hand: " + handValue(playerHand) + ")",
						0x4CFF88, HIT_U0, HIT_V0, HIT_U1, HIT_V1);
			}
			if (inBox(u, v, STAND_U0, STAND_V0, STAND_U1, STAND_V1)) {
				return new HoverZone("STAND", "R-Click: Hold at " + handValue(playerHand) + " (Dealer plays)",
						0xFF6666, STAND_U0, STAND_V0, STAND_U1, STAND_V1);
			}
			if (playerHand.size() == 2 && inBox(u, v, DOUBLE_U0, DOUBLE_V0, DOUBLE_U1, DOUBLE_V1)) {
				return new HoverZone("DOUBLE DOWN", "R-Click: Double bet (+$" + activeBet + ") & draw 1 card",
						0xFFD84D, DOUBLE_U0, DOUBLE_V0, DOUBLE_U1, DOUBLE_V1);
			}
		}
		return null;
	}

	@Override
	public void onTableInteract(ServerPlayer player, ItemStack held, double u, double v) {
		if (!(level instanceof ServerLevel sl)) return;
		Vec3 fx = TableCoords.tableToWorld(worldPosition, facing(), u, TableCoords.SURFACE_Y + 0.1, v);

		// 1. Rail chip tray
		if (inBox(u, v, RAIL_U0, RAIL_V0, RAIL_U1, RAIL_V1)) {
			if (handleRailTrayClick(player, held, u, RAIL_U0, RAIL_U1)) {
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.55f, 1.6f);
			} else {
				player.sendOverlayMessage(Component.literal("Buy Chips 1:1 with Emeralds at a Cashier Cage!").withStyle(ChatFormatting.YELLOW));
			}
			return;
		}

		// 2. Betting circle
		if (inBox(u, v, BET_U0, BET_V0, BET_U1, BET_V1)) {
			if (phase != PHASE_BETTING && phase != PHASE_SETTLED) {
				player.sendOverlayMessage(Component.literal("Finish the current hand first!").withStyle(ChatFormatting.RED));
				return;
			}
			if (phase == PHASE_SETTLED) {
				playerHand.clear();
				dealerHand.clear();
				phase = PHASE_BETTING;
			}
			if (player.isShiftKeyDown() && !CasinoChipItem.isChip(held) && activeBet > 0) {
				addRailPayout(activeBet);
				activeBet = 0;
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.BLOCKS, 0.6f, 1.4f);
				sync();
				return;
			}
			int w = consumeWager(player, held);
			if (w <= 0) {
				player.sendOverlayMessage(Component.literal("Hold Casino Chips (or stack on rail) to bet!").withStyle(ChatFormatting.YELLOW));
				return;
			}
			activeBet += w;
			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.55f, 1.75f);
			sync();
			return;
		}

		// 3. DEAL button
		if ((phase == PHASE_BETTING || phase == PHASE_SETTLED) && inBox(u, v, DEAL_U0, DEAL_V0, DEAL_U1, DEAL_V1)) {
			if (activeBet <= 0) {
				if (lastBet > 0 && takeRailValue(lastBet)) {
					activeBet = lastBet;
				} else {
					player.sendOverlayMessage(Component.literal("Stack chips in the Betting Circle first!").withStyle(ChatFormatting.YELLOW));
					return;
				}
			}
			startHand(sl, fx);
			return;
		}

		// 4. PLAYER TURN actions: HIT / STAND / DOUBLE
		if (phase == PHASE_PLAYER) {
			if (inBox(u, v, HIT_U0, HIT_V0, HIT_U1, HIT_V1)) {
				playerHand.add(drawCard(sl.getRandom()));
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9f, 1.25f);
				int val = handValue(playerHand);
				if (val > 21) {
					settle(sl, "BUST (" + val + ") — HOUSE WINS", 0xFF5555, 0);
				} else if (val == 21) {
					phase = PHASE_DEALER;
					dealerStepTimer = 10;
					showBanner("21! DEALER PLAYING...", 0x45E8FF, 60);
					sync();
				} else {
					sync();
				}
				return;
			}
			if (inBox(u, v, STAND_U0, STAND_V0, STAND_U1, STAND_V1)) {
				phase = PHASE_DEALER;
				dealerStepTimer = 10;
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.7f, 1.1f);
				showBanner("STAND ON " + handValue(playerHand), 0xFFD84D, 60);
				sync();
				return;
			}
			if (playerHand.size() == 2 && inBox(u, v, DOUBLE_U0, DOUBLE_V0, DOUBLE_U1, DOUBLE_V1)) {
				int extra = takeExact(player, held, activeBet);
				if (extra < activeBet) {
					player.sendOverlayMessage(Component.literal("Need $" + activeBet + " in rail or hand to Double Down!")
							.withStyle(ChatFormatting.RED));
					return;
				}
				activeBet *= 2;
				playerHand.add(drawCard(sl.getRandom()));
				sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 1.4f);
				int val = handValue(playerHand);
				if (val > 21) {
					settle(sl, "DOUBLE BUST (" + val + ")!", 0xFF5555, 0);
				} else {
					phase = PHASE_DEALER;
					dealerStepTimer = 12;
					showBanner("DOUBLED TO " + val + "!", 0xFFD84D, 60);
					sync();
				}
			}
		}
	}

	private int takeExact(ServerPlayer player, ItemStack held, int needed) {
		if (takeRailValue(needed)) {
			return needed;
		}
		if (held.getItem() instanceof CasinoChipItem chip && chip.value() * held.getCount() >= needed) {
			int chipsToUse = (needed + chip.value() - 1) / chip.value();
			int paid = chipsToUse * chip.value();
			held.shrink(chipsToUse);
			int change = paid - needed;
			if (change > 0) addRailPayout(change);
			return needed;
		}
		return 0;
	}

	private void startHand(ServerLevel sl, Vec3 fx) {
		handSeq++;
		lastBet = activeBet;
		playerHand.clear();
		dealerHand.clear();
		RandomSource r = sl.getRandom();
		playerHand.add(drawCard(r));
		dealerHand.add(drawCard(r));
		playerHand.add(drawCard(r));
		dealerHand.add(drawCard(r));
		sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 1.15f);

		int pVal = handValue(playerHand);
		int dVal = handValue(dealerHand);
		if (pVal == 21 && dVal == 21) {
			settle(sl, "PUSH — BOTH BLACKJACK!", 0xFFD84D, activeBet);
		} else if (pVal == 21) {
			// Natural Blackjack pays 3:2!
			int payout = activeBet + (int) Math.ceil(activeBet * 1.5);
			settle(sl, "BLACKJACK! WON $" + payout + "!", 0x4CFF88, payout);
		} else if (dVal == 21) {
			settle(sl, "DEALER BLACKJACK!", 0xFF5555, 0);
		} else {
			phase = PHASE_PLAYER;
			showBanner("YOUR TURN (" + pVal + ")", 0x45E8FF, 60);
			sync();
		}
	}

	private static int drawCard(RandomSource random) {
		return random.nextInt(52);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, BlackjackTableBlockEntity table) {
		if (!(level instanceof ServerLevel sl)) return;
		table.tickBanner();
		if (table.phase != PHASE_DEALER) return;

		table.dealerStepTimer--;
		if (table.dealerStepTimer > 0) return;

		int dVal = handValue(table.dealerHand);
		if (dVal < 17) {
			table.dealerHand.add(drawCard(sl.getRandom()));
			Vec3 fx = TableCoords.tableToWorld(pos, table.facing(), 1.5, TableCoords.SURFACE_Y + 0.1, 1.5);
			sl.playSound(null, fx.x, fx.y, fx.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9f, 1.0f);
			table.dealerStepTimer = 14;
			table.sync();
			return;
		}

		int pVal = handValue(table.playerHand);
		if (dVal > 21) {
			table.settle(sl, "DEALER BUST (" + dVal + ") — WON $" + (table.activeBet * 2) + "!", 0x4CFF88, table.activeBet * 2);
		} else if (pVal > dVal) {
			table.settle(sl, "YOU WIN " + pVal + " vs " + dVal + "! +$" + (table.activeBet * 2), 0x4CFF88, table.activeBet * 2);
		} else if (pVal == dVal) {
			table.settle(sl, "PUSH (" + pVal + ") — BET RETURNED", 0xFFD84D, table.activeBet);
		} else {
			table.settle(sl, "DEALER WINS " + dVal + " vs " + pVal, 0xFF5555, 0);
		}
	}

	private void settle(ServerLevel sl, String message, int color, int payout) {
		phase = PHASE_SETTLED;
		activeBet = 0;
		addRailPayout(payout);
		showBanner(message, color, 120);
		Vec3 center = TableCoords.tableToWorld(worldPosition, facing(), 1.5, TableCoords.SURFACE_Y + 0.25, 1.0);
		if (payout > lastBet) {
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.45f);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y, center.z, 20, 0.7, 0.25, 0.4, 0.04);
		} else if (payout == 0) {
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.45f, 0.9f);
		} else {
			sl.playSound(null, center.x, center.y, center.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 1.1f);
		}
		sync();
	}

	@Override
	public int activeBetChips() {
		return activeBet;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		saveRail(output);
		output.putInt("phase", phase);
		output.putInt("active_bet", activeBet);
		output.putInt("last_bet", lastBet);
		output.putInt("hand_seq", handSeq);
		output.putIntArray("p_hand", playerHand.stream().mapToInt(Integer::intValue).toArray());
		output.putIntArray("d_hand", dealerHand.stream().mapToInt(Integer::intValue).toArray());
		output.putString("banner", lastBanner);
		output.putInt("banner_col", lastBannerColor);
		output.putInt("banner_t", bannerTimer);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		loadRail(input);
		phase = input.getIntOr("phase", PHASE_BETTING);
		activeBet = input.getIntOr("active_bet", 0);
		lastBet = input.getIntOr("last_bet", 0);
		handSeq = input.getIntOr("hand_seq", 0);
		playerHand.clear();
		for (int c : input.getIntArray("p_hand").orElse(new int[0])) playerHand.add(c);
		dealerHand.clear();
		for (int c : input.getIntArray("d_hand").orElse(new int[0])) dealerHand.add(c);
		lastBanner = input.getStringOr("banner", "");
		lastBannerColor = input.getIntOr("banner_col", 0xFFD84D);
		bannerTimer = input.getIntOr("banner_t", 0);
	}
}
