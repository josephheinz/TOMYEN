package com.jheinz.tomyen.datacenter;

import java.util.List;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.alien.Alien;
import com.jheinz.tomyen.alien.Ufo;
import com.jheinz.tomyen.blueprint.Blueprint;
import com.jheinz.tomyen.blueprint.Blueprints;
import com.jheinz.tomyen.datacenter.RolledStats.RarityTier;
import com.jheinz.tomyen.datacenter.RolledStats.StatType;
import com.jheinz.tomyen.drill.Drills;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.skullcrane.SkullcraneLeader;
import com.jheinz.tomyen.snowwarden.SnowWarden;
import com.jheinz.tomyen.tungsten.Tungsten;
import com.jheinz.tomyen.vampire.Vampire;
import com.jheinz.tomyen.voidsteel.Voidsteel;
import com.jheinz.tomyen.werewolf.Werewolf;

/**
 * End-to-end Encrypted Data Drive system:
 * <ul>
 *   <li>Dropped by modded bosses &amp; elites (Rogue Mainframe, Skullcrane Leader, Snow Warden, UFO, VC Investor,
 *       Alien, Vampire, Werewolf, plus vanilla bosses) and purchasable with Casino Chips at AI Kiosks.</li>
 *   <li>Decrypted at an active {@link ClusterTerminalBlock} using {@value #DECRYPT_COMPUTE_COST} compute cycles
 *       into Wynncraft-style {@link RolledStats} weapons, tools, armor, or rare tech gear (plus an occasional
 *       bonus unread Blueprint schematic!).</li>
 * </ul>
 */
public final class EncryptedDriveLoot {
	public static final int DECRYPT_COMPUTE_COST = 500;

	private static final List<StatType> WEAPON_STATS = List.of(
			StatType.ATTACK_DAMAGE, StatType.ATTACK_SPEED, StatType.MOVEMENT_SPEED, StatType.MAX_HEALTH, StatType.LUCK);
	private static final List<StatType> TOOL_STATS = List.of(
			StatType.MINING_SPEED, StatType.ATTACK_SPEED, StatType.MOVEMENT_SPEED, StatType.LUCK, StatType.MAX_HEALTH);
	private static final List<StatType> ARMOR_STATS = List.of(
			StatType.MAX_HEALTH, StatType.ARMOR, StatType.ARMOR_TOUGHNESS, StatType.MOVEMENT_SPEED, StatType.KNOCKBACK_RESIST, StatType.LUCK);

	private record GearCandidate(Item item, List<StatType> statPool) {
	}

	private EncryptedDriveLoot() {
	}

