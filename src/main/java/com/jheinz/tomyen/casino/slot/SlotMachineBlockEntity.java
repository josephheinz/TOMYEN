package com.jheinz.tomyen.casino.slot;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.casino.CasinoChipItem;
import com.jheinz.tomyen.casino.Casinos;
import com.jheinz.tomyen.fishing.Fishing;
import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;
import com.jheinz.tomyen.trombone.Trombones;

/**
 * Runs the 2.5-second (50-tick) animated slot spin with escalating note clicks, progressive reel lock-ins
 * ({@code [ 🍒 | 💎 | 🐟 ]}), and tiered casino/fishing payouts!
 */
public class SlotMachineBlockEntity extends BlockEntity {
	public static final int SPIN_TICKS = 50; // 2.5 seconds
	private static final int LOCK_REEL_1 = 20;
	private static final int LOCK_REEL_2 = 35;

	private static final String[] SYMBOLS = {"🍒", "💎", "🐟", "★"};
	private static final ChatFormatting[] SYMBOL_COLORS = {
			ChatFormatting.RED, ChatFormatting.GREEN, ChatFormatting.GOLD, ChatFormatting.YELLOW
	};
	private static final int SYM_CHERRY = 0;
	private static final int SYM_EMERALD = 1;
	private static final int SYM_FISH = 2;
	private static final int SYM_STAR = 3;

	public enum Tier {
		WHIFF, SMALL_WIN, BIG_WIN, JACKPOT;

		public static Tier byOrdinal(int ord) {
			return ord >= 0 && ord < values().length ? values()[ord] : WHIFF;
		}
	}

	private boolean spinning;
	private int ticks;
	private boolean highStakes;
	private @Nullable UUID playerId;
	private Tier plannedTier = Tier.WHIFF;
	private final int[] finalReels = {SYM_CHERRY, SYM_EMERALD, SYM_FISH};

	public SlotMachineBlockEntity(BlockPos pos, BlockState state) {
		super(SlotMachines.SLOT_MACHINE_ENTITY, pos, state);
	}

