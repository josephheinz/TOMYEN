package com.jheinz.tomyen.danceoff;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;

/**
 * Villager Dance-Off: an 8-beat escalating rhythm showdown against any adult Villager!
 * <ul>
 *   <li><b>Manual Challenge:</b> Sneak + Right-Click an adult Villager while holding a Music Disc, Note Block, or Jukebox (item is not consumed).</li>
 *   <li><b>Spontaneous Village Challenge:</b> Idle adult Villagers near a Bell or Jukebox occasionally get musical notes overhead for 20s — Sneak + Right-Click empty-handed to accept!</li>
 *   <li><b>Victory:</b> 6–12 Emeralds, 2 minutes Hero of the Village I, 25% random Music Disc drop, and {@code tomyen:exploration/dance_off_champion} advancement!</li>
 * </ul>
 */
public final class DanceOff {
	public static final int TOTAL_BEATS = 8;
	public static final int MAX_SCORE = TOTAL_BEATS * 2;
	public static final int WIN_THRESHOLD = 9;

	private static final int CHALLENGE_DURATION_TICKS = 20 * 20; // 20s
	private static final int LOSS_COOLDOWN_TICKS = 15 * 20;      // 15s short rematch cooldown
	private static final int WIN_COOLDOWN_TICKS = 35 * 20;       // 35s cooldown after winning
	private static final int MAX_SESSION_TICKS = 30 * 20;        // 30s safety cap
	private static final double MAX_DISTANCE_SQR = 14.0 * 14.0;
	private static final int SPONTANEOUS_SCAN_INTERVAL = 40;     // every 2 seconds

	/** Rising funky note-block melody pitches across the 8 beats. */
	private static final float[] MELODY_PITCHES = {
			0.7937f, 0.8909f, 1.0f, 1.1892f, 1.0595f, 1.3348f, 1.4983f, 1.7818f
	};

	private static final Item[] REWARD_DISCS = {
			Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS, Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR,
			Items.MUSIC_DISC_MALL, Items.MUSIC_DISC_MELLOHI, Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD,
			Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_WAIT, Items.MUSIC_DISC_PIGSTEP, Items.MUSIC_DISC_OTHERSIDE,
			Items.MUSIC_DISC_RELIC, Items.MUSIC_DISC_CREATOR, Items.MUSIC_DISC_PRECIPICE
	};

	private static final String[] LOSS_QUIP_KEYS = {
			"message.tomyen.dance_off.loss_quip_1",
			"message.tomyen.dance_off.loss_quip_2",
			"message.tomyen.dance_off.loss_quip_3",
			"message.tomyen.dance_off.loss_quip_4",
			"message.tomyen.dance_off.loss_quip_5"
	};

	private static final Map<UUID, DanceSession> ACTIVE_BY_PLAYER = new HashMap<>();
	private static final Map<UUID, DanceSession> ACTIVE_BY_VILLAGER = new HashMap<>();
	private static final Map<UUID, Long> VILLAGER_COOLDOWN_UNTIL = new HashMap<>();
	private static final Map<UUID, SpontaneousChallenge> SPONTANEOUS_BY_VILLAGER = new HashMap<>();
	private static final Map<UUID, Long> PLAYER_SPONTANEOUS_COOLDOWN = new HashMap<>();

	private static int nextSessionId = 1;
	private static long serverTickCounter;

	private DanceOff() {
	}

	private static final class DanceSession {
		final int id;
		final UUID playerId;
		final UUID villagerId;
		final ServerLevel level;
		int ticks;
		int beatsScored;
		int score;
		int perfects;

		DanceSession(int id, UUID playerId, UUID villagerId, ServerLevel level) {
			this.id = id;
			this.playerId = playerId;
			this.villagerId = villagerId;
			this.level = level;
		}
	}

	private static final class SpontaneousChallenge {
		final UUID villagerId;
		final UUID targetPlayerId;
		final ServerLevel level;
		int remainingTicks;