	public static void initialize() {
		ItemComponentTooltipProviderRegistry.addLast(ModComponents.ROLLED_STATS, RolledStats::tooltip);

		// Boss & Elite Encrypted Data Drive drop hook!
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity.level() instanceof ServerLevel level)) {
				return;
			}
			boolean playerKill = source.getEntity() instanceof Player || entity.getLastHurtByMob() instanceof Player;
			if (!playerKill) {
				return;
			}
			int count = rollBossDropCount(entity, level.getRandom());
			if (count > 0) {
				entity.spawnAtLocation(level, new ItemStack(DataCenters.ENCRYPTED_DATA_DRIVE, count));
			}
		});
	}

	private static int rollBossDropCount(LivingEntity entity, RandomSource random) {
		if (entity instanceof RogueMainframeEntity) {
			return 1 + (random.nextFloat() < 0.5f ? 1 : 0);
		}
		if (entity instanceof EnderDragon || entity instanceof WitherBoss) {
			return 1;
		}
		if (entity instanceof Warden) {
			return random.nextFloat() < 0.65f ? 1 : 0;
		}
		if (entity instanceof Ufo) {
			return random.nextFloat() < 0.50f ? 1 : 0;
		}
		if (entity instanceof SkullcraneLeader || entity instanceof SnowWarden) {
			return random.nextFloat() < 0.45f ? 1 : 0;
		}
		if (entity instanceof VcInvestorEntity) {
			return random.nextFloat() < 0.25f ? 1 : 0;
		}
		if (entity instanceof Alien || entity instanceof Vampire || entity instanceof Werewolf) {
			return random.nextFloat() < 0.20f ? 1 : 0;
		}
		return 0;
	}

	/**
	 * Decrypts one Encrypted Data Drive at the given Cluster Terminal, producing a Wynncraft-style rolled gear item
	 * (plus a 25% chance of an unread Blueprint schematic bonus!).
	 */
	public static void decryptAt(ServerLevel level, BlockPos pos, ServerPlayer player, ItemStack driveStack,
			ClusterTerminalBlockEntity terminal) {
		if (!terminal.stats().isOnline()) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.offline")
					.withStyle(ChatFormatting.RED));
			level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7f, 1.4f);
			return;
		}
		if (!terminal.consumeComputeForDecryption(DECRYPT_COMPUTE_COST)) {
			int stored = terminal.decryptComputeBuffer();
			int rate = terminal.stats().flops();
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.decrypt_need_compute",
					stored, DECRYPT_COMPUTE_COST, rate).withStyle(ChatFormatting.YELLOW));
			level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7f, 1.2f);
			return;
		}

		if (!player.hasInfiniteMaterials()) {
			driveStack.shrink(1);
		}

		RandomSource random = level.getRandom();
		RarityTier tier = rollRarity(terminal.stats().modelTier(), random);
		ItemStack reward = createRolledGear(tier, random);
		DataCenters.giveOrDrop(player, reward);

		// Bonus cross-system synergy: 25% chance to also extract an unknown Blueprint schematic!
		Blueprint bonusBlueprint = null;
		if (random.nextFloat() < 0.25f) {
			List<Blueprint> unknown = Blueprints.ALL.stream()
					.filter(bp -> !Blueprints.knows(player, bp.id()))
					.toList();
			if (!unknown.isEmpty()) {
				bonusBlueprint = unknown.get(random.nextInt(unknown.size()));
				DataCenters.giveOrDrop(player, Blueprints.stack(bonusBlueprint));
			}
		}

		// Cyan matrix particle burst & chime!
		double cx = pos.getX() + 0.5, cy = pos.getY() + 1.15, cz = pos.getZ() + 0.5;
		level.sendParticles(new DustParticleOptions(0x38E8FF, 1.2f), cx, cy, cz, 28, 0.4, 0.4, 0.4, 0.06);
		level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 16, 0.35, 0.35, 0.35, 0.08);
		level.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.2, cz, 20, 0.4, 0.4, 0.4, 0.5);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.25f);
		level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.65f, tier == RarityTier.MYTHIC ? 1.5f : 1.2f);

		player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.decrypted",
				Component.literal("[" + tier.label() + "]").withStyle(tier.color(), ChatFormatting.BOLD),
				reward.getHoverName()).withStyle(ChatFormatting.AQUA));
		if (bonusBlueprint != null) {
			player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.decrypted_blueprint",
					bonusBlueprint.result().getName(new ItemStack(bonusBlueprint.result()))).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
	}

	/** Higher AI Model Tiers in the Data Center subtly improve Rare/Epic/Mythic decryption odds! */
	private static RarityTier rollRarity(int aiTier, RandomSource random) {
		double r = random.nextDouble();
		double mythicChance = 0.08 + aiTier * 0.025; // 8% at T0 -> 20.5% at T5
		double epicChance = 0.22 + aiTier * 0.03;    // 22% at T0 -> 37% at T5
		double rareChance = 0.40;
		if (r < mythicChance) {
			return RarityTier.MYTHIC;
		}
		if (r < mythicChance + epicChance) {
			return RarityTier.EPIC;
		}
		if (r < mythicChance + epicChance + rareChance) {
			return RarityTier.RARE;
		}
		return RarityTier.COMMON;
	}

	public static ItemStack createRolledGear(RarityTier tier, RandomSource random) {
		List<GearCandidate> pool = switch (tier) {
			case COMMON -> List.of(
					new GearCandidate(Items.DIAMOND_SWORD, WEAPON_STATS),
					new GearCandidate(Items.DIAMOND_AXE, WEAPON_STATS),
					new GearCandidate(Items.DIAMOND_PICKAXE, TOOL_STATS),
					new GearCandidate(Drills.STEEL_DRILL, TOOL_STATS),
					new GearCandidate(Items.DIAMOND_HELMET, ARMOR_STATS),
					new GearCandidate(Items.DIAMOND_CHESTPLATE, ARMOR_STATS),
					new GearCandidate(Items.DIAMOND_LEGGINGS, ARMOR_STATS),
					new GearCandidate(Items.DIAMOND_BOOTS, ARMOR_STATS),
					new GearCandidate(DataCenters.SEVEN_HANDLED_SWORD, WEAPON_STATS));
			case RARE -> List.of(
					new GearCandidate(Items.NETHERITE_SWORD, WEAPON_STATS),
					new GearCandidate(Items.NETHERITE_PICKAXE, TOOL_STATS),
					new GearCandidate(Tungsten.TUNGSTEN_CARBIDE_DRILL, TOOL_STATS),
					new GearCandidate(Items.NETHERITE_HELMET, ARMOR_STATS),
					new GearCandidate(Items.NETHERITE_CHESTPLATE, ARMOR_STATS),
					new GearCandidate(Items.NETHERITE_LEGGINGS, ARMOR_STATS),
					new GearCandidate(Items.NETHERITE_BOOTS, ARMOR_STATS),
					new GearCandidate(DataCenters.DEEPFAKE_MASK, ARMOR_STATS));
			case EPIC -> List.of(
					new GearCandidate(Meteorites.STAR_STEEL_SWORD, WEAPON_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_AXE, WEAPON_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_PICKAXE, TOOL_STATS),
					new GearCandidate(Drills.STAR_DRILL, TOOL_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_HELMET, ARMOR_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_CHESTPLATE, ARMOR_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_LEGGINGS, ARMOR_STATS),
					new GearCandidate(Meteorites.STAR_STEEL_BOOTS, ARMOR_STATS),
					new GearCandidate(DataCenters.MAGNET_BLADE, WEAPON_STATS),
					new GearCandidate(DataCenters.AUTO_SMELT_DRILL, TOOL_STATS));
			case MYTHIC -> List.of(
					new GearCandidate(Voidsteel.SET.sword, WEAPON_STATS),
					new GearCandidate(Voidsteel.SET.axe, WEAPON_STATS),
					new GearCandidate(Voidsteel.SET.pickaxe, TOOL_STATS),
					new GearCandidate(Voidsteel.SET.helmet, ARMOR_STATS),
					new GearCandidate(Voidsteel.SET.chestplate, ARMOR_STATS),
					new GearCandidate(Voidsteel.SET.leggings, ARMOR_STATS),
					new GearCandidate(Voidsteel.SET.boots, ARMOR_STATS),
					new GearCandidate(DataCenters.MAGNET_BLADE, WEAPON_STATS),
					new GearCandidate(DataCenters.AUTO_SMELT_DRILL, TOOL_STATS),
					new GearCandidate(Drills.STAR_DRILL, TOOL_STATS));
		};
		GearCandidate chosen = pool.get(random.nextInt(pool.size()));
		ItemStack stack = new ItemStack(chosen.item());
		RolledStats stats = RolledStats.generate(tier, chosen.statPool(), random);
		return RolledStats.apply(stack, stats);
	}
}
