package com.jheinz.tomyen.datacenter;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.GunStats;
import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.ModDamageTypes;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.boss.crimson.CrimsonSovereign;
import com.jheinz.tomyen.boss.drake.AncientCinderDrake;
import com.jheinz.tomyen.boss.scrap.ScrapKing;
import com.jheinz.tomyen.boss.slag.SlagColossus;
import com.jheinz.tomyen.boss.starbound.StarboundCore;
import com.jheinz.tomyen.datacenter.GearReforge.ReforgeType;
import com.jheinz.tomyen.equipment.EquipmentSlots;
import com.jheinz.tomyen.wyvern.ElementalWyvern;

/**
 * Runtime combat, firearm, mining, accessory-slot, and boss-drop hooks for the Compute Reforging system.
 */
public final class ReforgeEffects {
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private static final Identifier ACC_DMG_PCT = MyMod.id("reforge_acc.dmg_pct");
	private static final Identifier ACC_DMG_FLAT = MyMod.id("reforge_acc.dmg_flat");
	private static final Identifier ACC_ATK_SPD = MyMod.id("reforge_acc.atk_spd");
	private static final Identifier ACC_HP = MyMod.id("reforge_acc.hp");
	private static final Identifier ACC_ARMOR = MyMod.id("reforge_acc.armor");
	private static final Identifier ACC_TOUGH = MyMod.id("reforge_acc.tough");
	private static final Identifier ACC_MOVE = MyMod.id("reforge_acc.move");
	private static final Identifier ACC_LUCK = MyMod.id("reforge_acc.luck");

	private static final Map<LivingEntity, Long> LAST_WITHERED_HEAL = new WeakHashMap<>();

	private ReforgeEffects() {
	}

	public static void initialize() {
		ItemComponentTooltipProviderRegistry.addLast(ModComponents.REFORGE, GearReforge::tooltip);

		ServerTickEvents.END_SERVER_TICK.register(ReforgeEffects::tickAccessories);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(ReforgeEffects::afterDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(ReforgeEffects::onBossDeath);
		PlayerBlockBreakEvents.AFTER.register(ReforgeEffects::afterBlockBreak);
	}

	/** Applies firearm reforge recoil & spread/bloom reductions onto {@link GunStats}. */
	public static GunStats applyGunStats(ItemStack gun, GunStats stats) {
		GearReforge r = GearReforge.of(gun);
		if (r == null) {
			return stats;
		}
		double recRed = r.recoilReductionPct();
		double sprRed = r.spreadReductionPct();
		if (recRed <= 0.0 && sprRed <= 0.0) {
			return stats;
		}
		float recMult = (float) Math.max(0.30, 1.0 - recRed);
		float sprMult = (float) Math.max(0.30, 1.0 - sprRed);
		return stats.withRecoil(stats.recoilDegrees() * recMult)
				.withSpread(stats.spreadDegrees() * sprMult, stats.bloomPerShot() * sprMult);
	}

	/** Reload duration multiplier from a held firearm's reforge (lower = faster reload). */
	public static float reloadFactor(LivingEntity holder) {
		GearReforge r = GearReforge.of(holder.getMainHandItem());
		if (r == null) {
			return 1.0f;
		}
		double speed = r.reloadSpeedPct();
		if (r.type() == ReforgeType.QUANTUM) {
			speed = Math.max(speed, 0.20);
		}
		return (float) Math.max(0.45, 1.0 - speed);
	}

	/**
	 * Outgoing damage multiplier from held firearm/melee reforges, equipped Ancient/Shaded/Fabled/Quantum
	 * armor & accessory passives! Called from {@link com.jheinz.tomyen.mixin.LivingEntityInfusionMixin}.
	 */
	public static float outgoingDamage(LivingEntity victim, DamageSource source, float damage) {
		if (damage <= 0.0f || !(source.getEntity() instanceof LivingEntity attacker)) {
			return damage;
		}
		if (!(victim.level() instanceof ServerLevel level)) {
			return damage;
		}
		ItemStack weapon = attacker.getMainHandItem();
		GearReforge wRef = GearReforge.of(weapon);
		double mult = 1.0;
		boolean isGunHit = ModDamageTypes.isBullet(source) || weapon.getItem() instanceof GunItem;

		// 1. Held firearm Bullet Damage %
		if (wRef != null && isGunHit && wRef.bulletDamagePct() > 0.0) {
			mult += wRef.bulletDamagePct();
		}

		// 2. Collect passive crit-spike & Ancient AI-Tier scaling across weapon, armor, and accessories
		double critBonus = 0.0;
		boolean fabledRoll = false;
		int ancientPieces = 0;

		if (wRef != null) {
			if (wRef.type() == ReforgeType.FABLED) {
				fabledRoll = true;
			} else {
				critBonus += wRef.critSpikePct();
			}
		}
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			GearReforge ar = GearReforge.of(attacker.getItemBySlot(slot));
			if (ar == null) continue;
			if (ar.type() == ReforgeType.ANCIENT) {
				ancientPieces++;
			}
			critBonus += ar.critSpikePct();
		}
		if (attacker instanceof Player player) {
			for (ItemStack acc : EquipmentSlots.copyOf(player)) {
				GearReforge ar = GearReforge.of(acc);
				if (ar == null) continue;
				critBonus += ar.critSpikePct();
			}
		}

		// Ancient armor bonus: +4% outgoing damage per piece per world highest AI Model Tier (up to +20%/piece!)
		if (ancientPieces > 0) {
			int aiTier = TechTreeState.get(level).highestAiTier();
			if (aiTier > 0) {
				mult += ancientPieces * aiTier * 0.04;
			}
		}

		// Fabled random +15%..+35% crit spike!
		if (fabledRoll) {
			double spike = 0.15 + level.getRandom().nextDouble() * 0.20;
			mult += spike;
			if (spike >= 0.28) {
				level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6,
						victim.getZ(), 6, 0.25, 0.25, 0.25, 0.12);
			}
		}

