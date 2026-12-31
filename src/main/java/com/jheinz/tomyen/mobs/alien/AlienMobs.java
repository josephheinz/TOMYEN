package com.jheinz.tomyen.mobs.alien;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.alien.Ufo;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.meteorite.Meteorites;

/**
 * Backlog Mobs — 3 Alien &amp; Meteor Mobs:
 * <ul>
 *   <li>{@link GreyScout} ({@code tomyen:grey_scout}) — Tall retro-scifi Grey scout that blinks and zaps with a cyan Stun Wand.</li>
 *   <li>{@link CrystalMite} ({@code tomyen:crystal_mite}) — Meteorite basalt crab bursting with Star Crystals; pops out of mined meteorite stone and shatters on death.</li>
 *   <li>{@link ProbeDrone} ({@code tomyen:probe_drone}) — Floating chrome-and-obsidian scanner orb that locks an emerald beam onto players and summons a UFO if not escaped or destroyed.</li>
 * </ul>
 */
public final class AlienMobs {
	private static final int GREY_SCOUT_WEIGHT = 5;
	private static final int CRYSTAL_MITE_WEIGHT = 4;
	private static final int PROBE_DRONE_WEIGHT = 4;
	private static final int UFO_ESCORT_CHECK_INTERVAL = 80;