		SpontaneousChallenge(UUID villagerId, UUID targetPlayerId, ServerLevel level, int remainingTicks) {
			this.villagerId = villagerId;
			this.targetPlayerId = targetPlayerId;
			this.level = level;
			this.remainingTicks = remainingTicks;
		}
	}

	public static boolean isDancing(UUID playerId) {
		return ACTIVE_BY_PLAYER.containsKey(playerId);
	}

	private static boolean isDanceTriggerItem(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		return stack.is(Items.NOTE_BLOCK)
				|| stack.is(Items.JUKEBOX)
				|| stack.has(DataComponents.JUKEBOX_PLAYABLE);
	}

	public static void initialize() {
		DanceOffNetworking.initialize();

		// Prevent accidental punches / block uses / item uses while in a Dance-Off
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (!level.isClientSide() && isDancing(player.getUUID())) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (!level.isClientSide() && isDancing(player.getUUID())) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() && isDancing(player.getUUID())) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		// Main Dance-Off Trigger: Sneak + Right-Click an adult Villager!
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide() && isDancing(player.getUUID())) {
				return InteractionResult.FAIL;
			}
			if (!(entity instanceof Villager villager) || !player.isShiftKeyDown()) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			boolean musicItem = isDanceTriggerItem(held);
			boolean emptyHand = held.isEmpty();
			if (!musicItem && !emptyHand) {
				return InteractionResult.PASS;
			}

			if (level.isClientSide()) {
				// On client: only swallow right-click immediately if holding a music item, or let server decide for empty-hand challenge
				return musicItem ? InteractionResult.SUCCESS : InteractionResult.PASS;
			}

			if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
				return InteractionResult.PASS;
			}

			SpontaneousChallenge challenge = SPONTANEOUS_BY_VILLAGER.get(villager.getUUID());
			if (emptyHand) {
				if (challenge == null) {
					return InteractionResult.PASS; // Normal sneak-click when no spontaneous challenge is active
				}
			}

			if (villager.isBaby()) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.baby")
						.withStyle(ChatFormatting.YELLOW));
				return InteractionResult.SUCCESS;
			}

			if (ACTIVE_BY_PLAYER.containsKey(sp.getUUID()) || ACTIVE_BY_VILLAGER.containsKey(villager.getUUID())) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.busy")
						.withStyle(ChatFormatting.YELLOW));
				return InteractionResult.SUCCESS;
			}

			long now = serverTickCounter;
			long cdUntil = VILLAGER_COOLDOWN_UNTIL.getOrDefault(villager.getUUID(), 0L);
			if (cdUntil > now) {
				int sec = Math.max(1, (int) ((cdUntil - now + 19) / 20));
				sp.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.cooldown", sec)
						.withStyle(ChatFormatting.YELLOW));
				return InteractionResult.SUCCESS;
			}

			SPONTANEOUS_BY_VILLAGER.remove(villager.getUUID());
			startDanceOff(sl, sp, villager);
			return InteractionResult.SUCCESS;
		});

		ServerTickEvents.END_SERVER_TICK.register(DanceOff::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> abortForPlayer(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ACTIVE_BY_PLAYER.clear();
			ACTIVE_BY_VILLAGER.clear();
			VILLAGER_COOLDOWN_UNTIL.clear();
			SPONTANEOUS_BY_VILLAGER.clear();
			PLAYER_SPONTANEOUS_COOLDOWN.clear();
		});
	}

	private static void startDanceOff(ServerLevel level, ServerPlayer player, Villager villager) {
		int sid = nextSessionId++;
		long seed = level.getRandom().nextLong();
		DanceSession session = new DanceSession(sid, player.getUUID(), villager.getUUID(), level);
		ACTIVE_BY_PLAYER.put(player.getUUID(), session);
		ACTIVE_BY_VILLAGER.put(villager.getUUID(), session);

		// Opening groove flourish!
		level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.9f, 1.15f);
		level.playSound(null, villager.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.RECORDS, 0.9f, 1.0f);
		level.playSound(null, villager.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.RECORDS, 0.9f, 1.25f);
		spawnNoteRing(level, villager.position().add(0.0, 2.0, 0.0), 8, level.getRandom());
		hopEntity(villager, 0.34, true);

		player.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.started")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		ServerPlayNetworking.send(player, new DanceOffNetworking.StartPayload(sid, villager.getId(), seed, TOTAL_BEATS));
	}

	private static void tick(MinecraftServer server) {
		serverTickCounter++;
		tickSessions(server);
		tickSpontaneousChallenges(server);
		if (serverTickCounter % SPONTANEOUS_SCAN_INTERVAL == 0) {
			scanForSpontaneousChallenges(server);
		}
	}

	private static void tickSessions(MinecraftServer server) {
		Iterator<Map.Entry<UUID, DanceSession>> it = ACTIVE_BY_PLAYER.entrySet().iterator();
		while (it.hasNext()) {
			DanceSession session = it.next().getValue();
			session.ticks++;
			ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
			Villager villager = session.level.getEntity(session.villagerId) instanceof Villager v ? v : null;

			if (player == null || !player.isAlive() || villager == null || !villager.isAlive()
					|| player.level() != session.level
					|| player.distanceToSqr(villager) > MAX_DISTANCE_SQR
					|| session.ticks > MAX_SESSION_TICKS) {
				it.remove();
				ACTIVE_BY_VILLAGER.remove(session.villagerId);
				if (player != null && player.isAlive()) {
					ServerPlayNetworking.send(player, new DanceOffNetworking.EndPayload(
							session.id, false, session.score, MAX_SCORE, session.perfects, 0, false));
					player.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.cancelled")
							.withStyle(ChatFormatting.GRAY));
				}
				continue;
			}

			// Live world choreography: villager faces player, bounces & spins on the beat!
			villager.getNavigation().stop();
			villager.getLookControl().setLookAt(player, 35.0f, 35.0f);

			if (session.ticks % 10 == 0) {
				hopEntity(villager, 0.28, true);
				float spinYaw = (villager.getYRot() + 45.0f) % 360.0f;
				villager.setYBodyRot(spinYaw);
				RandomSource rng = session.level.getRandom();
				spawnNoteBurst(session.level, villager.getX(), villager.getY() + 2.1, villager.getZ(), 2, rng);
				spawnNoteBurst(session.level, player.getX(), player.getY() + 2.1, player.getZ(), 1, rng);
			}
			// Subtle groovy bassline pulse every 12 ticks
			if (session.ticks % 12 == 0) {
				float bassPitch = (session.ticks / 12) % 2 == 0 ? 0.75f : 0.94f;
				session.level.playSound(null, villager.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(),
						SoundSource.RECORDS, 0.45f, bassPitch);
			}
		}
	}

	static void onBeatHit(ServerPlayer player, DanceOffNetworking.BeatHitPayload payload) {
		DanceSession session = ACTIVE_BY_PLAYER.get(player.getUUID());
		if (session == null || session.id != payload.sessionId()) {
			return;
		}
		if (payload.beatIndex() != session.beatsScored || session.beatsScored >= TOTAL_BEATS) {
			return;
		}
		int grade = Mth.clamp(payload.grade(), DanceOffNetworking.GRADE_MISS, DanceOffNetworking.GRADE_PERFECT);
		session.score += grade;
		if (grade == DanceOffNetworking.GRADE_PERFECT) {
			session.perfects++;
		}
		int beatIdx = session.beatsScored;
		session.beatsScored++;

		ServerLevel level = session.level;
		RandomSource rng = level.getRandom();
		Villager villager = level.getEntity(session.villagerId) instanceof Villager v ? v : null;
		float pitch = MELODY_PITCHES[Math.min(beatIdx, MELODY_PITCHES.length - 1)];

		if (grade == DanceOffNetworking.GRADE_PERFECT) {
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 0.95f, pitch);
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.RECORDS, 0.85f, pitch * 1.25f);
			spawnNoteRing(level, player.position().add(0.0, 1.9, 0.0), 6, rng);
			level.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 1.4, player.getZ(), 6, 0.35, 0.3, 0.35, 0.04);
			hopPlayer(player, 0.28);
			if (villager != null) {
				hopEntity(villager, 0.38, true);
				spawnNoteRing(level, villager.position().add(0.0, 1.9, 0.0), 6, rng);
			}
		} else if (grade == DanceOffNetworking.GRADE_GOOD) {
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.RECORDS, 0.85f, pitch);
			spawnNoteBurst(level, player.getX(), player.getY() + 2.0, player.getZ(), 4, rng);
			hopPlayer(player, 0.20);
			if (villager != null) {
				hopEntity(villager, 0.30, true);
				spawnNoteBurst(level, villager.getX(), villager.getY() + 2.0, villager.getZ(), 3, rng);
			}
		} else {
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.RECORDS, 0.85f, 0.52f);
			level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.4, player.getZ(), 5, 0.25, 0.2, 0.25, 0.02);
			if (villager != null) {
				level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.7f, 1.1f);
			}
		}

		if (session.beatsScored >= TOTAL_BEATS) {
			finishDanceOff(session, player, villager);
		}
	}

	static void onCancel(ServerPlayer player, int sessionId) {
		DanceSession session = ACTIVE_BY_PLAYER.get(player.getUUID());
		if (session != null && session.id == sessionId) {
			abortForPlayer(player.getUUID());
		}
	}

	private static void abortForPlayer(UUID playerId) {
		DanceSession removed = ACTIVE_BY_PLAYER.remove(playerId);
		if (removed != null) {
			ACTIVE_BY_VILLAGER.remove(removed.villagerId);
		}
	}

	private static void finishDanceOff(DanceSession session, ServerPlayer player, Villager villager) {
		ACTIVE_BY_PLAYER.remove(session.playerId);
		ACTIVE_BY_VILLAGER.remove(session.villagerId);

		ServerLevel level = session.level;
		RandomSource rng = level.getRandom();
		boolean won = session.score >= WIN_THRESHOLD;
		int emeralds = 0;
		boolean droppedDisc = false;

		if (won) {
			VILLAGER_COOLDOWN_UNTIL.put(session.villagerId, serverTickCounter + WIN_COOLDOWN_TICKS);
			emeralds = 6 + rng.nextInt(7); // 6–12 Emeralds!
			Vec3 dropPos = villager != null ? villager.position().add(0.0, 0.9, 0.0) : player.position().add(0.0, 0.5, 0.0);
			Containers.dropItemStack(level, dropPos.x, dropPos.y, dropPos.z, new ItemStack(Items.EMERALD, emeralds));

			// 25% chance to drop a random Music Disc!
			if (rng.nextFloat() < 0.25f) {
				Item disc = REWARD_DISCS[rng.nextInt(REWARD_DISCS.length)];
				Containers.dropItemStack(level, dropPos.x, dropPos.y + 0.15, dropPos.z, new ItemStack(disc, 1));
				droppedDisc = true;
			}

			// 2 minutes (2400 ticks) of Hero of the Village I!
			player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 2400, 0));

			// Grant advancement tomyen:exploration/dance_off_champion
			grantChampionAdvancement(player);

			// Big celebratory fanfare & sparkles!
			if (villager != null) {
				hopEntity(villager, 0.44, true);
				level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0f, 1.05f);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.4, villager.getZ(),
						24, 0.5, 0.5, 0.5, 0.06);
				level.sendParticles(ParticleTypes.FIREWORK, villager.getX(), villager.getY() + 1.6, villager.getZ(),
						18, 0.4, 0.4, 0.4, 0.12);
				spawnNoteRing(level, villager.position().add(0.0, 2.0, 0.0), 12, rng);
			}
			level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.15f);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.3, player.getZ(),
					16, 0.45, 0.45, 0.45, 0.05);

			if (droppedDisc) {
				player.sendSystemMessage(Component.translatable("message.tomyen.dance_off.win_disc",
						session.score, MAX_SCORE, emeralds).withStyle(ChatFormatting.GOLD));
			} else {
				player.sendSystemMessage(Component.translatable("message.tomyen.dance_off.win",
						session.score, MAX_SCORE, emeralds).withStyle(ChatFormatting.GREEN));
			}
		} else {
			VILLAGER_COOLDOWN_UNTIL.put(session.villagerId, serverTickCounter + LOSS_COOLDOWN_TICKS);
			if (villager != null) {
				hopEntity(villager, 0.40, true);
				villager.setYBodyRot((villager.getYRot() + 180.0f) % 360.0f);
				level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0f, 0.95f);
				level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9f, 1.1f);
				spawnNoteRing(level, villager.position().add(0.0, 2.0, 0.0), 8, rng);
			}
			String quipKey = LOSS_QUIP_KEYS[rng.nextInt(LOSS_QUIP_KEYS.length)];
			player.sendSystemMessage(Component.translatable(quipKey).withStyle(ChatFormatting.YELLOW));
		}

		ServerPlayNetworking.send(player, new DanceOffNetworking.EndPayload(
				session.id, won, session.score, MAX_SCORE, session.perfects, emeralds, droppedDisc));
	}

	private static void grantChampionAdvancement(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		if (server == null) {
			return;
		}
		AdvancementHolder holder = server.getAdvancements().get(MyMod.id("exploration/dance_off_champion"));
		if (holder != null) {
			player.getAdvancements().award(holder, "won_dance_off");
		}
	}

	private static void tickSpontaneousChallenges(MinecraftServer server) {
		Iterator<Map.Entry<UUID, SpontaneousChallenge>> it = SPONTANEOUS_BY_VILLAGER.entrySet().iterator();
		while (it.hasNext()) {
			SpontaneousChallenge ch = it.next().getValue();
			ch.remainingTicks--;
			Villager villager = ch.level.getEntity(ch.villagerId) instanceof Villager v ? v : null;
			if (ch.remainingTicks <= 0 || villager == null || !villager.isAlive()
					|| ACTIVE_BY_VILLAGER.containsKey(ch.villagerId)) {
				it.remove();
				continue;
			}
			if (ch.remainingTicks % 10 == 0) {
				spawnNoteBurst(ch.level, villager.getX(), villager.getY() + 2.25, villager.getZ(), 2, ch.level.getRandom());
			}
			if (ch.remainingTicks % 30 == 0) {
				hopEntity(villager, 0.25, false);
			}
		}
	}

	private static void scanForSpontaneousChallenges(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || !player.isAlive() || isDancing(player.getUUID())) {
				continue;
			}
			long now = serverTickCounter;
			if (PLAYER_SPONTANEOUS_COOLDOWN.getOrDefault(player.getUUID(), 0L) > now) {
				continue;
			}
			ServerLevel level = player.level();
			RandomSource rng = level.getRandom();
			// Rare spontaneous challenge (~4% per 2-second scan when idling near a village bell/jukebox)
			if (rng.nextFloat() >= 0.04f) {
				continue;
			}
			AABB search = player.getBoundingBox().inflate(14.0, 5.0, 14.0);
			List<Villager> villagers = level.getEntitiesOfClass(Villager.class, search,
					v -> v.isAlive() && !v.isBaby() && !v.isSleeping()
							&& !ACTIVE_BY_VILLAGER.containsKey(v.getUUID())
							&& !SPONTANEOUS_BY_VILLAGER.containsKey(v.getUUID())
							&& VILLAGER_COOLDOWN_UNTIL.getOrDefault(v.getUUID(), 0L) <= now);
			if (villagers.isEmpty()) {
				continue;
			}
			Villager candidate = villagers.get(rng.nextInt(villagers.size()));
			if (!isNearBellOrJukebox(level, candidate.blockPosition())) {
				continue;
			}

			SPONTANEOUS_BY_VILLAGER.put(candidate.getUUID(),
					new SpontaneousChallenge(candidate.getUUID(), player.getUUID(), level, CHALLENGE_DURATION_TICKS));
			PLAYER_SPONTANEOUS_COOLDOWN.put(player.getUUID(), now + 20L * 75L); // At most once every 75s per player

			level.playSound(null, candidate.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 0.85f, 1.25f);
			level.playSound(null, candidate.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.8f, 1.2f);
			spawnNoteRing(level, candidate.position().add(0.0, 2.2, 0.0), 6, rng);
			hopEntity(candidate, 0.30, true);
			player.sendOverlayMessage(Component.translatable("message.tomyen.dance_off.spontaneous_prompt")
					.withStyle(ChatFormatting.GOLD));
		}
	}

	private static boolean isNearBellOrJukebox(ServerLevel level, BlockPos center) {
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -10; dx <= 10; dx += 2) {
			for (int dy = -3; dy <= 4; dy++) {
				for (int dz = -10; dz <= 10; dz += 2) {
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					BlockState st = level.getBlockState(cursor);
					if (st.is(Blocks.BELL) || st.is(Blocks.JUKEBOX)) {
						return true;
					}
				}
			}
		}
		// Fine check on odd offsets within 6 blocks so we never miss a nearby bell/jukebox
		for (int dx = -6; dx <= 6; dx++) {
			for (int dy = -2; dy <= 3; dy++) {
				for (int dz = -6; dz <= 6; dz++) {
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					BlockState st = level.getBlockState(cursor);
					if (st.is(Blocks.BELL) || st.is(Blocks.JUKEBOX)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static void hopEntity(Villager villager, double yVel, boolean forceSpin) {
		if (villager.onGround()) {
			Vec3 cur = villager.getDeltaMovement();
			villager.setDeltaMovement(cur.x * 0.2, yVel, cur.z * 0.2);
			villager.needsSync = true;
		}
		if (forceSpin) {
			villager.setYHeadRot((villager.getYHeadRot() + 35.0f) % 360.0f);
		}
	}

	private static void hopPlayer(ServerPlayer player, double yVel) {
		if (player.onGround()) {
			Vec3 cur = player.getDeltaMovement();
			player.setDeltaMovement(cur.x, Math.max(cur.y, yVel), cur.z);
			player.needsSync = true;
		}
	}

	private static void spawnNoteBurst(ServerLevel level, double x, double y, double z, int count, RandomSource rng) {
		for (int i = 0; i < count; i++) {
			double ox = (rng.nextDouble() - 0.5) * 0.7;
			double oy = rng.nextDouble() * 0.35;
			double oz = (rng.nextDouble() - 0.5) * 0.7;
			double hue = rng.nextInt(25) / 24.0;
			level.sendParticles(ParticleTypes.NOTE, x + ox, y + oy, z + oz, 0, hue, 0.0, 0.0, 1.0);
		}
	}

	private static void spawnNoteRing(ServerLevel level, Vec3 center, int count, RandomSource rng) {
		for (int i = 0; i < count; i++) {
			double angle = (i / (double) count) * Math.PI * 2.0;
			double rx = center.x + Math.cos(angle) * 0.65;
			double rz = center.z + Math.sin(angle) * 0.65;
			double hue = ((i * 3 + rng.nextInt(4)) % 25) / 24.0;
			level.sendParticles(ParticleTypes.NOTE, rx, center.y + rng.nextDouble() * 0.25, rz, 0, hue, 0.0, 0.0, 1.0);
		}
	}
}