		// Other Crit Spike reforges (Spicy, Deadeye, Shaded, Quantum, Hurtful, etc.) — 35% trigger chance!
		if (critBonus > 0.0 && level.getRandom().nextFloat() < 0.35f) {
			mult += Math.min(0.85, critBonus);
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6,
					victim.getZ(), 5, 0.2, 0.2, 0.2, 0.08);
		}

		return (float) (damage * mult);
	}

	/** Withered stone passive: inflicts Wither II + steals +1.5 HP on melee hits (15-tick cooldown). */
	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float taken, boolean blocked) {
		if (blocked || taken <= 0.0f || !(source.getEntity() instanceof LivingEntity attacker)) {
			return;
		}
		GearReforge wRef = GearReforge.of(attacker.getMainHandItem());
		if (wRef == null || wRef.type() != ReforgeType.WITHERED) {
			return;
		}
		victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
		long now = attacker.level().getGameTime();
		Long last = LAST_WITHERED_HEAL.get(attacker);
		if (last == null || now - last >= 15L) {
			LAST_WITHERED_HEAL.put(attacker, now);
			attacker.heal(1.5f);
		}
	}

	/** Auspicious stone passive: 20% chance for bonus ore drops when mining ores! */
	private static void afterBlockBreak(net.minecraft.world.level.Level level, Player player, BlockPos pos,
			BlockState state, BlockEntity blockEntity) {
		if (!(level instanceof ServerLevel serverLevel) || player.hasInfiniteMaterials()) {
			return;
		}
		if (!state.is(ConventionalBlockTags.ORES)) {
			return;
		}
		ItemStack tool = player.getMainHandItem();
		GearReforge r = GearReforge.of(tool);
		if (r == null || r.type() != ReforgeType.AUSPICIOUS) {
			return;
		}
		if (serverLevel.getRandom().nextFloat() < 0.20f) {
			List<ItemStack> drops = Block.getDrops(state, serverLevel, pos, blockEntity, player, tool);
			for (ItemStack drop : drops) {
				if (!drop.isEmpty()) {
					Block.popResource(serverLevel, pos, drop.copy());
				}
			}
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					6, 0.25, 0.25, 0.25, 0.05);
		}
	}

	/** Syncs equipped Accessory reforges (from the 4 Equipment slots) onto each player's attributes every 10 ticks. */
	private static void tickAccessories(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			double dmgPct = 0.0, dmgFlat = 0.0, atkSpd = 0.0, hp = 0.0, armor = 0.0, tough = 0.0, move = 0.0, luck = 0.0;
			for (ItemStack acc : EquipmentSlots.copyOf(player)) {
				GearReforge r = GearReforge.of(acc);
				if (r == null) continue;
				dmgPct += r.attackDamagePct();
				dmgFlat += r.attackDamageFlat();
				atkSpd += r.attackSpeedPct();
				hp += r.maxHealthFlat();
				armor += r.armorFlat();
				tough += r.toughnessFlat();
				move += r.moveSpeedPct();
				luck += r.luckFlat();
			}
			syncAttr(player, Attributes.ATTACK_DAMAGE, ACC_DMG_PCT, dmgPct, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			syncAttr(player, Attributes.ATTACK_DAMAGE, ACC_DMG_FLAT, dmgFlat, AttributeModifier.Operation.ADD_VALUE);
			syncAttr(player, Attributes.ATTACK_SPEED, ACC_ATK_SPD, atkSpd, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			syncAttr(player, Attributes.MAX_HEALTH, ACC_HP, hp, AttributeModifier.Operation.ADD_VALUE);
			syncAttr(player, Attributes.ARMOR, ACC_ARMOR, armor, AttributeModifier.Operation.ADD_VALUE);
			syncAttr(player, Attributes.ARMOR_TOUGHNESS, ACC_TOUGH, tough, AttributeModifier.Operation.ADD_VALUE);
			syncAttr(player, Attributes.MOVEMENT_SPEED, ACC_MOVE, move, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			syncAttr(player, Attributes.LUCK, ACC_LUCK, luck, AttributeModifier.Operation.ADD_VALUE);
		}
	}

	private static void syncAttr(ServerPlayer player, Holder<Attribute> attr, Identifier id, double value,
			AttributeModifier.Operation op) {
		AttributeInstance inst = player.getAttribute(attr);
		if (inst == null) return;
		AttributeModifier existing = inst.getModifier(id);
		if (value <= 0.0) {
			if (existing != null) inst.removeModifier(id);
			return;
		}
		if (existing != null && Math.abs(existing.amount() - value) < 1.0e-4) {
			return;
		}
		inst.removeModifier(id);
		inst.addTransientModifier(new AttributeModifier(id, value, op));
	}

	/** Boss & elite drops for the 8 Reforge Stones (all stones also have crafting recipes!). */
	private static void onBossDeath(LivingEntity entity, DamageSource source) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		boolean playerKill = source.getEntity() instanceof Player || entity.getLastHurtByMob() instanceof Player;
		if (!playerKill) {
			return;
		}
		Item drop = null;
		var rng = level.getRandom();
		if (entity instanceof AncientCinderDrake) {
			drop = DataCenters.FABLED_DRAGON_CLAW;
		} else if (entity instanceof ElementalWyvern && rng.nextFloat() < 0.35f) {
			drop = DataCenters.FABLED_DRAGON_CLAW;
		} else if (entity instanceof RogueMainframeEntity) {
			drop = rng.nextFloat() < 0.35f ? DataCenters.QUANTUM_APEX_MATRIX : DataCenters.ANCIENT_SINGULARITY_CORE;
		} else if (entity instanceof WitherBoss || entity instanceof CrimsonSovereign) {
			drop = DataCenters.WITHERED_SOUL_RELIC;
		} else if (entity instanceof StarboundCore) {
			drop = DataCenters.AUSPICIOUS_STAR_GEODE;
		} else if (entity instanceof SlagColossus || entity instanceof ScrapKing) {
			drop = DataCenters.GIANTS_TITANIUM_PLATE;
		} else if (entity instanceof EnderDragon) {
			drop = DataCenters.SHADED_VOID_PRISM;
		} else if ((entity instanceof Enderman || entity instanceof Phantom) && rng.nextFloat() < 0.04f) {
			drop = DataCenters.SHADED_VOID_PRISM;
		}
		if (drop != null) {
			entity.spawnAtLocation(level, new ItemStack(drop, 1));
			level.playSound(null, entity.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.9f, 1.3f);
		}
	}
}
