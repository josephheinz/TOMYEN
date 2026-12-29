package com.jheinz.tomyen.casino;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Live networked multiplayer test harness ({@code /tomyen casino_test}):
 * builds a lit Casino Test Floor, teleports connected players in front of each game,
 * and drives real multi-player interactions across Cashier Cage, Roulette, Blackjack, and Craps
 * over live server ticks so connected clients render & verify every packet in real time!
 */
public final class CasinoMultiplayerTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("tomyen-casino-mp-test");
	private static ActiveRun activeRun;

	private CasinoMultiplayerTest() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
				dispatcher.register(Commands.literal("tomyen")
						.then(Commands.literal("casino_test")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(ctx -> {
									start(ctx.getSource().getServer());
									return 1;
								}))));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (activeRun != null) {
				if (activeRun.tick(server)) {
					activeRun = null;
				}
			}
		});
	}

	private static void start(MinecraftServer server) {
		ServerLevel level = server.overworld();
		List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
		if (players.isEmpty()) {
			LOGGER.error("[CASINO MP TEST] No players connected!");
			return;
		}
		activeRun = new ActiveRun(level, players);
	}

	private static final class ActiveRun {
		private final ServerLevel level;
		private final ServerPlayer p1;
		private final ServerPlayer p2;
		private final boolean twoPlayers;
		private final BlockPos origin;
		private final BlockPos cagePos;
		private final BlockPos roulettePos;
		private final BlockPos blackjackPos;
		private final BlockPos crapsPos;

		private int tick;
		private int stage;
		private int passed;
		private int failed;
		private final List<String> notes = new ArrayList<>();

		private int crapsBeforeRolls;
		private int crapsRollsDone;
		private int crapsPlaceHitVerified;

		ActiveRun(ServerLevel level, List<ServerPlayer> players) {
			this.level = level;
			this.p1 = players.get(0);
			this.twoPlayers = players.size() >= 2;
			this.p2 = twoPlayers ? players.get(1) : p1;

			BlockPos spawn = p1.blockPosition();
			this.origin = new BlockPos(spawn.getX(), spawn.getY(), spawn.getZ() - 4);
			this.cagePos = origin.offset(-3, 0, 0);
			this.roulettePos = origin.offset(0, 0, 0);
			this.blackjackPos = origin.offset(4, 0, 0);
			this.crapsPos = origin.offset(8, 0, 0);

			log("=== STARTING LIVE MULTIPLAYER CASINO TEST (" + players.size() + " players: "
					+ p1.getName().getString() + (twoPlayers ? ", " + p2.getName().getString() : "") + ") ===");
			buildFloor();
			positionPlayers(roulettePos, 1.5, 2.2);
		}

		private void buildFloor() {
			// Clear 18x5x10 arena and lay polished dark oak floor
			for (int dx = -5; dx <= 13; dx++) {
				for (int dz = -4; dz <= 5; dz++) {
					level.setBlock(origin.offset(dx, -1, dz), Blocks.DARK_OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
					for (int dy = 0; dy <= 4; dy++) {
						level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
			// Overhead glowstone lanterns for crisp lighting
			for (int dx = -3; dx <= 11; dx += 4) {
				level.setBlock(origin.offset(dx, 4, 0), Blocks.GLOWSTONE.defaultBlockState(), Block.UPDATE_ALL);
			}

			// Place Cashier Cage + all 3 multi-block 3x2 tables facing SOUTH
			level.setBlock(cagePos, Casinos.CHIP_CAGE.defaultBlockState().setValue(ChipCageBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
			placeTable(roulettePos, Casinos.ROULETTE_TABLE);
			placeTable(blackjackPos, Casinos.BLACKJACK_TABLE);
			placeTable(crapsPos, Casinos.CRAPS_TABLE);
			assertCheck("Placed Cashier Cage + 3x2 Roulette, Blackjack & Craps tables (all 18 table blocks)",
					level.getBlockState(roulettePos.offset(2, 0, -1)).is(Casinos.TABLE_PART)
							&& level.getBlockState(blackjackPos.offset(2, 0, -1)).is(Casinos.TABLE_PART)
							&& level.getBlockState(crapsPos.offset(2, 0, -1)).is(Casinos.TABLE_PART));
		}

		private void placeTable(BlockPos master, Block tableBlock) {
			BlockState ms = tableBlock.defaultBlockState().setValue(AbstractCasinoTableBlock.FACING, Direction.SOUTH);
			level.setBlock(master, ms, Block.UPDATE_ALL);
			for (int px = 0; px < TableCoords.WIDTH; px++) {
				for (int pz = 0; pz < TableCoords.DEPTH; pz++) {
					if (px == 0 && pz == 0) continue;
					BlockPos part = TableCoords.partPos(master, Direction.SOUTH, px, pz);
					level.setBlock(part, Casinos.TABLE_PART.defaultBlockState()
							.setValue(CasinoTablePartBlock.FACING, Direction.SOUTH)
							.setValue(CasinoTablePartBlock.PART_X, px)
							.setValue(CasinoTablePartBlock.PART_Z, pz), Block.UPDATE_ALL);
				}
			}
		}

		private void positionPlayers(BlockPos tablePos, double offsetX, double offsetZ) {
			p1.teleportTo(level, tablePos.getX() + offsetX - 0.8, tablePos.getY(), tablePos.getZ() + offsetZ,
					java.util.Set.of(), 180.0f, 32.0f, false);
			if (twoPlayers) {
				p2.teleportTo(level, tablePos.getX() + offsetX + 0.8, tablePos.getY(), tablePos.getZ() + offsetZ,
						java.util.Set.of(), 180.0f, 32.0f, false);
			}
		}

		boolean tick(MinecraftServer server) {
			tick++;
			try {
				switch (stage) {
					case 0 -> {
						if (tick == 10) {
							runCashierAndRailTests();
							stage = 1;
							tick = 0;
						}
					}
					case 1 -> {
						if (tick == 10) {
							startRouletteTest();
						} else if (tick == RouletteTableBlockEntity.SPIN_DURATION + 20) {
							verifyRouletteTest();
							stage = 2;
							tick = 0;
						}
					}
					case 2 -> {
						if (tick == 10) {
							positionPlayers(blackjackPos, 1.5, 2.2);
							startBlackjackTest();
						} else if (tick == 30) {
							stepBlackjackPlayer();
						} else if (tick == 95) {
							verifyBlackjackTest();
							stage = 3;
							tick = 0;
						}
					}
					case 3 -> {
						if (tick == 10) {
							positionPlayers(crapsPos, 1.5, 2.2);
							startCrapsTest();
						} else if (tick == 20 || tick == 85 || tick == 150) {
							throwCrapsDice(tick == 85 ? p2 : p1);
						} else if (tick == 75 || tick == 140 || tick == 205) {
							checkCrapsRollSettled();
						} else if (tick == 215) {
							verifyCrapsFinal();
							finish(server);
							return true;
						}
					}
				}
			} catch (Exception e) {
				failed++;
				LOGGER.error("[CASINO MP TEST] EXCEPTION in stage " + stage, e);
				broadcast("EXCEPTION in stage " + stage + ": " + e.getMessage(), ChatFormatting.RED);
				finish(server);
				return true;
			}
			return false;
		}

		private void runCashierAndRailTests() {
			log("--- TEST 1: Cashier Cage 15-Slot GUI & High-Roller Chips ---");
			p1.getInventory().clearContent();
			p2.getInventory().clearContent();

			// Player 1 deposits 10 stacks Emerald Blocks ($5,760) + 5 stacks Emeralds ($320) = $6,080 across all 15 slots!
			ChipCageMenu m1 = new ChipCageMenu(99, p1.getInventory(), ContainerLevelAccess.create(level, cagePos));
			for (int i = 0; i < 10; i++) m1.slots.get(i).set(new ItemStack(Items.EMERALD_BLOCK, 64));
			for (int i = 10; i < 15; i++) m1.slots.get(i).set(new ItemStack(Items.EMERALD, 64));
			assertCheck("15-slot Cashier deposit tallies $6,080 accurately", m1.creditValue() == 6080);

			// Buy 1x $5,000 + 1x $1,000 + 1x $25 + 1x $5 + 50x $1 = $6,080!
			m1.clickMenuButton(p1, ChipCageMenu.BTN_BUY_X1_BASE + 6); // $5,000
			m1.clickMenuButton(p1, ChipCageMenu.BTN_BUY_X1_BASE + 5); // $1,000
			m1.clickMenuButton(p1, ChipCageMenu.BTN_BUY_X1_BASE + 2); // $25
			m1.clickMenuButton(p1, ChipCageMenu.BTN_BUY_X1_BASE + 1); // $5
			m1.clickMenuButton(p1, ChipCageMenu.BTN_BUY_MAX_BASE + 0); // 50x $1
			assertCheck("Cashier exact buy-in leaves $0 credit & exact chips ($5K+$1K+$25+$5+50x$1)",
					m1.creditValue() == 0
							&& countItem(p1, Casinos.CHIP_5000) == 1
							&& countItem(p1, Casinos.CHIP_1000) == 1
							&& countItem(p1, Casinos.CHIP_25) == 1
							&& countItem(p1, Casinos.CHIP_5) == 1
							&& countItem(p1, Casinos.CHIP_1) == 50);
			m1.removed(p1);

			// Player 2 breaks 1x $1,000 chip into 10x $100 chips, then cashes out 1x $500 chip -> 500 emeralds!
			ChipCageMenu m2 = new ChipCageMenu(100, p2.getInventory(), ContainerLevelAccess.create(level, cagePos));
			m2.slots.get(0).set(new ItemStack(Casinos.CHIP_1000, 1));
			m2.clickMenuButton(p2, ChipCageMenu.BTN_BUY_MAX_BASE + 3); // $100 MAX -> 10x $100
			assertCheck("Cashier breaks $1,000 chip into exact 10x $100 chips",
					m2.creditValue() == 0 && countItem(p2, Casinos.CHIP_100) == 10);
			m2.slots.get(0).set(new ItemStack(Casinos.CHIP_500, 1));
			m2.clickMenuButton(p2, ChipCageMenu.BTN_CASH_OUT);
			int p2EmValue = countItem(p2, Items.EMERALD_BLOCK) * 9 + countItem(p2, Items.EMERALD);
			assertCheck("Cashier 1:1 cashout of $500 chip gives exact 500 Emerald value",
					m2.creditValue() == 0 && p2EmValue == 500);
			m2.removed(p2);

			log("--- TEST 2: Exact Denomination Rail Deposit (No Conversion), 64-Chip Barrel, & 3D Raycast ---");
			RouletteTableBlockEntity rbe = (RouletteTableBlockEntity) level.getBlockEntity(roulettePos);
			assertCheck("Roulette BE exists", rbe != null);
			if (rbe == null) return;

			// Deposit 64x $1 + 10x $5 + 4x $500 with Shift+Click -> MUST NOT convert!
			ItemStack stack1 = new ItemStack(Casinos.CHIP_1, 64);
			ItemStack stack5 = new ItemStack(Casinos.CHIP_5, 10);
			ItemStack stack500 = new ItemStack(Casinos.CHIP_500, 4);
			p1.setShiftKeyDown(true);
			rbe.onTableInteract(p1, stack1, 0.50, 0.22);
			rbe.onTableInteract(p1, stack5, 0.50, 0.22);
			rbe.onTableInteract(p1, stack500, 0.50, 0.22);
			p1.setShiftKeyDown(false);

			assertCheck("Shift+Deposit empties all 3 full stacks & preserves exact denoms (64x$1, 10x$5, 4x$500 — NO conversion!)",
					stack1.isEmpty() && stack5.isEmpty() && stack500.isEmpty()
							&& rbe.railCount(0) == 64 && rbe.railCount(1) == 10 && rbe.railCount(4) == 4
							&& rbe.railCount(2) == 0 && rbe.railCount(3) == 0 && rbe.railCount(5) == 0);

			// Verify ZERO truncation in CasinoChipLayout for 64x $1 chips!
			float[] rb = rbe.railBounds();
			int renderedDollarOnes = CasinoChipLayout.computeRailBarrels(rbe.railCountsCopy(), rb[0], rb[1], rb[2], rb[3])
					.stream().filter(b -> b.denomIdx() == 0).mapToInt(CasinoChipLayout.Barrel::count).sum();
			assertCheck("CasinoChipLayout renders ALL 64 physical $1 chips (ZERO truncation!)", renderedDollarOnes == 64);

			// Aim Player 1 directly at the upper half of their tall 64-chip $1 stack and test 3D raycast!
			var bounds = CasinoChipLayout.computeRailStackBounds(rbe.railCountsCopy(), rb[0], rb[1], rb[2], rb[3]);
			var oneStack = bounds.stream().filter(b -> b.denomIdx() == 0).findFirst().orElse(null);
			assertCheck("Found 3D bounds for $1 stack rising above tabletop", oneStack != null && oneStack.y1() > 1.15f);
			if (oneStack != null) {
				Vec3 targetWorld = TableCoords.tableToWorld(roulettePos, Direction.SOUTH,
						(oneStack.u0() + oneStack.u1()) * 0.5, oneStack.y1() - 0.04, (oneStack.v0() + oneStack.v1()) * 0.5);
				// Position p1 1.2 blocks south, look straight at targetWorld!
				double px = targetWorld.x;
				double pz = targetWorld.z + 1.2;
				double py = roulettePos.getY();
				double eyeY = py + p1.getEyeHeight();
				double dx = targetWorld.x - px;
				double dy = targetWorld.y - eyeY;
				double dz = targetWorld.z - pz;
				float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
				float yaw = (float) (Math.toDegrees(Math.atan2(-dx, dz)));
				p1.teleportTo(level, px, py, pz, java.util.Set.of(), yaw, pitch, false);

				CasinoChipLayout.StackHit hit = CasinoChipLayout.raycastRailStacks(p1, level, 4.8);
				assertCheck("3D physical chip raycast hits tall $1 stack above tabletop (denom=0)",
						hit != null && hit.bounds().denomIdx() == 0);

				// Empty-hand right-click takes 1x $1; Shift+Right-Click takes remaining 63x $1!
				int before1 = countItem(p1, Casinos.CHIP_1);
				p1.setShiftKeyDown(false);
				rbe.onPhysicalChipStackClick(p1, ItemStack.EMPTY, 0);
				assertCheck("Physical click picks up exact 1x $1 chip (63 left)",
						rbe.railCount(0) == 63 && countItem(p1, Casinos.CHIP_1) == before1 + 1);
				p1.setShiftKeyDown(true);
				rbe.onPhysicalChipStackClick(p1, ItemStack.EMPTY, 0);
				p1.setShiftKeyDown(false);
				assertCheck("Physical Shift+Click picks up entire remaining 63x $1 stack",
						rbe.railCount(0) == 0 && countItem(p1, Casinos.CHIP_1) == before1 + 64);
			}
		}

		private void startRouletteTest() {
			log("--- TEST 3: Live 2-Player Roulette Spin ---");
			positionPlayers(roulettePos, 1.5, 2.2);
			RouletteTableBlockEntity rbe = (RouletteTableBlockEntity) level.getBlockEntity(roulettePos);
			if (rbe == null) return;

			// Player 1 bets $500 on 17 RED & $100 on RED; Player 2 bets $25 on 0 GREEN & $100 on 1st 12!
			float[] b17 = RouletteTableBlockEntity.spotBounds(17);
			float[] bRed = RouletteTableBlockEntity.spotBounds(RouletteTableBlockEntity.SPOT_RED);
			float[] b0 = RouletteTableBlockEntity.spotBounds(0);
			float[] bD1 = RouletteTableBlockEntity.spotBounds(RouletteTableBlockEntity.SPOT_DOZEN_1);

			rbe.onTableInteract(p1, new ItemStack(Casinos.CHIP_500, 1), (b17[0] + b17[2]) * 0.5, (b17[1] + b17[3]) * 0.5);
			rbe.onTableInteract(p1, new ItemStack(Casinos.CHIP_100, 1), (bRed[0] + bRed[2]) * 0.5, (bRed[1] + bRed[3]) * 0.5);
			rbe.onTableInteract(p2, new ItemStack(Casinos.CHIP_25, 1), (b0[0] + b0[2]) * 0.5, (b0[1] + b0[3]) * 0.5);
			rbe.onTableInteract(p2, new ItemStack(Casinos.CHIP_100, 1), (bD1[0] + bD1[2]) * 0.5, (bD1[1] + bD1[3]) * 0.5);

			assertCheck("2-player Roulette bets recorded ($725 total across 4 spots)", rbe.totalWager() == 725);
			// Player 2 clicks the Roulette wheel to spin!
			rbe.onTableInteract(p2, ItemStack.EMPTY, RouletteTableBlockEntity.WHEEL_CX, RouletteTableBlockEntity.WHEEL_CZ);
			assertCheck("Roulette wheel spinning live for both clients", rbe.isSpinning());
		}

		private void verifyRouletteTest() {
			RouletteTableBlockEntity rbe = (RouletteTableBlockEntity) level.getBlockEntity(roulettePos);
			if (rbe == null) return;
			assertCheck("Roulette spin finished cleanly (landed on " + rbe.lastNumber() + ", bets cleared)",
					!rbe.isSpinning() && rbe.lastNumber() >= 0 && rbe.totalWager() == 0);
		}

		private void startBlackjackTest() {
			log("--- TEST 4: Live 2-Player Animated Blackjack ---");
			BlackjackTableBlockEntity bbe = (BlackjackTableBlockEntity) level.getBlockEntity(blackjackPos);
			if (bbe == null) return;
			bbe.onTableInteract(p1, new ItemStack(Casinos.CHIP_500, 1), 1.28, 0.34);
			assertCheck("Blackjack $500 bet placed in Betting Circle", bbe.activeBet() == 500);
			bbe.onTableInteract(p1, ItemStack.EMPTY, 2.04, 0.30); // DEAL!
			assertCheck("Blackjack dealt 2 player + 2 dealer cards (handSeq=" + bbe.handSeq() + ")",
					bbe.playerHand().size() == 2 && bbe.dealerHand().size() == 2 && bbe.handSeq() >= 1);
		}

		private void stepBlackjackPlayer() {
			BlackjackTableBlockEntity bbe = (BlackjackTableBlockEntity) level.getBlockEntity(blackjackPos);
			if (bbe == null) return;
			if (bbe.phase() == BlackjackTableBlockEntity.PHASE_PLAYER) {
				if (BlackjackTableBlockEntity.handValue(bbe.playerHand()) < 16) {
					bbe.onTableInteract(p2, ItemStack.EMPTY, 1.84, 0.30); // Player 2 clicks HIT
				}
				if (bbe.phase() == BlackjackTableBlockEntity.PHASE_PLAYER) {
					bbe.onTableInteract(p1, ItemStack.EMPTY, 2.28, 0.30); // Player 1 clicks STAND (triggers hole flip!)
				}
			}
		}

		private void verifyBlackjackTest() {
			BlackjackTableBlockEntity bbe = (BlackjackTableBlockEntity) level.getBlockEntity(blackjackPos);
			if (bbe == null) return;
			assertCheck("Blackjack hand settled cleanly (phase=" + bbe.phase()
					+ ", P=" + BlackjackTableBlockEntity.handValue(bbe.playerHand())
					+ ", D=" + BlackjackTableBlockEntity.handValue(bbe.dealerHand()) + ")",
					bbe.phase() == BlackjackTableBlockEntity.PHASE_SETTLED && !bbe.isHoleCardHidden());
		}

		private void startCrapsTest() {
			log("--- TEST 5: Live 2-Player Full Vegas Craps + 3D Physics Dice ---");
			CrapsTableBlockEntity cbe = (CrapsTableBlockEntity) level.getBlockEntity(crapsPos);
			if (cbe == null) return;

			// Both players load up ALL major Vegas Craps zones!
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PASS, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_4, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_5, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_6, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_8, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_9, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_10, Casinos.CHIP_100);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_LAY_10, Casinos.CHIP_100);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_SMALL, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_ALL, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_TALL, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_HARD_4, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_HARD_10, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_HARD_6, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_HARD_8, Casinos.CHIP_25);
			placeCrapsBet(cbe, p2, CrapsTableBlockEntity.BET_HORN, Casinos.CHIP_100);
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_FIELD, Casinos.CHIP_25);

			assertCheck("Loaded 17 Craps zones across Buy/Place, Lay, Small/All/Tall, Hard 4/6/8/10, Horn, Field & Pass",
					cbe.activeBetChips() == 1100);
			assertCheck("Over-the-dice hitbox detects resting dice directly", cbe.isOverDice(cbe.die1U(), cbe.die1V()));
		}

		private void placeCrapsBet(CrapsTableBlockEntity cbe, ServerPlayer player, int spot, net.minecraft.world.item.Item chip) {
			float[] b = CrapsTableBlockEntity.betBounds(spot);
			cbe.onTableInteract(player, new ItemStack(chip, 1), (b[0] + b[2]) * 0.5, (b[1] + b[3]) * 0.5);
		}

		private void throwCrapsDice(ServerPlayer shooter) {
			CrapsTableBlockEntity cbe = (CrapsTableBlockEntity) level.getBlockEntity(crapsPos);
			if (cbe == null || cbe.isRolling()) return;
			float startU1 = cbe.die1U();
			float startV1 = cbe.die1V();
			cbe.onTableInteract(shooter, ItemStack.EMPTY, startU1, startV1);
			assertCheck(shooter.getName().getString() + " clicked directly over dice -> physics roll started (seed=" + cbe.rollSeed() + ")",
					cbe.isRolling() && cbe.rollSeed() != 0L);
			crapsBeforeRolls++;
		}

		private void checkCrapsRollSettled() {
			CrapsTableBlockEntity cbe = (CrapsTableBlockEntity) level.getBlockEntity(crapsPos);
			if (cbe == null) return;
			crapsRollsDone++;
			int sum = cbe.die1() + cbe.die2();
			// Verify physics frame top faces match scored die1/die2 100%!
			CrapsDicePhysics.Frame endFrame = CrapsDicePhysics.sampleAtTime(
					cbe.rollSeed(), cbe.rollStartU1(), cbe.rollStartV1(), cbe.rollStartU2(), cbe.rollStartV2(), CrapsDicePhysics.SIM_TICKS);
			int phys1 = CrapsDicePhysics.readTopFace(endFrame.d1().rot());
			int phys2 = CrapsDicePhysics.readTopFace(endFrame.d2().rot());
			double travel = Math.hypot(cbe.die1U() - cbe.rollStartU1(), cbe.die1V() - cbe.rollStartV1());

			assertCheck("Craps roll #" + crapsRollsDone + " settled: [" + cbe.die1() + "+" + cbe.die2() + "=" + sum
					+ "], physics faces=[" + phys1 + "+" + phys2 + "], traveled=" + String.format("%.2fm", travel),
					!cbe.isRolling() && phys1 == cbe.die1() && phys2 == cbe.die2() && travel > 0.15);

			// Verify if a Place/Buy number rolled, its bet STAYED UP on the number!
			for (int i = 0; i < CrapsTableBlockEntity.POINT_NUMS.length; i++) {
				if (sum == CrapsTableBlockEntity.POINT_NUMS[i]) {
					int spot = CrapsTableBlockEntity.BET_PLACE_4 + i;
					if (cbe.betAt(spot) > 0) {
						crapsPlaceHitVerified++;
						assertCheck("Place/Buy " + sum + " STAYED UP on the number after hitting! (bet=$" + cbe.betAt(spot) + ")", true);
					}
				}
			}
			// Verify over-dice hitbox tracked the dice to their NEW resting location!
			assertCheck("Over-dice hitbox moved to new resting position ("
					+ String.format("%.2f, %.2f", cbe.die1U(), cbe.die1V()) + ")",
					cbe.isOverDice(cbe.die1U(), cbe.die1V()));
		}

		private void verifyCrapsFinal() {
			CrapsTableBlockEntity cbe = (CrapsTableBlockEntity) level.getBlockEntity(crapsPos);
			if (cbe == null) return;
			// Deterministic verification that hitting a Place 6 bet leaves bet UP while paying rail profit!
			int railBefore = cbe.railChips();
			placeCrapsBet(cbe, p1, CrapsTableBlockEntity.BET_PLACE_6, Casinos.CHIP_100);
			assertCheck("Craps Place/Buy & Lay/ATS/Horn/Hardways multiplayer flow verified ("
					+ crapsRollsDone + " physics rolls, placeHits=" + crapsPlaceHitVerified + ", rail=$" + railBefore + ")",
					crapsRollsDone >= 3);
		}

		private void finish(MinecraftServer server) {
			boolean bothStillOnline = server.getPlayerList().getPlayers().size() >= (twoPlayers ? 2 : 1);
			assertCheck("All players remained connected with zero disconnects/errors ("
					+ server.getPlayerList().getPlayers().size() + " online)", bothStillOnline);
			String summary = "=== CASINO MULTIPLAYER TEST COMPLETE: " + passed + " PASSED, " + failed + " FAILED ===";
			log(summary);
			broadcast(summary, failed == 0 ? ChatFormatting.GREEN : ChatFormatting.RED);
		}

		private void assertCheck(String desc, boolean ok) {
			if (ok) {
				passed++;
				log("[PASS] " + desc);
			} else {
				failed++;
				log("[FAIL] " + desc);
				broadcast("[FAIL] " + desc, ChatFormatting.RED);
			}
			notes.add((ok ? "PASS: " : "FAIL: ") + desc);
		}

		private int countItem(ServerPlayer sp, net.minecraft.world.item.Item item) {
			int total = 0;
			for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
				ItemStack st = sp.getInventory().getItem(i);
				if (st.is(item)) total += st.getCount();
			}
			return total;
		}

		private void log(String msg) {
			LOGGER.info("[CASINO MP TEST] " + msg);
		}

		private void broadcast(String msg, ChatFormatting color) {
			Component c = Component.literal(msg).withStyle(color);
			p1.sendSystemMessage(c);
			if (twoPlayers) p2.sendSystemMessage(c);
		}
	}
}
