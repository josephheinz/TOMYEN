package com.jheinz.tomyen.equipment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.ModEffects;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fishing.mixin.FishingHookAccessor;
import com.jheinz.tomyen.soul.Souls;
import com.jheinz.tomyen.voidsteel.Voidsteel;

/**
 * Runtime passive and active gameplay effects for all 26 wearable accessories (including the 4 Tinker Combos).
 */
public final class EquipmentEffects {
	// --- Attribute modifier IDs --------------------------------------------------------------------------------
	private static final Identifier MOD_BLOODMOON_SPEED = MyMod.id("equip_bloodmoon_night_speed");
	private static final Identifier MOD_OVERCLOCK_ATK_SPEED = MyMod.id("equip_overclock_attack_speed");
	private static final Identifier MOD_TIDECALLER_LUCK = MyMod.id("equip_tidecaller_luck");
	private static final Identifier MOD_CURSED_BRASS_LUCK = MyMod.id("equip_cursed_brass_luck");
	private static final Identifier MOD_HIGH_ROLLER_LUCK = MyMod.id("equip_high_roller_luck");
	private static final Identifier MOD_MINER_VEIN_SPEED = MyMod.id("equip_miner_vein_speed");
	private static final Identifier MOD_STARLIGHT_GRAVITY = MyMod.id("equip_starlight_gravity");
	private static final Identifier MOD_STARLIGHT_JUMP = MyMod.id("equip_starlight_jump");
	private static final Identifier MOD_STARLIGHT_SAFE_FALL = MyMod.id("equip_starlight_safe_fall");
	private static final Identifier MOD_ANGLER_LUCK = MyMod.id("equip_angler_luck");
	private static final Identifier MOD_BUNKER_ARMOR = MyMod.id("equip_bunker_armor");
	private static final Identifier MOD_BUNKER_TOUGHNESS = MyMod.id("equip_bunker_toughness");
	private static final Identifier MOD_BUNKER_KNOCKBACK = MyMod.id("equip_bunker_knockback");
	private static final Identifier MOD_BANDOLIER_ATK_SPEED = MyMod.id("equip_bandolier_attack_speed");
	private static final Identifier MOD_TOOLBELT_MINING = MyMod.id("equip_toolbelt_mining_speed");
	private static final Identifier MOD_SMUGGLER_SPEED = MyMod.id("equip_smuggler_speed");

	// --- Per-player runtime state ------------------------------------------------------------------------------
	private static final Map<UUID, Integer> NEXT_STATIC_COIL = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_PHASE_BLINK = new HashMap<>();
	private static final Set<UUID> USED_DOUBLE_JUMP = new HashSet<>();
	private static final Map<UUID, Integer> LAST_VILLAGER_TRADES = new HashMap<>();
	/** Tracks beneficial effects already extended by Apothecary Vial-Chain so we never extend the same buff twice. */
	private static final Map<UUID, Map<Holder<MobEffect>, Integer>> EXTENDED_BUFFS = new HashMap<>();
	/** Re-entrancy guard for bonus damage calls from AFTER_DAMAGE. */
	private static final ThreadLocal<Boolean> IN_BONUS_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private static final double[] BLINK_STEP_UPS = {0.0, 0.6, 1.1};

	private EquipmentEffects() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(EquipmentEffects::tick);

		// Hazard Belt: block Poison & Radiation Sickness from taking hold.
		ServerMobEffectEvents.ALLOW_ADD.register((effect, entity, context) -> {
			if (entity instanceof Player player && EquipmentSlots.hasHazardBelt(player)) {
				if (effect.is(MobEffects.POISON) || effect.is(ModEffects.RADIATION_SICKNESS)) {
					return false;
				}
			}
			return true;
		});

		// Forgeheart fire resist & Smuggler Sash dodge chance.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(EquipmentEffects::allowDamage);

		// Active combat triggers: Forgeheart melee fire, Bloodmoon lifesteal, Cursed Brass undead bonus,
		// Static Coil chain lightning, Bounty Hunter boss dmg, Starlight crit aura, Glass-Jaw risk/reward,
		// Tactical Bandolier projectile/gun bonus.
		ServerLivingEntityEvents.AFTER_DAMAGE.register(EquipmentEffects::afterDamage);

