package com.jheinz.tomyen.boss.summoners;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModEntities;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.alien.Ufo;
import com.jheinz.tomyen.alien.UfoSightings;
import com.jheinz.tomyen.detector.Detectors;
import com.jheinz.tomyen.fishing.catfish.GiantCatfish;
import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.skullcrane.Skullcrane;
import com.jheinz.tomyen.skullcrane.SkullcraneLeader;
import com.jheinz.tomyen.skullcrane.Skullcranes;
import com.jheinz.tomyen.vampire.Vampire;
import com.jheinz.tomyen.werewolf.Werewolf;
import com.jheinz.tomyen.werewolf.Werewolves;

/**
 * Backlog #4 — 9 Craftable Terraria-Style Boss Summoner Items:
 * <ol>
 *   <li>{@link #SCRAP_LURE} — Summons The Scrap King ({@code tomyen:scrap_king}) on solid ground (Tier 1).</li>
 *   <li>{@link #SHALE_EFFIGY} — Summons The Slag Colossus ({@code tomyen:slag_colossus}) anywhere, with underground resonance (Tier 1.5).</li>
 *   <li>{@link #CHUM_BOMB} — Summons the Dread Catfish Matriarch ({@code tomyen:dread_catfish_matriarch}) or Giant Catfish from water (Tier 2).</li>
 *   <li>{@link #SKULLCRANE_SIGNAL_BEACON} — Summons the Skullcrane Overlord ({@code tomyen:skullcrane_overlord}) or Leader + 2 escorts (Tier 2.5).</li>
 *   <li>{@link #BLOOD_MOON_HORN} — Night/darkness Blood Moon Hunt: Alpha Werewolf + Vampire.</li>
 *   <li>{@link #ALIEN_TRANSPONDER} — Calls an immediate UFO Landing via {@link UfoSightings#land} (or visit fallback).</li>
 *   <li>{@link #SILVER_BLOOD_CHALICE} — Night/darkness summoner for The Crimson Sovereign ({@code tomyen:crimson_sovereign}).</li>
 *   <li>{@link #STARBOUND_LURE} — Open-sky summoner for the Starbound Core ({@code tomyen:starbound_core}) with meteorite resonance.</li>
 *   <li>{@link #CINDER_DRAKE_EFFIGY} — Open-sky summoner for the Ancient Cinder Drake ({@code tomyen:ancient_cinder_drake}).</li>
 * </ol>
 */
public final class BossSummoners {
	private static final double ANNOUNCE_RADIUS = 64.0;

	public static final Item SCRAP_LURE = summoner(
			"scrap_lure",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
			ChatFormatting.GOLD,
			BossSummoners::summonScrapKing);

	public static final Item SHALE_EFFIGY = summoner(
			"shale_effigy",
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant(),
			ChatFormatting.GOLD,
			BossSummoners::summonSlagColossus);

	public static final Item CHUM_BOMB = summoner(
			"chum_bomb",
			new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
			ChatFormatting.DARK_AQUA,
			BossSummoners::summonAbyssalCatfish);

	public static final Item SKULLCRANE_SIGNAL_BEACON = summoner(
			"skullcrane_signal_beacon",
			new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
			ChatFormatting.RED,
			BossSummoners::summonSkullcranePack);

	public static final Item BLOOD_MOON_HORN = summoner(
			"blood_moon_horn",
			new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
			ChatFormatting.DARK_RED,
			BossSummoners::summonBloodMoonHunt);

	public static final Item ALIEN_TRANSPONDER = summoner(
			"alien_transponder",
			new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
			ChatFormatting.GREEN,
			BossSummoners::summonUfoLanding);

	public static final Item SILVER_BLOOD_CHALICE = summoner(
			"silver_blood_chalice",
			new Item.Properties().stacksTo(16).rarity(Rarity.EPIC),
			ChatFormatting.DARK_RED,
			BossSummoners::summonCrimsonSovereign);

	public static final Item STARBOUND_LURE = summoner(
			"starbound_lure",
			new Item.Properties().stacksTo(16).rarity(Rarity.EPIC),
			ChatFormatting.LIGHT_PURPLE,
			BossSummoners::summonStarboundCore);

	public static final Item CINDER_DRAKE_EFFIGY = summoner(
			"cinder_drake_effigy",
			new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant(),
			ChatFormatting.GOLD,
			BossSummoners::summonAncientCinderDrake);