	/** Bounded set of landed UFO UUIDs that have already spawned their Grey Scout escort. */
	private static final Set<UUID> ESCORTED_UFOS = Collections.newSetFromMap(new LinkedHashMap<>(64, 0.75f, false) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> eldest) {
			return size() > 128;
		}
	});

	public static final EntityType<GreyScout> GREY_SCOUT = entity("grey_scout",
			EntityType.Builder.of(GreyScout::new, MobCategory.MONSTER)
					.sized(0.6f, 2.25f)
					.eyeHeight(1.95f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<CrystalMite> CRYSTAL_MITE = entity("crystal_mite",
			EntityType.Builder.of(CrystalMite::new, MobCategory.MONSTER)
					.sized(0.75f, 0.55f)
					.eyeHeight(0.32f)
					.clientTrackingRange(10)
					.notInPeaceful());

	public static final EntityType<ProbeDrone> PROBE_DRONE = entity("probe_drone",
			EntityType.Builder.of(ProbeDrone::new, MobCategory.MONSTER)
					.sized(0.85f, 0.9f)
					.eyeHeight(0.45f)
					.clientTrackingRange(12)
					.notInPeaceful());

	public static final EntityType<StunBoltProjectile> STUN_BOLT = entity("stun_bolt",
			EntityType.Builder.<StunBoltProjectile>of(StunBoltProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.35f, 0.35f)
					.clientTrackingRange(8)
					.updateInterval(1));

	public static final Item ALIEN_STUN_WAND = item("alien_stun_wand", AlienStunWandItem::new,
			new Item.Properties().stacksTo(1).durability(96).rarity(Rarity.RARE));

	public static final Item GREY_SCOUT_SPAWN_EGG = item("grey_scout_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(GREY_SCOUT));
	public static final Item CRYSTAL_MITE_SPAWN_EGG = item("crystal_mite_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(CRYSTAL_MITE));
	public static final Item PROBE_DRONE_SPAWN_EGG = item("probe_drone_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(PROBE_DRONE));

	private AlienMobs() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(GREY_SCOUT, GreyScout.createAttributes());
		FabricDefaultAttributeRegistry.register(CRYSTAL_MITE, CrystalMite.createAttributes());
		FabricDefaultAttributeRegistry.register(PROBE_DRONE, ProbeDrone.createAttributes());

		SpawnPlacements.register(GREY_SCOUT, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				GreyScout::checkGreyScoutSpawnRules);
		SpawnPlacements.register(CRYSTAL_MITE, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				CrystalMite::checkCrystalMiteSpawnRules);
		SpawnPlacements.register(PROBE_DRONE, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				ProbeDrone::checkProbeDroneSpawnRules);

		// Grey Scout: rare night spawns in open biomes
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.DESERT,
						Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA,
						Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS,
						Biomes.STONY_PEAKS),
				MobCategory.MONSTER, GREY_SCOUT, GREY_SCOUT_WEIGHT, 1, 2);

		// Crystal Mite: meteorite crash sites & rare rocky/open biomes
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.PLAINS, Biomes.DESERT, Biomes.SAVANNA,
						Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.STONY_PEAKS,
						Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS),
				MobCategory.MONSTER, CRYSTAL_MITE, CRYSTAL_MITE_WEIGHT, 1, 2);

		// Probe Drone: rare night aerial spawns in open overworld biomes
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(
						Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.DESERT,
						Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.BADLANDS,
						Biomes.STONY_PEAKS, Biomes.MEADOW, Biomes.WINDSWEPT_HILLS),
				MobCategory.MONSTER, PROBE_DRONE, PROBE_DRONE_WEIGHT, 1, 1);

		// Crystal Mite pops straight out when a player mines meteorite stone / meteoric iron / star crystal blocks
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (!(level instanceof ServerLevel serverLevel) || serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
				return;
			}
			if (player.isCreative() || player.isSpectator()) {
				return;
			}
			if (!isMeteoriteHostBlock(state)) {
				return;
			}
			float chance = state.is(Meteorites.METEORIC_IRON_ORE) ? 0.16f : 0.12f;
			if (serverLevel.getRandom().nextFloat() < chance) {
				spawnMiteFromBlock(serverLevel, pos, player);
			}
		});

		// Grey Scouts also spawn as escorts whenever a UFO lands!
		ServerTickEvents.END_LEVEL_TICK.register(AlienMobs::tickLandedUfoEscorts);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Aliens.ALIEN_SPAWN_EGG, GREY_SCOUT_SPAWN_EGG, CRYSTAL_MITE_SPAWN_EGG,
						PROBE_DRONE_SPAWN_EGG));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
				.register(output -> output.insertAfter(EnergyWeapons.RAY_GUN, ALIEN_STUN_WAND));
	}

	private static boolean isMeteoriteHostBlock(BlockState state) {
		return state.is(Meteorites.METEORITE_STONE)
				|| state.is(Meteorites.METEORIC_IRON_ORE)
				|| state.is(Meteorites.STAR_CRYSTAL_BLOCK)
				|| state.is(Meteorites.BUDDING_STAR_CRYSTAL);
	}

	private static void spawnMiteFromBlock(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
		CrystalMite mite = CRYSTAL_MITE.create(level, EntitySpawnReason.TRIGGERED);
		if (mite == null) {
			return;
		}
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 0.15;
		double cz = pos.getZ() + 0.5;
		mite.snapTo(cx, cy, cz, level.getRandom().nextFloat() * 360.0f, 0.0f);
		mite.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
		Vec3 toward = player.position().subtract(cx, cy, cz);
		Vec3 horiz = new Vec3(toward.x, 0.0, toward.z);
		if (horiz.lengthSqr() > 1.0E-4) {
			horiz = horiz.normalize().scale(0.28);
		}
		mite.setDeltaMovement(horiz.x, 0.32, horiz.z);
		mite.setTarget(player);
		level.addFreshEntity(mite);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Meteorites.STAR_CRYSTAL_BLOCK.defaultBlockState()),
				cx, cy + 0.3, cz, 16, 0.25, 0.25, 0.25, 0.12);
		level.sendParticles(new DustParticleOptions(0xC864FF, 1.15f), cx, cy + 0.35, cz, 18, 0.3, 0.25, 0.3, 0.05);
		level.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.2f, 1.15f);
	}

	private static void tickLandedUfoEscorts(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL
				|| level.getGameTime() % UFO_ESCORT_CHECK_INTERVAL != 0) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			AABB search = player.getBoundingBox().inflate(96.0);
			for (Ufo ufo : level.getEntitiesOfClass(Ufo.class, search, u -> u.isAlive() && u.isLanded())) {
				if (!ESCORTED_UFOS.add(ufo.getUUID())) {
					continue;
				}
				int existing = level.getEntitiesOfClass(GreyScout.class, ufo.getBoundingBox().inflate(32.0), GreyScout::isAlive).size();
				int count = Math.max(0, (1 + level.getRandom().nextInt(2)) - existing);
				Vec3 foot = ufo.rampFoot();
				for (int i = 0; i < count; i++) {
					GreyScout scout = GREY_SCOUT.create(level, EntitySpawnReason.MOB_SUMMONED);
					if (scout == null) {
						continue;
					}
					double angle = level.getRandom().nextDouble() * Mth.TWO_PI;
					double dist = 2.0 + level.getRandom().nextDouble() * 3.0;
					double sx = foot.x + Math.cos(angle) * dist;
					double sz = foot.z + Math.sin(angle) * dist;
					int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(sx), Mth.floor(sz));
					scout.snapTo(sx, sy, sz, level.getRandom().nextFloat() * 360.0f, 0.0f);
					scout.finalizeSpawn(level, level.getCurrentDifficultyAt(scout.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
					level.addFreshEntity(scout);
					level.sendParticles(ParticleTypes.PORTAL, sx, sy + 1.0, sz, 18, 0.35, 0.7, 0.35, 0.15);
					level.playSound(null, sx, sy, sz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.8f, 1.35f);
				}
			}
		}
	}
}