	public void showHint(ServerPlayer player) {
		if (spinning) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.slot_machine.busy")
					.withStyle(ChatFormatting.YELLOW));
			return;
		}
		player.sendOverlayMessage(Component.translatable("message.tomyen.slot_machine.hint")
				.withStyle(ChatFormatting.GOLD));
	}

	public void trySpin(ServerPlayer player, ServerLevel level, ItemStack held, boolean highStakesPull) {
		if (spinning) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.slot_machine.busy")
					.withStyle(ChatFormatting.YELLOW));
			return;
		}
		int cost = highStakesPull ? 5 : 1;
		if (!held.is(Items.EMERALD) || (!player.isCreative() && held.getCount() < cost)) {
			if (highStakesPull && held.is(Items.EMERALD)) {
				player.sendOverlayMessage(Component.translatable("message.tomyen.slot_machine.need_five")
						.withStyle(ChatFormatting.RED));
			} else {
				showHint(player);
			}
			return;
		}

		if (!player.isCreative()) {
			held.shrink(cost);
		}

		RandomSource rng = level.getRandom();
		this.spinning = true;
		this.ticks = 0;
		this.highStakes = highStakesPull;
		this.playerId = player.getUUID();
		this.plannedTier = rollOutcome(rng, highStakesPull);
		chooseFinalReels(rng, this.plannedTier);

		BlockState cur = level.getBlockState(worldPosition);
		if (cur.is(SlotMachines.SLOT_MACHINE) && !cur.getValue(SlotMachineBlock.SPINNING)) {
			level.setBlock(worldPosition, cur.setValue(SlotMachineBlock.SPINNING, true), Block.UPDATE_ALL);
		}

		// Chunky lever pull sound + opening chime!
		level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0f, 0.75f);
		level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.8f,
				highStakesPull ? 1.35f : 1.0f);
		level.sendParticles(highStakesPull ? ParticleTypes.WAX_ON : ParticleTypes.CRIT,
				worldPosition.getX() + 0.5, worldPosition.getY() + 0.85, worldPosition.getZ() + 0.5,
				highStakesPull ? 12 : 6, 0.28, 0.22, 0.28, 0.04);

		sendReelHud(player, 0, rng);
		setChanged();
	}

	private static Tier rollOutcome(RandomSource rng, boolean highStakesPull) {
		double r = rng.nextDouble();
		if (highStakesPull) {
			// High-Stakes 5-Emerald Pull: ~22% Jackpot, ~28% Big Win, ~26% Small Win, ~24% Whiff
			if (r < 0.22) return Tier.JACKPOT;
			if (r < 0.50) return Tier.BIG_WIN;
			if (r < 0.76) return Tier.SMALL_WIN;
			return Tier.WHIFF;
		}
		// Standard 1-Emerald Pull: ~10% Jackpot, ~20% Big Win, ~30% Small Win, ~40% Whiff
		if (r < 0.10) return Tier.JACKPOT;
		if (r < 0.30) return Tier.BIG_WIN;
		if (r < 0.60) return Tier.SMALL_WIN;
		return Tier.WHIFF;
	}

	private void chooseFinalReels(RandomSource rng, Tier tier) {
		switch (tier) {
			case JACKPOT -> {
				finalReels[0] = SYM_STAR;
				finalReels[1] = SYM_STAR;
				finalReels[2] = SYM_STAR;
			}
			case BIG_WIN -> {
				int sym = rng.nextBoolean() ? SYM_EMERALD : SYM_FISH;
				finalReels[0] = sym;
				finalReels[1] = sym;
				finalReels[2] = sym;
			}
			case SMALL_WIN -> {
				int pairSym = rng.nextBoolean() ? SYM_CHERRY : SYM_FISH;
				int other = (pairSym + 1 + rng.nextInt(2)) % 3;
				finalReels[0] = pairSym;
				finalReels[1] = pairSym;
				finalReels[2] = other;
			}
			case WHIFF -> {
				// Guaranteed 3 distinct non-star symbols so it clearly looks like a whiff
				int start = rng.nextInt(3);
				finalReels[0] = start;
				finalReels[1] = (start + 1) % 3;
				finalReels[2] = (start + 2) % 3;
			}
		}
	}

	public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
		if (!spinning) {
			return;
		}
		ticks++;
		ServerPlayer player = playerId != null ? level.getServer().getPlayerList().getPlayer(playerId) : null;
		RandomSource rng = level.getRandom();

		if (ticks < SPIN_TICKS) {
			// Escalating note clicks synchronized to the spinning reels
			boolean clickTick = (ticks < LOCK_REEL_1 && ticks % 3 == 0)
					|| (ticks >= LOCK_REEL_1 && ticks < LOCK_REEL_2 && ticks % 4 == 0)
					|| (ticks >= LOCK_REEL_2 && ticks % 5 == 0);
			if (clickTick) {
				float pitch = 0.75f + (ticks / (float) SPIN_TICKS) * 0.95f;
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.55f, pitch);
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.35f, pitch);
			}

			// Reel 1 & Reel 2 dramatic lock-in clunks
			if (ticks == LOCK_REEL_1 || ticks == LOCK_REEL_2) {
				float lockPitch = ticks == LOCK_REEL_1 ? 1.1f : 1.35f;
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.85f, lockPitch);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
						pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
						5, 0.25, 0.2, 0.25, 0.02);
			}

			if (player != null && ticks % 2 == 0) {
				sendReelHud(player, ticks, rng);
			}
			return;
		}

		// Tick 50: Lock Reel 3 & Pay Out!
		spinning = false;
		if (state.is(SlotMachines.SLOT_MACHINE) && state.getValue(SlotMachineBlock.SPINNING)) {
			level.setBlock(pos, state.setValue(SlotMachineBlock.SPINNING, false), Block.UPDATE_ALL);
		}
		deliverPayout(level, pos, player);
		playerId = null;
		setChanged();
	}

	private void sendReelHud(ServerPlayer player, int t, RandomSource rng) {
		int r1 = t >= LOCK_REEL_1 ? finalReels[0] : (t / 2 + rng.nextInt(SYMBOLS.length)) % SYMBOLS.length;
		int r2 = t >= LOCK_REEL_2 ? finalReels[1] : (t / 2 + 1 + rng.nextInt(SYMBOLS.length)) % SYMBOLS.length;
		int r3 = (t / 2 + 2 + rng.nextInt(SYMBOLS.length)) % SYMBOLS.length;

		MutableComponent prefix = highStakes
				? Component.literal("★ 5× HIGH STAKES ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				: Component.literal("SPINNING ").withStyle(ChatFormatting.YELLOW);

		MutableComponent hud = prefix
				.append(Component.literal("[ ").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(SYMBOLS[r1]).withStyle(t >= LOCK_REEL_1 ? ChatFormatting.BOLD : ChatFormatting.RESET, SYMBOL_COLORS[r1]))
				.append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(SYMBOLS[r2]).withStyle(t >= LOCK_REEL_2 ? ChatFormatting.BOLD : ChatFormatting.RESET, SYMBOL_COLORS[r2]))
				.append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(SYMBOLS[r3]).withStyle(SYMBOL_COLORS[r3]))
				.append(Component.literal(" ]").withStyle(ChatFormatting.GOLD));
		player.sendOverlayMessage(hud);
	}

	private void deliverPayout(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
		RandomSource rng = level.getRandom();
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 0.85;
		double cz = pos.getZ() + 0.5;

		MutableComponent finalReelBar = Component.literal("[ ")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(SYMBOLS[finalReels[0]]).withStyle(SYMBOL_COLORS[finalReels[0]], ChatFormatting.BOLD))
				.append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(SYMBOLS[finalReels[1]]).withStyle(SYMBOL_COLORS[finalReels[1]], ChatFormatting.BOLD))
				.append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(SYMBOLS[finalReels[2]]).withStyle(SYMBOL_COLORS[finalReels[2]], ChatFormatting.BOLD))
				.append(Component.literal(" ] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

		switch (plannedTier) {
			case JACKPOT -> {
				int emeralds = highStakes ? (24 + rng.nextInt(9)) : (16 + rng.nextInt(9)); // 16-32 Emeralds!
				int goldenBaitCount = highStakes ? (2 + rng.nextInt(2)) : 1;
				int stinkBaitCount = highStakes ? (4 + rng.nextInt(5)) : (2 + rng.nextInt(3));

				giveOrDrop(level, pos, player, new ItemStack(SlotMachines.GOLDEN_TROPHY_BAIT, goldenBaitCount));
				giveOrDrop(level, pos, player, new ItemStack(GiantCatfishes.STINK_BAIT, stinkBaitCount));
				giveOrDrop(level, pos, player, new ItemStack(Items.EMERALD, emeralds));
				if (highStakes) {
					giveOrDrop(level, pos, player, new ItemStack(Casinos.CHIP_25, 1 + rng.nextInt(2)));
				}

				level.playSound(null, pos, Trombones.FANFARE, SoundSource.BLOCKS, 1.0f, 1.05f);
				level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.9f, 1.15f);
				level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.85f, 1.25f);
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cx, cy + 0.35, cz, 40, 0.45, 0.45, 0.45, 0.22);
				level.sendParticles(ParticleTypes.WAX_ON, cx, cy + 0.2, cz, 24, 0.5, 0.4, 0.5, 0.08);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy + 0.2, cz, 16, 0.4, 0.3, 0.4, 0.05);

				if (player != null) {
					player.sendOverlayMessage(finalReelBar.copy()
							.append(Component.translatable("message.tomyen.slot_machine.jackpot", goldenBaitCount, emeralds)
									.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
					player.sendSystemMessage(Component.literal("★ ")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
							.append(Component.translatable("message.tomyen.slot_machine.jackpot_chat",
									goldenBaitCount, stinkBaitCount, emeralds)
									.withStyle(ChatFormatting.YELLOW)));
				}
			}
			case BIG_WIN -> {
				int emeralds = highStakes ? (12 + rng.nextInt(9)) : (6 + rng.nextInt(7)); // 6-12 normal, 12-20 high stakes
				int chipCount = highStakes ? (2 + rng.nextInt(3)) : (1 + rng.nextInt(2));
				Item chipItem = highStakes ? Casinos.CHIP_25 : Casinos.CHIP_5;
				Item[] rareBaits = {Fishing.STAR_BAIT, Fishing.LIVE_MINNOW, Fishing.GLOWWORM, GiantCatfishes.STINK_BAIT};
				Item bait = rareBaits[rng.nextInt(rareBaits.length)];
				int baitCount = highStakes ? (3 + rng.nextInt(3)) : (1 + rng.nextInt(2));

				giveOrDrop(level, pos, player, new ItemStack(Items.EMERALD, emeralds));
				giveOrDrop(level, pos, player, new ItemStack(chipItem, chipCount));
				giveOrDrop(level, pos, player, new ItemStack(bait, baitCount));

				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.35f);
				level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.9f, 1.25f);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy + 0.2, cz, 18, 0.35, 0.3, 0.35, 0.05);
				level.sendParticles(ParticleTypes.WAX_ON, cx, cy + 0.2, cz, 10, 0.3, 0.25, 0.3, 0.04);

				if (player != null) {
					player.sendOverlayMessage(finalReelBar.copy()
							.append(Component.translatable("message.tomyen.slot_machine.big_win", emeralds)
									.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
				}
			}
			case SMALL_WIN -> {
				int emeralds = highStakes ? (6 + rng.nextInt(5)) : (2 + rng.nextInt(2)); // 2-3 normal, 6-10 high stakes
				Item[] snacksAndBait = {
						Items.COOKIE, Items.PUMPKIN_PIE, Items.GOLDEN_CARROT,
						Fishing.EARTHWORMS, Fishing.CUT_BAIT, Fishing.CRICKETS
				};
				Item bonus = snacksAndBait[rng.nextInt(snacksAndBait.length)];
				int bonusCount = highStakes ? (2 + rng.nextInt(3)) : (1 + rng.nextInt(2));

				giveOrDrop(level, pos, player, new ItemStack(Items.EMERALD, emeralds));
				giveOrDrop(level, pos, player, new ItemStack(bonus, bonusCount));

				level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.85f, 1.15f);
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.75f, 1.2f);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy + 0.15, cz, 8, 0.28, 0.2, 0.28, 0.03);

				if (player != null) {
					player.sendOverlayMessage(finalReelBar.copy()
							.append(Component.translatable("message.tomyen.slot_machine.small_win", emeralds)
									.withStyle(ChatFormatting.AQUA)));
				}
			}
			case WHIFF -> {
				level.playSound(null, pos, Trombones.SAD_TROMBONE, SoundSource.BLOCKS, 0.85f, 1.0f);
				level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.75f, 0.9f);
				level.sendParticles(ParticleTypes.SMOKE, cx, cy + 0.15, cz, 10, 0.25, 0.2, 0.25, 0.02);

				if (player != null) {
					player.sendOverlayMessage(finalReelBar.copy()
							.append(Component.translatable("message.tomyen.slot_machine.whiff")
									.withStyle(ChatFormatting.RED)));
				}
			}
		}
	}

	private static void giveOrDrop(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) return;
		if (player != null && player.isAlive() && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0) {
			CasinoChipItem.giveOrDrop(player, stack);
		} else {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		// Refund wager cleanly if broken mid-spin!
		if (level instanceof ServerLevel sl && spinning) {
			int refund = highStakes ? 5 : 1;
			Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					new ItemStack(Items.EMERALD, refund));
			spinning = false;
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		spinning = input.getBooleanOr("spinning", false);
		ticks = input.getIntOr("ticks", 0);
		highStakes = input.getBooleanOr("high_stakes", false);
		plannedTier = Tier.byOrdinal(input.getIntOr("tier", 0));
		finalReels[0] = input.getIntOr("r0", SYM_CHERRY);
		finalReels[1] = input.getIntOr("r1", SYM_EMERALD);
		finalReels[2] = input.getIntOr("r2", SYM_FISH);
		String uuidStr = input.getStringOr("player", "");
		if (!uuidStr.isEmpty()) {
			try {
				playerId = UUID.fromString(uuidStr);
			} catch (IllegalArgumentException ignored) {
				playerId = null;
			}
		} else {
			playerId = null;
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("spinning", spinning);
		output.putInt("ticks", ticks);
		output.putBoolean("high_stakes", highStakes);
		output.putInt("tier", plannedTier.ordinal());
		output.putInt("r0", finalReels[0]);
		output.putInt("r1", finalReels[1]);
		output.putInt("r2", finalReels[2]);
		if (playerId != null) {
			output.putString("player", playerId.toString());
		}
	}
}