		// Kill rewards: Cursed Brass bonus XP, High Roller emerald & jackpot drops, Tax Collector emeralds.
		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register(EquipmentEffects::afterKill);

		// Mining rewards: Miner Vein Ring ore bonus XP, Grease-Monkey Toolbelt durability preservation.
		PlayerBlockBreakEvents.AFTER.register(EquipmentEffects::afterBlockBreak);

		ServerPlayerEvents.LEAVE.register(player -> clearPlayerState(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			NEXT_STATIC_COIL.clear();
			NEXT_PHASE_BLINK.clear();
			USED_DOUBLE_JUMP.clear();
			LAST_VILLAGER_TRADES.clear();
			EXTENDED_BUFFS.clear();
		});
	}

	private static void clearPlayerState(UUID id) {
		NEXT_STATIC_COIL.remove(id);
		NEXT_PHASE_BLINK.remove(id);
		USED_DOUBLE_JUMP.remove(id);
		LAST_VILLAGER_TRADES.remove(id);
		EXTENDED_BUFFS.remove(id);
	}

	// --- Server Tick -------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int tick = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			tickFast(player, tick);
			if (tick % 10 == 0) {
				tickAttributesAndAuras(player);
			}
		}
	}

	/** Per-tick responsive mechanics: magnet pull, cooldown acceleration, double-jump reset, slow-fall, fishing speed. */
	private static void tickFast(ServerPlayer player, int tick) {
		if (player.onGround() || player.isInWater() || player.onClimbable()) {
			USED_DOUBLE_JUMP.remove(player.getUUID());
		}

		// Magnet Belt / Scavenger's Combat Rig: smoothly pulls nearby items & XP orbs unless sneaking.
		if (EquipmentSlots.hasMagnet(player) && !player.isShiftKeyDown()) {
			boolean rig = EquipmentSlots.has(player, Equipment.SCAVENGERS_COMBAT_RIG);
			double range = rig ? 10.0 : 8.0;
			double pull = rig ? 0.16 : 0.12;
			Vec3 target = player.position().add(0.0, 0.7, 0.0);
			AABB box = player.getBoundingBox().inflate(range);
			for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, box,
					e -> e.isAlive() && !e.hasPickUpDelay())) {
				pullEntityToward(item, target, pull);
			}
			for (ExperienceOrb orb : player.level().getEntitiesOfClass(ExperienceOrb.class, box, Entity::isAlive)) {
				pullEntityToward(orb, target, pull * 1.15);
			}
		}

		// Fae-Wing Cape / Riftwalker Mantle: gentle slow-falling while airborne unless sneaking to descend fast.
		if (EquipmentSlots.hasFaeCape(player) && !player.onGround() && !player.isInWater()
				&& !player.isShiftKeyDown() && player.getDeltaMovement().y < -0.15) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, true, false, false));
			player.resetFallDistance();
		}

		// Overclocked Core-Locket (+33% cooldown speed) & Tactical Bandolier (+25% gun cooldown speed).
		if (EquipmentSlots.hasOverclocked(player) && tick % 3 == 0) {
			player.getCooldowns().tick();
		} else if (EquipmentSlots.hasBandolier(player) && tick % 4 == 0
				&& player.getMainHandItem().getItem() instanceof GunItem) {
			player.getCooldowns().tick();
		}

		// Angler Lucky Band: +50% fishing bite speed on both vanilla and TOMYEN rods.
		if (EquipmentSlots.hasAnglerLucky(player) && tick % 2 == 0 && player.fishing != null) {
			FishingHookAccessor hook = (FishingHookAccessor) player.fishing;
			int untilHooked = hook.tomyen$getTimeUntilHooked();
			if (untilHooked > 2) {
				hook.tomyen$setTimeUntilHooked(untilHooked - 1);
			}
		}

		// Apothecary Vial-Chain / Sanguine Reliquary: extend newly gained beneficial teas & potions by +50% duration.
		if (tick % 5 == 0 && EquipmentSlots.hasApothecary(player)) {
			extendBeneficialEffects(player);
		}
	}

	private static void pullEntityToward(Entity entity, Vec3 target, double strength) {
		Vec3 delta = target.subtract(entity.position());
		double distSq = delta.lengthSqr();
		if (distSq < 0.04) {
			return;
		}
		Vec3 dir = delta.normalize();
		Vec3 next = entity.getDeltaMovement().scale(0.82).add(dir.scale(strength));
		if (next.lengthSqr() > 0.64) {
			next = next.normalize().scale(0.8);
		}
		entity.setDeltaMovement(next);
		entity.needsSync = true;
	}

	private static void extendBeneficialEffects(ServerPlayer player) {
		Map<Holder<MobEffect>, Integer> seen = EXTENDED_BUFFS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		Set<Holder<MobEffect>> activeKeys = new HashSet<>();
		List<MobEffectInstance> snapshot = List.copyOf(player.getActiveEffects());
		for (MobEffectInstance inst : snapshot) {
			Holder<MobEffect> holder = inst.getEffect();
			activeKeys.add(holder);
			if (inst.isAmbient() || inst.isInfiniteDuration() || inst.getDuration() < 160) {
				continue;
			}
			if (holder.value().getCategory() != MobEffectCategory.BENEFICIAL) {
				continue;
			}
			int prev = seen.getOrDefault(holder, 0);
			// Freshly applied or refreshed effect (duration jumped up): extend by +50% and give a brief regen kick!
			if (inst.getDuration() > prev + 40) {
				int extended = (int) Math.min(20 * 60 * 20, inst.getDuration() * 1.5);
				int amp = inst.getAmplifier();
				// Herbalism & tea effects get an extra tier kick when possible (capped at amp 1 so balance stays tight).
				Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(holder.value());
				if (effectId != null && MyMod.MOD_ID.equals(effectId.getNamespace()) && amp < 1) {
					amp = 1;
				}
				seen.put(holder, extended);
				player.addEffect(new MobEffectInstance(holder, extended, amp, inst.isAmbient(), inst.isVisible(), inst.showIcon()));
			} else {
				seen.put(holder, inst.getDuration());
			}
		}
		seen.keySet().retainAll(activeKeys);
	}

	/** Twice-a-second attribute syncing, passive buffs, poison/radiation clearing, and villager trade rebates. */
	private static void tickAttributesAndAuras(ServerPlayer player) {
		boolean night = player.level().isDarkOutside();

		// Forgeheart Pendant: Fire Resistance + extinguish lingering flames.
		if (EquipmentSlots.hasForgeheart(player)) {
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 35, 0, true, false, false));
			if (player.getRemainingFireTicks() > 0) {
				player.clearFire();
			}
		}

		// Bloodmoon Fang / Sanguine Reliquary: +15% night movement speed.
		syncModifier(player, Attributes.MOVEMENT_SPEED, MOD_BLOODMOON_SPEED,
				EquipmentSlots.hasBloodmoon(player) && night, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Overclocked Core-Locket: +18% attack speed.
		syncModifier(player, Attributes.ATTACK_SPEED, MOD_OVERCLOCK_ATK_SPEED,
				EquipmentSlots.hasOverclocked(player), 0.18, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Tidecaller Pearl: Water Breathing + Dolphin's Grace in water + +2.0 Luck.
		boolean tidecaller = EquipmentSlots.hasTidecaller(player);
		syncModifier(player, Attributes.LUCK, MOD_TIDECALLER_LUCK, tidecaller, 2.0, AttributeModifier.Operation.ADD_VALUE);
		if (tidecaller && (player.isInWater() || player.isUnderWater())) {
			player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40, 0, true, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 40, 0, true, false, false));
		}

		// Cursed Brass Medallion / Sanguine Reliquary: +2.0 Luck (+2.5 for Reliquary).
		boolean cursedBrass = EquipmentSlots.hasCursedBrass(player);
		boolean reliquary = EquipmentSlots.has(player, Equipment.SANGUINE_RELIQUARY);
		syncModifier(player, Attributes.LUCK, MOD_CURSED_BRASS_LUCK, cursedBrass, reliquary ? 2.5 : 2.0,
				AttributeModifier.Operation.ADD_VALUE);

		// High Roller Signet / Jackpot Prospector Ring: +1.5 Luck (+2.0 for Jackpot).
		boolean highRoller = EquipmentSlots.hasHighRoller(player);
		boolean jackpot = EquipmentSlots.has(player, Equipment.JACKPOT_PROSPECTOR_RING);
		syncModifier(player, Attributes.LUCK, MOD_HIGH_ROLLER_LUCK, highRoller, jackpot ? 2.0 : 1.5,
				AttributeModifier.Operation.ADD_VALUE);

		// Miner Vein Ring / Jackpot Prospector Ring: +20% mining speed (+25% for Jackpot).
		boolean minerVein = EquipmentSlots.hasMinerVein(player);
		syncModifier(player, Attributes.BLOCK_BREAK_SPEED, MOD_MINER_VEIN_SPEED, minerVein, jackpot ? 0.25 : 0.20,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Starlight Signet / Riftwalker Mantle: Low gravity + Jump Boost + Safe fall + subtle starlight glow.
		boolean starlight = EquipmentSlots.hasStarlight(player);
		boolean starSignet = EquipmentSlots.has(player, Equipment.STARLIGHT_SIGNET);
		syncModifier(player, Attributes.GRAVITY, MOD_STARLIGHT_GRAVITY, starlight, starSignet ? -0.30 : -0.20,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		syncModifier(player, Attributes.JUMP_STRENGTH, MOD_STARLIGHT_JUMP, starlight, 0.15,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		syncModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_STARLIGHT_SAFE_FALL, starlight, 4.0,
				AttributeModifier.Operation.ADD_VALUE);
		if (starlight && !player.isInvisible() && player.level().getRandom().nextFloat() < 0.35f) {
			player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.5), player.getZ(),
					1, 0.35, 0.4, 0.35, 0.01);
		}

		// Angler Lucky Band: +2.0 Luck.
		syncModifier(player, Attributes.LUCK, MOD_ANGLER_LUCK, EquipmentSlots.hasAnglerLucky(player), 2.0,
				AttributeModifier.Operation.ADD_VALUE);

		// Bunker Ring: +4 Armor, +2 Toughness, +40% Knockback Resistance.
		boolean bunker = EquipmentSlots.hasBunker(player);
		syncModifier(player, Attributes.ARMOR, MOD_BUNKER_ARMOR, bunker, 4.0, AttributeModifier.Operation.ADD_VALUE);
		syncModifier(player, Attributes.ARMOR_TOUGHNESS, MOD_BUNKER_TOUGHNESS, bunker, 2.0, AttributeModifier.Operation.ADD_VALUE);
		syncModifier(player, Attributes.KNOCKBACK_RESISTANCE, MOD_BUNKER_KNOCKBACK, bunker, 0.40, AttributeModifier.Operation.ADD_VALUE);

		// Tactical Bandolier / Scavenger's Combat Rig: +12% attack speed.
		syncModifier(player, Attributes.ATTACK_SPEED, MOD_BANDOLIER_ATK_SPEED, EquipmentSlots.hasBandolier(player), 0.12,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Grease-Monkey Toolbelt / Scavenger's Combat Rig: +25% mining speed (+30% for Rig).
		boolean toolbelt = EquipmentSlots.hasToolbelt(player);
		boolean rig = EquipmentSlots.has(player, Equipment.SCAVENGERS_COMBAT_RIG);
		syncModifier(player, Attributes.BLOCK_BREAK_SPEED, MOD_TOOLBELT_MINING, toolbelt, rig ? 0.30 : 0.25,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Hazard Belt: purge existing Radiation Sickness & Poison.
		if (EquipmentSlots.hasHazardBelt(player)) {
			if (player.hasEffect(ModEffects.RADIATION_SICKNESS)) {
				player.removeEffect(ModEffects.RADIATION_SICKNESS);
			}
			if (player.hasEffect(MobEffects.POISON)) {
				player.removeEffect(MobEffects.POISON);
			}
		}

		// Smuggler Sash: +18% movement speed.
		syncModifier(player, Attributes.MOVEMENT_SPEED, MOD_SMUGGLER_SPEED, EquipmentSlots.hasSmugglerSash(player), 0.18,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

		// Tax Collector Signet / Jackpot Prospector Ring: emerald rebate on villager trades!
		int tradesNow = player.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER));
		Integer prevTrades = LAST_VILLAGER_TRADES.put(player.getUUID(), tradesNow);
		if (prevTrades != null && tradesNow > prevTrades && EquipmentSlots.hasTaxCollector(player)) {
			int delta = Math.min(8, tradesNow - prevTrades);
			int rebate = delta * (1 + player.level().getRandom().nextInt(2));
			ItemStack emeralds = new ItemStack(Items.EMERALD, rebate);
			if (!player.getInventory().add(emeralds)) {
				player.drop(emeralds, false, Prediction.SERVER_ONLY);
			}
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.4f);
			player.sendOverlayMessage(Component.translatable("message.tomyen.equipment.trade_rebate", rebate)
					.withStyle(ChatFormatting.GREEN));
		}
	}

	static void syncModifier(ServerPlayer player, Holder<Attribute> attribute, Identifier id,
			boolean active, double amount, AttributeModifier.Operation op) {
		AttributeInstance inst = player.getAttribute(attribute);
		if (inst == null) {
			return;
		}
		AttributeModifier existing = inst.getModifier(id);
		if (active) {
			if (existing == null || Math.abs(existing.amount() - amount) > 1e-6) {
				if (existing != null) {
					inst.removeModifier(id);
				}
				inst.addTransientModifier(new AttributeModifier(id, amount, op));
			}
		} else if (existing != null) {
			inst.removeModifier(id);
		}
	}

	// --- Damage Hooks ------------------------------------------------------------------------------------------

	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player)) {
			return true;
		}
		// Forgeheart Pendant: immune to fire / lava damage.
		if (source.is(DamageTypeTags.IS_FIRE) && EquipmentSlots.hasForgeheart(player)) {
			return false;
		}
		// Smuggler Sash: 15% dodge chance against non-environmental combat damage.
		if (amount > 0.0f
				&& EquipmentSlots.hasSmugglerSash(player)
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& !source.is(DamageTypeTags.IS_FALL)
				&& !source.is(DamageTypeTags.IS_DROWNING)
				&& (source.getEntity() != null || source.is(DamageTypeTags.IS_PROJECTILE))) {
			if (player.level().getRandom().nextFloat() < 0.15f) {
				ServerLevel level = player.level();
				level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(),
						10, 0.3, 0.4, 0.3, 0.06);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.7f, 1.4f);
				player.sendOverlayMessage(Component.translatable("message.tomyen.equipment.dodged")
						.withStyle(ChatFormatting.YELLOW));
				return false;
			}
		}
		return true;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
		if (IN_BONUS_DAMAGE.get() || blocked || damageTaken <= 0.0f || !(victim.level() instanceof ServerLevel level)) {
			return;
		}

		// --- Victim is a Player (retaliation & Glass-Jaw risk) ---
		if (victim instanceof ServerPlayer defender) {
			// Glass-Jaw Ring: +20% damage taken (high risk/reward).
			if (EquipmentSlots.hasGlassJaw(defender) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				float extra = damageTaken * 0.20f;
				if (extra >= 0.2f && defender.isAlive()) {
					dealBonusDamage(level, defender, level.damageSources().magic(), extra);
				}
			}

			// Static Coil Ring: periodic chain-lightning retaliation when struck.
			if (EquipmentSlots.hasStaticCoil(defender) && source.getEntity() instanceof LivingEntity attacker && attacker != defender) {
				triggerStaticCoil(level, defender, attacker);
			}
		}

		// --- Attacker is a Player (offensive bonuses & lifesteal) ---
		if (source.getEntity() instanceof ServerPlayer attacker && victim != attacker && victim.isAlive()) {
			boolean melee = source.getDirectEntity() == attacker && !source.is(DamageTypeTags.IS_PROJECTILE);
			boolean projectileOrGun = source.is(DamageTypeTags.IS_PROJECTILE)
					|| attacker.getMainHandItem().getItem() instanceof GunItem;

			float bonusDamage = 0.0f;

			// Forgeheart Pendant: ignite + bonus melee fire damage.
			if (melee && EquipmentSlots.hasForgeheart(attacker)) {
				victim.igniteForSeconds(5.0f);
				bonusDamage += 3.0f;
				level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(),
						8, 0.3, 0.4, 0.3, 0.04);
			}

			// Bloodmoon Fang / Sanguine Reliquary: melee lifesteal (15% of damage dealt, capped at 4 HP per hit).
			if (melee && EquipmentSlots.hasBloodmoon(attacker)) {
				float heal = Math.min(4.0f, Math.max(0.5f, damageTaken * 0.15f));
				attacker.heal(heal);
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, victim.getX(), victim.getY(0.6), victim.getZ(),
						6, 0.25, 0.3, 0.25, 0.02);
			}

			// Cursed Brass Medallion / Sanguine Reliquary: +25% (+30% for Reliquary) damage vs Undead.
			if (EquipmentSlots.hasCursedBrass(attacker) && victim.is(EntityTypeTags.UNDEAD)) {
				float mult = EquipmentSlots.has(attacker, Equipment.SANGUINE_RELIQUARY) ? 0.30f : 0.25f;
				bonusDamage += damageTaken * mult;
				level.sendParticles(ParticleTypes.SOUL, victim.getX(), victim.getY(0.6), victim.getZ(),
						5, 0.25, 0.3, 0.25, 0.02);
			}

			// Bounty Hunter Band: +12% damage vs bosses / high-HP mobs (>= 50 max HP or boss/elite tags).
			if (EquipmentSlots.hasBountyHunter(attacker)
					&& (victim.getMaxHealth() >= 50.0f || victim.is(Souls.VACUUM_IMMUNE) || victim.is(Souls.VACUUM_RESISTANT))) {
				bonusDamage += damageTaken * 0.12f;
				level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(),
						6, 0.25, 0.3, 0.25, 0.08);
			}

			// Starlight Signet: glowing crit aura on falling critical melee hits.
			if (melee && EquipmentSlots.has(attacker, Equipment.STARLIGHT_SIGNET)
					&& !attacker.onGround() && attacker.fallDistance > 0.0f && !attacker.isInWater()) {
				victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0), attacker);
				bonusDamage += 2.5f;
				level.sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY(0.6), victim.getZ(),
						10, 0.3, 0.4, 0.3, 0.08);
			}

			// Glass-Jaw Ring: +28% all damage dealt.
			if (EquipmentSlots.hasGlassJaw(attacker)) {
				bonusDamage += damageTaken * 0.28f;
			}

			// Tactical Bandolier / Scavenger's Combat Rig: +15% (+18% for Rig) projectile & gun damage.
			if (projectileOrGun && EquipmentSlots.hasBandolier(attacker)) {
				float mult = EquipmentSlots.has(attacker, Equipment.SCAVENGERS_COMBAT_RIG) ? 0.18f : 0.15f;
				bonusDamage += damageTaken * mult;
			}

			if (bonusDamage >= 0.25f && victim.isAlive()) {
				dealBonusDamage(level, victim, level.damageSources().playerAttack(attacker), bonusDamage);
			}
		}
	}

	private static void triggerStaticCoil(ServerLevel level, ServerPlayer defender, LivingEntity firstTarget) {
		int now = level.getServer().getTickCount();
		if (NEXT_STATIC_COIL.getOrDefault(defender.getUUID(), 0) > now) {
			return;
		}
		int cooldown = EquipmentSlots.hasOverclocked(defender) ? 56 : 80;
		NEXT_STATIC_COIL.put(defender.getUUID(), now + cooldown);

		Vec3 prev = defender.getBoundingBox().getCenter();
		LivingEntity current = firstTarget;
		Set<UUID> hit = new HashSet<>();
		hit.add(defender.getUUID());

		for (int jump = 0; jump < 3 && current != null && current.isAlive(); jump++) {
			hit.add(current.getUUID());
			Vec3 to = current.getBoundingBox().getCenter();
			spawnArc(level, prev, to);
			dealBonusDamage(level, current, level.damageSources().lightningBolt(), 5.0f - jump * 1.0f);
			prev = to;
			// Chain to nearest unhit enemy within 6 blocks.
			LivingEntity next = null;
			double bestDist = 36.0;
			for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, current.getBoundingBox().inflate(6.0),
					e -> e.isAlive() && e instanceof Enemy && !hit.contains(e.getUUID()))) {
				double d = nearby.distanceToSqr(current);
				if (d < bestDist) {
					bestDist = d;
					next = nearby;
				}
			}
			current = next;
		}
		level.playSound(null, defender.getX(), defender.getY(), defender.getZ(),
				SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.55f, 1.7f);
	}

	private static void spawnArc(ServerLevel level, Vec3 from, Vec3 to) {
		for (int i = 0; i <= 8; i++) {
			Vec3 at = from.lerp(to, i / 8.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.08, 0.08, 0.08, 0.02);
		}
	}

	public static void dealBonusDamage(ServerLevel level, LivingEntity target, DamageSource source, float amount) {
		if (amount <= 0.0f || !target.isAlive() || target.isInvulnerable()
				|| (target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
			return;
		}
		IN_BONUS_DAMAGE.set(Boolean.TRUE);
		try {
			if (!target.hurtServer(level, source, amount) && target.isAlive()) {
				// Target is in same-tick invulnerability frames from the triggering hit: apply bonus cleanly
				// while preserving kill credit, XP, and loot on lethal finishes.
				if (target.getHealth() > amount) {
					target.setHealth(target.getHealth() - amount);
				} else {
					target.setHealth(0.01f);
					target.hurtServer(level, source, Math.max(amount, target.getMaxHealth() + 100.0f));
				}
			}
		} finally {
			IN_BONUS_DAMAGE.set(Boolean.FALSE);
		}
	}

	// --- Kill & Mining Hooks -----------------------------------------------------------------------------------

	private static void afterKill(ServerLevel level, Entity killer, LivingEntity victim, DamageSource source) {
		if (!(killer instanceof ServerPlayer player)) {
			return;
		}
		var rng = level.getRandom();
		Vec3 pos = victim.position();

		// Cursed Brass Medallion / Sanguine Reliquary: bonus XP orbs on kill.
		if (EquipmentSlots.hasCursedBrass(player)) {
			int bonusXp = Math.max(3, (int) (victim.getMaxHealth() * 0.25f));
			ExperienceOrb.award(level, pos, bonusXp);
		}

		// High Roller Signet / Jackpot Prospector Ring: bonus emeralds + 5% casino jackpot drop!
		if (EquipmentSlots.hasHighRoller(player) && victim instanceof Enemy) {
			if (rng.nextFloat() < 0.05f) {
				int jackpot = 5 + rng.nextInt(4);
				dropItem(level, pos, new ItemStack(Items.EMERALD, jackpot));
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.8, pos.z, 18, 0.4, 0.4, 0.4, 0.15);
				level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.5f);
				player.sendOverlayMessage(Component.translatable("message.tomyen.equipment.jackpot", jackpot)
						.withStyle(ChatFormatting.GOLD));
			} else if (rng.nextFloat() < 0.35f) {
				dropItem(level, pos, new ItemStack(Items.EMERALD, 1 + rng.nextInt(2)));
			}
		}

		// Tax Collector Signet / Jackpot Prospector Ring: reliable emerald tax on kills (bigger payout on bosses).
		if (EquipmentSlots.hasTaxCollector(player) && victim instanceof Enemy) {
			if (victim.getMaxHealth() >= 50.0f || victim.is(Souls.VACUUM_IMMUNE)) {
				dropItem(level, pos, new ItemStack(Items.EMERALD, 6 + rng.nextInt(5)));
			} else if (rng.nextFloat() < 0.50f) {
				dropItem(level, pos, new ItemStack(Items.EMERALD, 1 + rng.nextInt(2)));
			}
		}
	}

	private static void dropItem(ServerLevel level, Vec3 pos, ItemStack stack) {
		ItemEntity entity = new ItemEntity(level, pos.x, pos.y + 0.4, pos.z, stack);
		entity.setDefaultPickUpDelay();
		level.addFreshEntity(entity);
	}

	private static void afterBlockBreak(net.minecraft.world.level.Level level, Player player,
			net.minecraft.core.BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.BlockEntity be) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		// Miner Vein Ring / Jackpot Prospector Ring: bonus XP when mining ores.
		if (EquipmentSlots.hasMinerVein(serverPlayer) && isOre(state)) {
			int bonus = 3 + serverLevel.getRandom().nextInt(4);
			ExperienceOrb.award(serverLevel, Vec3.atCenterOf(pos), bonus);
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
					pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
		}

		// Grease-Monkey Toolbelt / Scavenger's Combat Rig: chance to preserve tool durability.
		if (EquipmentSlots.hasToolbelt(serverPlayer)) {
			ItemStack tool = serverPlayer.getMainHandItem();
			float chance = EquipmentSlots.has(serverPlayer, Equipment.SCAVENGERS_COMBAT_RIG) ? 0.35f : 0.30f;
			if (tool.isDamageableItem() && tool.getDamageValue() > 0 && serverLevel.getRandom().nextFloat() < chance) {
				tool.setDamageValue(tool.getDamageValue() - 1);
			}
		}
	}

	private static boolean isOre(BlockState state) {
		Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		String path = key.getPath();
		return path.endsWith("_ore") || path.equals("ancient_debris") || path.equals("bauxite");
	}

	// --- Active Movement Abilities (C2S triggered) -------------------------------------------------------------

	/** Phase-Step Cloak, Riftwalker Mantle, or full Voidsteel Armor sneak+jump forward phase-blink. */
	public static void tryPhaseBlink(ServerPlayer player) {
		boolean hasCloak = EquipmentSlots.hasPhaseCloak(player);
		boolean hasVoidsteel = Voidsteel.SET.wearsFullSet(player);
		if ((!hasCloak && !hasVoidsteel) || !player.isAlive() || player.isSpectator()) {
			return;
		}
		ServerLevel level = player.level();
		int now = level.getServer().getTickCount();
		if (NEXT_PHASE_BLINK.getOrDefault(player.getUUID(), 0) > now) {
			return;
		}

		boolean mantle = EquipmentSlots.has(player, Equipment.RIFTWALKER_MANTLE);
		double maxDist = mantle ? 7.0 : 6.0;
		Vec3 look = player.getLookAngle();
		Vec3 eye = player.getEyePosition();
		BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(look.scale(maxDist)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double reach = wall.getType() == HitResult.Type.MISS ? maxDist : wall.getLocation().distanceTo(eye) - 0.5;
		Vec3 from = player.position();

		for (double dist = reach; dist >= 1.25; dist -= 0.25) {
			for (double up : BLINK_STEP_UPS) {
				Vec3 to = from.add(look.scale(dist)).add(0.0, up, 0.0);
				AABB body = player.getBoundingBox().move(to.subtract(from));
				if (isBlinkSafe(level, player, body)) {
					int baseCd = mantle ? 60 : 80;
					int cd = EquipmentSlots.hasOverclocked(player) ? (int) (baseCd * 0.7) : baseCd;
					NEXT_PHASE_BLINK.put(player.getUUID(), now + cd);

					for (int i = 0; i <= 8; i++) {
						Vec3 at = from.lerp(to, i / 8.0).add(0.0, player.getBbHeight() * 0.5, 0.0);
						level.sendParticles(mantle ? ParticleTypes.END_ROD : ParticleTypes.PORTAL,
								at.x, at.y, at.z, 3, 0.15, 0.25, 0.15, 0.05);
					}
					level.gameEvent(GameEvent.TELEPORT, from, GameEvent.Context.of(player));
					player.teleportTo(to.x, to.y, to.z);
					player.resetFallDistance();
					level.sendParticles(ParticleTypes.REVERSE_PORTAL,
							to.x, to.y + player.getBbHeight() * 0.5, to.z, 18, 0.3, 0.5, 0.3, 0.04);
					level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.35f);
					return;
				}
			}
		}
	}

	private static boolean isBlinkSafe(ServerLevel level, Player player, AABB body) {
		return level.noCollision(player, body) && level.getBlockStatesIfLoaded(body.expandTowards(0.0, -1.0, 0.0))
				.noneMatch(state -> state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE));
	}

	/** Fae-Wing Cape or Riftwalker Mantle mid-air flutter boost. */
	public static void tryDoubleJump(ServerPlayer player) {
		if (!EquipmentSlots.hasFaeCape(player) || !player.isAlive() || player.isSpectator()
				|| player.onGround() || player.isInWater() || player.isFallFlying() || player.getAbilities().flying) {
			return;
		}
		if (!USED_DOUBLE_JUMP.add(player.getUUID())) {
			return;
		}
		Vec3 forward = player.getLookAngle();
		Vec3 horiz = new Vec3(forward.x, 0.0, forward.z);
		if (horiz.lengthSqr() > 1e-4) {
			horiz = horiz.normalize().scale(0.32);
		}
		Vec3 current = player.getDeltaMovement();
		player.setDeltaMovement(current.x * 0.5 + horiz.x, 0.58, current.z * 0.5 + horiz.z);
		player.needsSync = true;
		player.resetFallDistance();

		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 0.2, player.getZ(), 14, 0.45, 0.15, 0.45, 0.04);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.3, player.getZ(), 8, 0.4, 0.2, 0.4, 0.02);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.8f, 1.55f);
	}
}