	public static final List<Item> ALL = List.of(
			SCRAP_LURE,
			SHALE_EFFIGY,
			CHUM_BOMB,
			SKULLCRANE_SIGNAL_BEACON,
			BLOOD_MOON_HORN,
			ALIEN_TRANSPONDER,
			SILVER_BLOOD_CHALICE,
			STARBOUND_LURE,
			CINDER_DRAKE_EFFIGY);

	// --- Dedicated Creative Tab: TOMYEN: Bosses & Summoners ----------------------------------------------------

	public static final ResourceKey<CreativeModeTab> BOSSES_TAB_KEY =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, MyMod.id("bosses"));

	public static final CreativeModeTab BOSSES_TAB = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			BOSSES_TAB_KEY,
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.tomyen.bosses"))
					.icon(() -> new ItemStack(SILVER_BLOOD_CHALICE))
					.displayItems((params, out) -> {
						for (Item item : ALL) {
							out.accept(item);
						}
					})
					.build());

	private BossSummoners() {
	}

	private static Item summoner(String name, Item.Properties properties, ChatFormatting accent, BossSummonerItem.SummonAction action) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(
				BuiltInRegistries.ITEM,
				key,
				new BossSummonerItem(
						properties.setId(key),
						"tooltip.tomyen." + name + ".summons",
						"tooltip.tomyen." + name + ".condition",
						accent,
						action));
	}

	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output ->
				output.insertAfter(Items.TOTEM_OF_UNDYING,
						SCRAP_LURE, SHALE_EFFIGY, CHUM_BOMB, SKULLCRANE_SIGNAL_BEACON,
						BLOOD_MOON_HORN, ALIEN_TRANSPONDER, SILVER_BLOOD_CHALICE,
						STARBOUND_LURE, CINDER_DRAKE_EFFIGY));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output ->
				output.insertAfter(Items.RECOVERY_COMPASS,
						SCRAP_LURE, SHALE_EFFIGY, CHUM_BOMB, SKULLCRANE_SIGNAL_BEACON,
						BLOOD_MOON_HORN, ALIEN_TRANSPONDER, SILVER_BLOOD_CHALICE,
						STARBOUND_LURE, CINDER_DRAKE_EFFIGY));
	}

	// ==========================================================================================================
	// 1. Scrap Lure -> The Scrap King (tomyen:scrap_king)
	// ==========================================================================================================

	private static boolean summonScrapKing(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("scrap_king"));
		if (opt.isEmpty()) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.not_available",
					Component.translatable("boss.tomyen.scrap_king.name"));
			return false;
		}
		Vec3 spot = findGroundSpot(sl, sp, 7.0, 12.0);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Entity boss = spawnEntity(sl, sp, opt.get(), spot);
		if (boss == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		sl.sendParticles(new DustParticleOptions(0xC76832, 1.8f), spot.x, spot.y + 1.2, spot.z, 55, 1.1, 1.0, 1.1, 0.08);
		sl.sendParticles(ParticleTypes.CRIT, spot.x, spot.y + 1.5, spot.z, 35, 0.9, 0.9, 0.9, 0.25);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 0.6, spot.z, 25, 0.8, 0.4, 0.8, 0.04);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.8f, 0.65f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.IRON_GOLEM_HURT, SoundSource.HOSTILE, 1.6f, 0.6f);

		announceNearby(sl, spot, Component.translatable("chat.tomyen.scrap_lure.summoned")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 2. Shale Effigy -> The Slag Colossus (tomyen:slag_colossus)
	// ==========================================================================================================

	private static boolean summonSlagColossus(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("slag_colossus"));
		if (opt.isEmpty()) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.not_available",
					Component.translatable("boss.tomyen.slag_colossus.name"));
			return false;
		}
		Vec3 spot = findGroundSpot(sl, sp, 7.0, 12.0);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Entity boss = spawnEntity(sl, sp, opt.get(), spot);
		if (boss == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		boolean underground = !sl.canSeeSky(sp.blockPosition()) || sp.getY() < 56.0;
		sl.sendParticles(new DustParticleOptions(0xF57B1B, 2.0f), spot.x, spot.y + 1.5, spot.z, 65, 1.2, 1.2, 1.2, 0.08);
		sl.sendParticles(ParticleTypes.LAVA, spot.x, spot.y + 1.2, spot.z, underground ? 40 : 24, 1.0, 0.8, 1.0, 0.12);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 1.0, spot.z, 35, 1.0, 0.6, 1.0, 0.05);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.3f, 0.55f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.6f, 0.65f);

		announceNearby(sl, spot, Component.translatable("chat.tomyen.shale_effigy.summoned")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		if (underground) {
			announceNearby(sl, spot, Component.translatable("chat.tomyen.shale_effigy.underground_bonus")
					.withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
		}
		return true;
	}

	// ==========================================================================================================
	// 3. Abyssal Chum Bomb -> Dread Catfish Matriarch (fallback: Giant Catfish)
	// ==========================================================================================================

	private static boolean summonAbyssalCatfish(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		Vec3 waterSpot = findWaterSpot(sl, sp);
		if (waterSpot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.chum_bomb.need_water");
			return false;
		}

		Optional<EntityType<?>> matriarchOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("dread_catfish_matriarch"));
		Vec3 spawnPos = new Vec3(waterSpot.x, waterSpot.y - 1.2, waterSpot.z);
		boolean isMatriarch = matriarchOpt.isPresent();

		Entity spawned;
		if (isMatriarch) {
			spawned = spawnEntity(sl, sp, matriarchOpt.get(), spawnPos);
		} else {
			GiantCatfish fish = GiantCatfishes.GIANT_CATFISH_ENTITY.create(sl, EntitySpawnReason.EVENT);
			if (fish == null) {
				BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
				return false;
			}
			float yaw = yawToward(spawnPos, sp.position());
			fish.snapTo(spawnPos.x, spawnPos.y, spawnPos.z, yaw, 0.0f);
			fish.yBodyRot = yaw;
			fish.yHeadRot = yaw;
			for (int i = 0; i < 4 && !sl.noCollision(fish); i++) {
				fish.setPos(fish.getX(), fish.getY() + 0.5, fish.getZ());
			}
			fish.finalizeSpawn(sl, sl.getCurrentDifficultyAt(fish.blockPosition()), EntitySpawnReason.EVENT, null);
			fish.setPersistenceRequired();
			fish.setTarget(sp);
			sl.addFreshEntity(fish);
			spawned = fish;
		}

		if (spawned == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		spawned.setDeltaMovement(spawned.getDeltaMovement().add(0.0, 0.45, 0.0));
		spawned.needsSync = true;

		sl.sendParticles(ParticleTypes.SPLASH, waterSpot.x, waterSpot.y + 0.4, waterSpot.z, 90, 1.5, 0.4, 1.5, 0.35);
		sl.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, waterSpot.x, waterSpot.y - 0.5, waterSpot.z, 60, 1.2, 0.6, 1.2, 0.15);
		sl.sendParticles(new DustParticleOptions(0x7A3828, 1.7f), waterSpot.x, waterSpot.y + 0.3, waterSpot.z, 45, 1.2, 0.3, 1.2, 0.08);
		sl.playSound(null, waterSpot.x, waterSpot.y, waterSpot.z, GiantCatfishes.SPLASH, SoundSource.HOSTILE, 2.4f, 0.72f);
		sl.playSound(null, waterSpot.x, waterSpot.y, waterSpot.z, GiantCatfishes.ROAR, SoundSource.HOSTILE, 3.0f, isMatriarch ? 0.72f : 0.85f);

		announceNearby(sl, waterSpot, Component.translatable(
						isMatriarch ? "chat.tomyen.chum_bomb.summoned_matriarch" : "chat.tomyen.chum_bomb.summoned")
				.withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 4. Skullcrane Signal Beacon -> Skullcrane Overlord (fallback: Leader) + 2 Escorts
	// ==========================================================================================================

	private static boolean summonSkullcranePack(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		Vec3 spot = findHoverSpot(sl, sp, 7.0, 12.0, 4.0, 6.0);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.skullcrane_signal_beacon.no_space");
			return false;
		}

		Optional<EntityType<?>> overlordOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("skullcrane_overlord"));
		boolean isOverlord = overlordOpt.isPresent();

		Entity commander;
		if (isOverlord) {
			commander = spawnEntity(sl, sp, overlordOpt.get(), spot);
		} else {
			SkullcraneLeader leader = Skullcranes.SKULLCRANE_LEADER.create(sl, EntitySpawnReason.EVENT);
			if (leader == null) {
				BossSummonerItem.warn(sp, "message.tomyen.skullcrane_signal_beacon.no_space");
				return false;
			}
			float yaw = yawToward(spot, sp.position());
			leader.snapTo(spot.x, spot.y, spot.z, yaw, 0.0f);
			leader.yBodyRot = yaw;
			leader.yHeadRot = yaw;
			leader.finalizeSpawn(sl, sl.getCurrentDifficultyAt(leader.blockPosition()), EntitySpawnReason.EVENT, null);
			leader.setPersistenceRequired();
			leader.setTarget(sp);
			sl.addFreshEntity(leader);
			commander = leader;
		}

		if (commander == null) {
			BossSummonerItem.warn(sp, "message.tomyen.skullcrane_signal_beacon.no_space");
			return false;
		}

		// Spawn 2 Skullcrane escorts flanking the commander
		for (int i = 0; i < 2; i++) {
			Skullcrane escort = Skullcranes.SKULLCRANE.create(sl, EntitySpawnReason.EVENT);
			if (escort == null) {
				continue;
			}
			double side = i == 0 ? -2.4 : 2.4;
			Vec3 escortPos = new Vec3(spot.x + side, spot.y + 0.6, spot.z + (i == 0 ? 1.2 : -1.2));
			float yaw = yawToward(escortPos, sp.position());
			escort.snapTo(escortPos.x, escortPos.y, escortPos.z, yaw, 0.0f);
			escort.yBodyRot = yaw;
			escort.yHeadRot = yaw;
			escort.finalizeSpawn(sl, sl.getCurrentDifficultyAt(escort.blockPosition()), EntitySpawnReason.EVENT, null);
			escort.setPersistenceRequired();
			escort.setTarget(sp);
			sl.addFreshEntity(escort);
		}

		// Red signal dust pillar rising from player and commander
		DustParticleOptions redDust = new DustParticleOptions(0xE6282E, 1.9f);
		for (int y = 0; y < 14; y++) {
			sl.sendParticles(redDust, sp.getX(), sp.getY() + 0.5 + y * 0.6, sp.getZ(), 5, 0.15, 0.1, 0.15, 0.01);
		}
		sl.sendParticles(redDust, spot.x, spot.y + 0.6, spot.z, 70, 1.6, 1.2, 1.6, 0.06);
		sl.sendParticles(ParticleTypes.SMOKE, spot.x, spot.y + 0.4, spot.z, 30, 1.0, 0.6, 1.0, 0.04);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.6f, 0.65f);
		sl.playSound(null, spot.x, spot.y, spot.z, Skullcranes.LIFT, SoundSource.HOSTILE, 2.0f, 0.72f);
		sl.playSound(null, spot.x, spot.y, spot.z, Skullcranes.CHATTER, SoundSource.HOSTILE, 1.5f, 0.65f);

		announceNearby(sl, spot, Component.translatable(
						isOverlord ? "chat.tomyen.skullcrane_signal_beacon.summoned_overlord"
								: "chat.tomyen.skullcrane_signal_beacon.summoned")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 5. Blood Moon Hunting Horn -> Alpha Werewolf + Vampire
	// ==========================================================================================================

	private static boolean summonBloodMoonHunt(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		if (!isNightOrDark(sl, sp.blockPosition())) {
			BossSummonerItem.warn(sp, "message.tomyen.blood_moon_horn.need_night");
			return false;
		}
		Vec3 wolfSpot = findGroundSpot(sl, sp, 8.0, 14.0);
		if (wolfSpot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Vec3 vampSpot = findGroundSpot(sl, sp, 7.0, 13.0);
		if (vampSpot == null) {
			vampSpot = wolfSpot.add(2.0, 0.0, -2.0);
		}

		Werewolf werewolf = Werewolves.WEREWOLF.create(sl, EntitySpawnReason.EVENT);
		Vampire vampire = ModEntities.VAMPIRE.create(sl, EntitySpawnReason.EVENT);
		if (werewolf == null || vampire == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		float wolfYaw = yawToward(wolfSpot, sp.position());
		werewolf.snapTo(wolfSpot.x, wolfSpot.y, wolfSpot.z, wolfYaw, 0.0f);
		werewolf.yBodyRot = wolfYaw;
		werewolf.yHeadRot = wolfYaw;
		werewolf.finalizeSpawn(sl, sl.getCurrentDifficultyAt(werewolf.blockPosition()), EntitySpawnReason.EVENT, null);
		AttributeInstance maxHp = werewolf.getAttribute(Attributes.MAX_HEALTH);
		if (maxHp != null) {
			maxHp.setBaseValue(60.0);
			werewolf.setHealth(60.0f);
		}
		AttributeInstance dmg = werewolf.getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmg != null) {
			dmg.setBaseValue(10.0);
		}
		werewolf.setCustomName(Component.translatable("entity.tomyen.alpha_werewolf").withStyle(ChatFormatting.DARK_RED));
		werewolf.setPersistenceRequired();
		werewolf.setTarget(sp);
		sl.addFreshEntity(werewolf);

		float vampYaw = yawToward(vampSpot, sp.position());
		vampire.snapTo(vampSpot.x, vampSpot.y, vampSpot.z, vampYaw, 0.0f);
		vampire.yBodyRot = vampYaw;
		vampire.yHeadRot = vampYaw;
		vampire.finalizeSpawn(sl, sl.getCurrentDifficultyAt(vampire.blockPosition()), EntitySpawnReason.EVENT, null);
		vampire.setPersistenceRequired();
		vampire.setTarget(sp);
		sl.addFreshEntity(vampire);

		DustParticleOptions crimsonDust = new DustParticleOptions(0xBA1428, 1.9f);
		sl.sendParticles(crimsonDust, sp.getX(), sp.getY() + 1.2, sp.getZ(), 45, 1.4, 0.9, 1.4, 0.05);
		sl.sendParticles(crimsonDust, wolfSpot.x, wolfSpot.y + 1.2, wolfSpot.z, 55, 1.0, 1.0, 1.0, 0.06);
		sl.sendParticles(crimsonDust, vampSpot.x, vampSpot.y + 1.2, vampSpot.z, 45, 0.9, 1.0, 0.9, 0.06);
		sl.sendParticles(ParticleTypes.SMOKE, vampSpot.x, vampSpot.y + 1.0, vampSpot.z, 28, 0.8, 0.8, 0.8, 0.04);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 3.0f, 0.72f);
		sl.playSound(null, wolfSpot.x, wolfSpot.y, wolfSpot.z, Werewolves.HOWL, SoundSource.HOSTILE, 2.8f, 0.82f);

		announceNearby(sl, sp.position(), Component.translatable("chat.tomyen.blood_moon_horn.summoned")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 6. UFO Landing Transponder -> UfoSightings.land (with visit fallback & polite refund)
	// ==========================================================================================================

	private static boolean summonUfoLanding(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		if (sl.dimension() != Level.OVERWORLD || !sl.canSeeSky(sp.blockPosition().above())) {
			BossSummonerItem.warn(sp, "message.tomyen.alien_transponder.need_sky");
			return false;
		}

		Ufo ufo = UfoSightings.land(sl, sp);
		boolean landed = ufo != null;
		if (ufo == null) {
			ufo = UfoSightings.visit(sl, sp);
		}
		if (ufo == null) {
			BossSummonerItem.warn(sp, "message.tomyen.alien_transponder.failed");
			return false;
		}

		DustParticleOptions greenSonar = new DustParticleOptions(0x36E870, 1.7f);
		for (int i = 0; i < 16; i++) {
			double angle = Mth.TWO_PI * i / 16.0;
			sl.sendParticles(greenSonar, sp.getX() + Math.cos(angle) * 2.0, sp.getY() + 1.0,
					sp.getZ() + Math.sin(angle) * 2.0, 2, 0.1, 0.2, 0.1, 0.02);
		}
		for (int y = 0; y < 12; y++) {
			sl.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0 + y * 0.8, sp.getZ(), 2, 0.12, 0.1, 0.12, 0.01);
		}
		sl.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 1.2, sp.getZ(), 40, 0.8, 0.8, 0.8, 0.3);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), Detectors.RADAR_ALARM, SoundSource.PLAYERS, 1.6f, 1.15f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), Aliens.UFO_BEAM, SoundSource.HOSTILE, 1.5f, 1.05f);

		announceNearby(sl, sp.position(), Component.translatable(
						landed ? "chat.tomyen.alien_transponder.landed" : "chat.tomyen.alien_transponder.visit_fallback")
				.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 7. Silver Blood Chalice -> The Crimson Sovereign (tomyen:crimson_sovereign)
	// ==========================================================================================================

	private static boolean summonCrimsonSovereign(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		if (!isNightOrDark(sl, sp.blockPosition())) {
			BossSummonerItem.warn(sp, "message.tomyen.silver_blood_chalice.need_dark");
			return false;
		}
		Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("crimson_sovereign"));
		if (opt.isEmpty()) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.not_available",
					Component.translatable("boss.tomyen.crimson_sovereign.name"));
			return false;
		}
		Vec3 spot = findHoverSpot(sl, sp, 6.0, 10.0, 2.0, 4.0);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Entity boss = spawnEntity(sl, sp, opt.get(), spot);
		if (boss == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		sl.sendParticles(new DustParticleOptions(0x9E0B1C, 2.2f), spot.x, spot.y + 1.2, spot.z, 80, 1.4, 1.4, 1.4, 0.06);
		sl.sendParticles(new DustParticleOptions(0xE83848, 1.5f), spot.x, spot.y + 1.2, spot.z, 45, 1.0, 1.0, 1.0, 0.08);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 1.0, spot.z, 35, 1.1, 1.0, 1.1, 0.04);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2.0f, 0.72f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.9f, 0.68f);

		announceNearby(sl, spot, Component.translatable("chat.tomyen.silver_blood_chalice.summoned")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// 8. Starbound Resonance Core -> Starbound Core (tomyen:starbound_core)
	// ==========================================================================================================

	private static boolean summonStarboundCore(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		if (!sl.canSeeSky(sp.blockPosition().above())) {
			BossSummonerItem.warn(sp, "message.tomyen.starbound_lure.need_sky");
			return false;
		}
		Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("starbound_core"));
		if (opt.isEmpty()) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.not_available",
					Component.translatable("boss.tomyen.starbound_core.name"));
			return false;
		}
		Vec3 spot = findHoverSpot(sl, sp, 8.0, 12.0, 4.0, 6.0);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Entity boss = spawnEntity(sl, sp, opt.get(), spot);
		if (boss == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		boolean nearMeteorite = hasNearbyMeteoriteBlocks(sl, sp.blockPosition(), 16);

		sl.sendParticles(new DustParticleOptions(0x9245FF, 2.1f), spot.x, spot.y + 1.0, spot.z, 80, 1.5, 1.5, 1.5, 0.08);
		sl.sendParticles(new DustParticleOptions(0x4FD9EB, 1.6f), spot.x, spot.y + 1.0, spot.z, 55, 1.2, 1.2, 1.2, 0.1);
		sl.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 1.0, spot.z, nearMeteorite ? 65 : 40, 1.4, 1.4, 1.4, 0.16);
		sl.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 1.0, spot.z, 60, 1.0, 1.0, 1.0, 0.5);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 0.9f, 1.15f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.5f, 1.2f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.8f, 0.75f);

		announceNearby(sl, spot, Component.translatable("chat.tomyen.starbound_lure.summoned")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		if (nearMeteorite) {
			announceNearby(sl, spot, Component.translatable("chat.tomyen.starbound_lure.meteorite_resonance")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
		}
		return true;
	}

	// ==========================================================================================================
	// 9. Cinder Drake Effigy -> Ancient Cinder Drake (tomyen:ancient_cinder_drake)
	// ==========================================================================================================

	private static boolean summonAncientCinderDrake(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		if (!sl.canSeeSky(sp.blockPosition().above())) {
			BossSummonerItem.warn(sp, "message.tomyen.cinder_drake_effigy.need_sky");
			return false;
		}
		Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(MyMod.id("ancient_cinder_drake"));
		if (opt.isEmpty()) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.not_available",
					Component.translatable("boss.tomyen.ancient_cinder_drake.name"));
			return false;
		}
		Vec3 spot = findHoverSpot(sl, sp, 10.0, 14.0, 4.0, 6.5);
		if (spot == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}
		Entity boss = spawnEntity(sl, sp, opt.get(), spot);
		if (boss == null) {
			BossSummonerItem.warn(sp, "message.tomyen.boss_summoner.no_space");
			return false;
		}

		sl.sendParticles(ParticleTypes.FLAME, spot.x, spot.y + 1.2, spot.z, 95, 1.8, 1.2, 1.8, 0.14);
		sl.sendParticles(ParticleTypes.LAVA, spot.x, spot.y + 1.0, spot.z, 35, 1.4, 0.8, 1.4, 0.15);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 1.5, spot.z, 45, 1.6, 1.2, 1.6, 0.06);
		sl.sendParticles(new DustParticleOptions(0xFF5A1F, 2.2f), spot.x, spot.y + 1.2, spot.z, 60, 1.5, 1.2, 1.5, 0.08);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.2f, 0.78f);
		sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.6f, 0.65f);

		announceNearby(sl, spot, Component.translatable("chat.tomyen.cinder_drake_effigy.summoned")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		return true;
	}

	// ==========================================================================================================
	// Shared Spawn & Environmental Helpers
	// ==========================================================================================================

	private static boolean isNightOrDark(ServerLevel sl, BlockPos pos) {
		return !sl.isBrightOutside() || sl.getBrightness(LightLayer.SKY, pos) < 8;
	}

	private static float yawToward(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
	}

	private static void announceNearby(ServerLevel sl, Vec3 origin, Component message) {
		double maxDistSq = ANNOUNCE_RADIUS * ANNOUNCE_RADIUS;
		for (ServerPlayer player : sl.players()) {
			if (player.distanceToSqr(origin) <= maxDistSq) {
				player.sendSystemMessage(message);
			}
		}
	}

	private static @Nullable Entity spawnEntity(ServerLevel sl, ServerPlayer sp, EntityType<?> type, Vec3 pos) {
		Entity entity = type.create(sl, EntitySpawnReason.EVENT);
		if (entity == null) {
			return null;
		}
		float yaw = yawToward(pos, sp.position());
		entity.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		if (entity instanceof LivingEntity living) {
			living.yBodyRot = yaw;
			living.yHeadRot = yaw;
		}
		for (int i = 0; i < 6 && !sl.noCollision(entity); i++) {
			entity.setPos(entity.getX(), entity.getY() + 0.5, entity.getZ());
		}
		if (entity instanceof Mob mob) {
			mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
			mob.setPersistenceRequired();
			mob.setTarget(sp);
		}
		sl.addFreshEntity(entity);
		return entity;
	}

	private static @Nullable Vec3 findGroundSpot(ServerLevel sl, ServerPlayer sp, double minDist, double maxDist) {
		RandomSource random = sl.getRandom();
		double lookYaw = Math.toRadians(sp.getYRot() + 90.0);
		for (int attempt = 0; attempt < 28; attempt++) {
			double angle = attempt < 10
					? lookYaw + (random.nextDouble() - 0.5) * (Math.PI * 0.75)
					: random.nextDouble() * Mth.TWO_PI;
			double dist = minDist + random.nextDouble() * (maxDist - minDist);
			int x = Mth.floor(sp.getX() + Math.cos(angle) * dist);
			int z = Mth.floor(sp.getZ() + Math.sin(angle) * dist);
			int baseY = Mth.floor(sp.getY());

			// Search near player's elevation first (works both underground and outdoors)
			for (int dy = 5; dy >= -6; dy--) {
				BlockPos feet = new BlockPos(x, baseY + dy, z);
				BlockPos below = feet.below();
				if (sl.getBlockState(below).isSolidRender()
						&& sl.getBlockState(feet).getCollisionShape(sl, feet).isEmpty()
						&& sl.getBlockState(feet.above()).getCollisionShape(sl, feet.above()).isEmpty()
						&& sl.getBlockState(feet.above(2)).getCollisionShape(sl, feet.above(2)).isEmpty()) {
					return new Vec3(x + 0.5, feet.getY(), z + 0.5);
				}
			}
			// Fallback to surface heightmap when outdoors
			if (sl.canSeeSky(sp.blockPosition().above())) {
				int topY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos feet = new BlockPos(x, topY, z);
				if (Math.abs(topY - baseY) <= 12 && sl.getBlockState(feet.below()).isSolidRender()) {
					return new Vec3(x + 0.5, topY, z + 0.5);
				}
			}
		}
		return null;
	}

	private static @Nullable Vec3 findHoverSpot(
			ServerLevel sl,
			ServerPlayer sp,
			double minDist,
			double maxDist,
			double minHover,
			double maxHover) {
		RandomSource random = sl.getRandom();
		double lookYaw = Math.toRadians(sp.getYRot() + 90.0);
		for (int attempt = 0; attempt < 28; attempt++) {
			double angle = attempt < 12
					? lookYaw + (random.nextDouble() - 0.5) * (Math.PI * 0.7)
					: random.nextDouble() * Mth.TWO_PI;
			double dist = minDist + random.nextDouble() * (maxDist - minDist);
			int x = Mth.floor(sp.getX() + Math.cos(angle) * dist);
			int z = Mth.floor(sp.getZ() + Math.sin(angle) * dist);
			double hover = minHover + random.nextDouble() * (maxHover - minHover);
			int groundY = sl.canSeeSky(new BlockPos(x, Mth.floor(sp.getY()) + 2, z))
					? sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)
					: Mth.floor(sp.getY());
			int y = Math.min(sl.getMaxY() - 4, Math.max(Mth.floor(sp.getY()) + 1, groundY) + Mth.floor(hover));
			BlockPos pos = new BlockPos(x, y, z);
			if (isClearCube(sl, pos)) {
				return new Vec3(x + 0.5, y + 0.5, z + 0.5);
			}
		}
		// Final fallback: directly ahead in open air if unobstructed
		Vec3 ahead = sp.getEyePosition().add(sp.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(minDist)).add(0.0, minHover, 0.0);
		BlockPos aheadPos = BlockPos.containing(ahead);
		if (isClearCube(sl, aheadPos)) {
			return ahead;
		}
		return null;
	}

	private static boolean isClearCube(ServerLevel sl, BlockPos center) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos probe = center.offset(dx, dy, dz);
					if (!sl.getBlockState(probe).getCollisionShape(sl, probe).isEmpty()) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private static @Nullable Vec3 findWaterSpot(ServerLevel sl, ServerPlayer sp) {
		// 1. Check if player is looking directly at water within 24 blocks
		Vec3 eye = sp.getEyePosition();
		Vec3 end = eye.add(sp.getLookAngle().scale(24.0));
		BlockHitResult hit = sl.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, sp));
		if (hit.getType() == HitResult.Type.BLOCK && sl.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
			Vec3 surface = bestWaterSurfaceNear(sl, hit.getBlockPos(), 3);
			if (surface != null) {
				return surface;
			}
		}
		// 2. Scan nearby water around the player (including if standing/swimming in water)
		return bestWaterSurfaceNear(sl, sp.blockPosition(), 14);
	}

	private static @Nullable Vec3 bestWaterSurfaceNear(ServerLevel sl, BlockPos origin, int radius) {
		BlockPos best = null;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int dx = -radius; dx <= radius; dx += 2) {
			for (int dz = -radius; dz <= radius; dz += 2) {
				if (dx * dx + dz * dz > radius * radius) {
					continue;
				}
				for (int dy = 4; dy >= -5; dy--) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (!sl.getFluidState(pos).is(FluidTags.WATER)) {
						continue;
					}
					// Must be a water surface (air above)
					if (!sl.getBlockState(pos.above()).getCollisionShape(sl, pos.above()).isEmpty()
							|| !sl.getFluidState(pos.above()).isEmpty()) {
						continue;
					}
					int depth = 1;
					while (depth < 4 && sl.getFluidState(pos.below(depth)).is(FluidTags.WATER)) {
						depth++;
					}
					int openNeighbors = 0;
					for (int nx = -1; nx <= 1; nx++) {
						for (int nz = -1; nz <= 1; nz++) {
							if (sl.getFluidState(pos.offset(nx, 0, nz)).is(FluidTags.WATER)) {
								openNeighbors++;
							}
						}
					}
					double dist = Math.sqrt(dx * dx + dz * dz);
					// Prefer deep, open water roughly 4-10 blocks away
					double score = depth * 3.0 + openNeighbors * 1.2 - Math.abs(dist - 6.0) * 0.5;
					if (score > bestScore) {
						bestScore = score;
						best = pos;
					}
					break;
				}
			}
		}
		if (best != null) {
			return new Vec3(best.getX() + 0.5, best.getY() + 1.0, best.getZ() + 0.5);
		}
		// Fine-grained fallback (step 1) for small 1-block pools/streams right beside the player
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				for (int dy = 2; dy >= -3; dy--) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (sl.getFluidState(pos).is(FluidTags.WATER)
							&& sl.getBlockState(pos.above()).getCollisionShape(sl, pos.above()).isEmpty()) {
						return new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
					}
				}
			}
		}
		return null;
	}

	private static boolean hasNearbyMeteoriteBlocks(ServerLevel sl, BlockPos center, int radius) {
		for (int dx = -radius; dx <= radius; dx += 2) {
			for (int dy = -8; dy <= 8; dy += 2) {
				for (int dz = -radius; dz <= radius; dz += 2) {
					BlockState state = sl.getBlockState(center.offset(dx, dy, dz));
					Block block = state.getBlock();
					if (block == Meteorites.METEORITE_STONE
							|| block == Meteorites.METEORIC_IRON_ORE
							|| block == Meteorites.STAR_CRYSTAL_BLOCK
							|| block == Meteorites.BUDDING_STAR_CRYSTAL
							|| block == Meteorites.STAR_CRYSTAL_CLUSTER
							|| block == Meteorites.STAR_LANTERN) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
