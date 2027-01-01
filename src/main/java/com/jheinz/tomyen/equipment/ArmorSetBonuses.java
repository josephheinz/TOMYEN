package com.jheinz.tomyen.equipment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.bloomery.Bloomery;
import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.froststeel.GlacialFroststeel;
import com.jheinz.tomyen.magmasteel.Magmasteel;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.meteorite.StarSteel;
import com.jheinz.tomyen.soul.SoulSteel;
import com.jheinz.tomyen.voidsteel.Voidsteel;
import com.jheinz.tomyen.worldevents.cheese.MoonCheeseGear;
import com.jheinz.tomyen.wyvern.WyvernElement;
import com.jheinz.tomyen.wyvern.Wyverns;

/**
 * All 6 Full Armor Set Bonuses:
 * <ol>
 *   <li><b>Bloom Steel — Blacksmith's Momentum:</b> Swinging/mining builds combo stacks (up to 5) granting rising Haste &amp; attack speed.</li>
 *   <li><b>Magmasteel — Molten Core:</b> Fiery shockwave when hit, scorched trail particles, smooth fast lava swimming + fire immunity.</li>
 *   <li><b>Froststeel / Glacial — Permafrost:</b> Attackers become Brittle-Frozen (slowed + take 2x damage on next hit); sprinting freezes water underfoot.</li>
 *   <li><b>Soul Steel — Soul Harvest:</b> Kills spawn glowing soul wisps that heal HP and grant brief Speed &amp; Haste burst.</li>
 *   <li><b>Voidsteel — Phase Shift:</b> Sneak+jump phase blink; once per 60s lethal damage phases you out at 1 HP with brief Resistance &amp; blink.</li>
 *   <li><b>Star Steel — Meteor Shower:</b> Critical hits call down a mini falling star explosion on the target (with cooldown).</li>
 * </ol>
 */
public final class ArmorSetBonuses {
	public enum ArmorSet {
		BLOOM_STEEL("bloom_steel", ChatFormatting.GRAY),
		MAGMASTEEL("magmasteel", ChatFormatting.GOLD),
		FROSTSTEEL("froststeel", ChatFormatting.AQUA),
		SOUL_STEEL("soul_steel", ChatFormatting.DARK_AQUA),
		VOIDSTEEL("voidsteel", ChatFormatting.LIGHT_PURPLE),
		STAR_STEEL("star_steel", ChatFormatting.YELLOW),
		MOON_CHEESE("moon_cheese", ChatFormatting.YELLOW),
		QUAKESCALE("quakescale", ChatFormatting.GOLD),
		EMBERSCALE("emberscale", ChatFormatting.RED),
		GLACIERSCALE("glacierscale", ChatFormatting.AQUA),
		STORMSCALE("stormscale", ChatFormatting.YELLOW);

		private final String id;
		private final ChatFormatting color;

		ArmorSet(String id, ChatFormatting color) {
			this.id = id;
			this.color = color;
		}

		public String id() {
			return id;
		}

		public ChatFormatting color() {
			return color;
		}

		public Component bonusName() {
			return Component.translatable("setbonus.tomyen." + id + ".name");
		}

		public Component bonusDescription() {
			return Component.translatable("setbonus.tomyen." + id + ".desc");
		}
	}

	private static final Identifier MOD_BLOOM_MINING = MyMod.id("setbonus_bloom_momentum_mining");
	private static final Identifier MOD_BLOOM_ATK = MyMod.id("setbonus_bloom_momentum_attack");
	private static final Identifier MOD_LUNAR_STRIDE_GRAVITY = MyMod.id("setbonus_lunar_stride_gravity");
	private static final Identifier MOD_LUNAR_STRIDE_SAFE_FALL = MyMod.id("setbonus_lunar_stride_safe_fall");
	private static final Identifier MOD_LUNAR_STRIDE_JUMP = MyMod.id("setbonus_lunar_stride_jump");
	private static final DustParticleOptions LUNAR_STRIDE_DUST = new DustParticleOptions(0xFFE575, 0.75f);

	private record Momentum(int stacks, int expiresAt) {
	}

	private static final int MOMENTUM_MAX_STACKS = 5;
	private static final int MOMENTUM_DURATION = 100; // 5s
	private static final int MOLTEN_SHOCKWAVE_CD = 100; // 5s
	private static final int PERMAFROST_BRITTLE_TICKS = 100; // 5s
	private static final int VOID_PHASE_OUT_CD = 1200; // 60s
	private static final int METEOR_SHOWER_CD = 80; // 4s

	private static final Map<UUID, Momentum> BLOOM_MOMENTUM = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_MOLTEN_SHOCKWAVE = new HashMap<>();
	private static final Map<LivingEntity, Integer> BRITTLE_UNTIL = new WeakHashMap<>();
	private static final Map<UUID, Integer> NEXT_VOID_PHASE_OUT = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_METEOR_SHOWER = new HashMap<>();

	private ArmorSetBonuses() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(ArmorSetBonuses::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ArmorSetBonuses::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(ArmorSetBonuses::afterDamage);
		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register(ArmorSetBonuses::afterKill);
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (player instanceof ServerPlayer serverPlayer && Bloomery.SET.wearsFullSet(serverPlayer)) {
				addBloomStack(serverPlayer);
			}
		});
		ServerPlayerEvents.LEAVE.register(player -> {
			UUID id = player.getUUID();
			BLOOM_MOMENTUM.remove(id);
			NEXT_MOLTEN_SHOCKWAVE.remove(id);
			NEXT_VOID_PHASE_OUT.remove(id);
			NEXT_METEOR_SHOWER.remove(id);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BLOOM_MOMENTUM.clear();
			NEXT_MOLTEN_SHOCKWAVE.clear();
			BRITTLE_UNTIL.clear();
			NEXT_VOID_PHASE_OUT.clear();
			NEXT_METEOR_SHOWER.clear();
		});
	}

	// --- Set Detection (shared by server logic, EquipmentScreen & armor tooltips) ------------------------------

	public static ArmorSet setOf(Item item) {
		if (Bloomery.SET.armor().contains(item)) return ArmorSet.BLOOM_STEEL;
		if (Magmasteel.SET.armor().contains(item)) return ArmorSet.MAGMASTEEL;
		if (Froststeel.SET.armor().contains(item) || GlacialFroststeel.ARMOR.contains(item)) return ArmorSet.FROSTSTEEL;
		if (SoulSteel.SET.armor().contains(item)) return ArmorSet.SOUL_STEEL;
		if (Voidsteel.SET.armor().contains(item)) return ArmorSet.VOIDSTEEL;
		if (item == Meteorites.STAR_STEEL_HELMET || item == Meteorites.STAR_STEEL_CHESTPLATE
				|| item == Meteorites.STAR_STEEL_LEGGINGS || item == Meteorites.STAR_STEEL_BOOTS) {
			return ArmorSet.STAR_STEEL;
		}
		if (MoonCheeseGear.isMoonCheeseArmor(item)) return ArmorSet.MOON_CHEESE;
		WyvernElement wyvern = Wyverns.armorElement(item);
		if (wyvern != null) {
			return switch (wyvern) {
				case EARTH -> ArmorSet.QUAKESCALE;
				case FIRE -> ArmorSet.EMBERSCALE;
				case ICE -> ArmorSet.GLACIERSCALE;
				case LIGHTNING -> ArmorSet.STORMSCALE;
			};
		}
		return null;
	}

	public static int piecesWorn(LivingEntity entity, ArmorSet set) {
		return switch (set) {
			case BLOOM_STEEL -> Bloomery.SET.piecesWorn(entity);
			case MAGMASTEEL -> Magmasteel.SET.piecesWorn(entity);
			case FROSTSTEEL -> Froststeel.piecesWorn(entity);
			case SOUL_STEEL -> SoulSteel.SET.piecesWorn(entity);
			case VOIDSTEEL -> Voidsteel.SET.piecesWorn(entity);
			case STAR_STEEL -> countStarSteel(entity);
			case MOON_CHEESE -> MoonCheeseGear.piecesWorn(entity);
			case QUAKESCALE -> Wyverns.piecesWorn(entity, WyvernElement.EARTH);
			case EMBERSCALE -> Wyverns.piecesWorn(entity, WyvernElement.FIRE);
			case GLACIERSCALE -> Wyverns.piecesWorn(entity, WyvernElement.ICE);
			case STORMSCALE -> Wyverns.piecesWorn(entity, WyvernElement.LIGHTNING);
		};
	}

	private static int countStarSteel(LivingEntity entity) {
		int count = 0;
		if (entity.getItemBySlot(EquipmentSlot.HEAD).is(Meteorites.STAR_STEEL_HELMET)) count++;
		if (entity.getItemBySlot(EquipmentSlot.CHEST).is(Meteorites.STAR_STEEL_CHESTPLATE)) count++;
		if (entity.getItemBySlot(EquipmentSlot.LEGS).is(Meteorites.STAR_STEEL_LEGGINGS)) count++;
		if (entity.getItemBySlot(EquipmentSlot.FEET).is(Meteorites.STAR_STEEL_BOOTS)) count++;
		return count;
	}

	/** Returns the currently active full armor set worn by {@code player}, or {@code null} if none. */
	public static ArmorSet activeFullSet(Player player) {
		for (ArmorSet set : ArmorSet.values()) {
			if (piecesWorn(player, set) >= 4) {
				return set;
			}
		}
		return null;
	}

	// --- Server Tick -------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			tickBloomMomentum(player, now);
			tickMagmasteel(player, now);
			tickFroststeelSprint(player, now);
			tickMoonCheese(player, now);
		}
	}

	private static void tickMoonCheese(ServerPlayer player, int now) {
		boolean full = MoonCheeseGear.wearsFullSet(player);
		EquipmentEffects.syncModifier(player, Attributes.GRAVITY, MOD_LUNAR_STRIDE_GRAVITY,
				full, -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		EquipmentEffects.syncModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_LUNAR_STRIDE_SAFE_FALL,
				full, 12.0, AttributeModifier.Operation.ADD_VALUE);
		EquipmentEffects.syncModifier(player, Attributes.JUMP_STRENGTH, MOD_LUNAR_STRIDE_JUMP,
				full, 0.16, AttributeModifier.Operation.ADD_VALUE);
		if (!full) {
			return;
		}
		player.resetFallDistance();
		if (now % 6 == 0 && (!player.onGround() || player.getDeltaMovement().horizontalDistanceSqr() > 0.004)) {
			player.level().sendParticles(LUNAR_STRIDE_DUST,
					player.getX(), player.getY() + 0.12, player.getZ(),
					1, 0.2, 0.05, 0.2, 0.01);
		}
	}

	private static void addBloomStack(ServerPlayer player) {
		int now = player.level().getServer().getTickCount();
		Momentum prev = BLOOM_MOMENTUM.get(player.getUUID());
		int stacks = (prev != null && prev.expiresAt() > now)
				? Math.min(MOMENTUM_MAX_STACKS, prev.stacks() + 1)
				: 1;
		BLOOM_MOMENTUM.put(player.getUUID(), new Momentum(stacks, now + MOMENTUM_DURATION));
		applyBloomAttributes(player, stacks);

		if (stacks >= 3) {
			player.level().sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(0.8), player.getZ(),
					stacks, 0.25, 0.25, 0.25, 0.02);
		}
		if (prev == null || prev.stacks() != stacks) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.setbonus.bloom_momentum", stacks, MOMENTUM_MAX_STACKS)
					.withStyle(stacks == MOMENTUM_MAX_STACKS ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
		}
	}

	private static void tickBloomMomentum(ServerPlayer player, int now) {
		Momentum m = BLOOM_MOMENTUM.get(player.getUUID());
		if (m == null) {
			return;
		}
		if (m.expiresAt() <= now || !Bloomery.SET.wearsFullSet(player)) {
			BLOOM_MOMENTUM.remove(player.getUUID());
			applyBloomAttributes(player, 0);
		}
	}

	private static void applyBloomAttributes(ServerPlayer player, int stacks) {
		boolean active = stacks > 0;
		EquipmentEffects.syncModifier(player, Attributes.BLOCK_BREAK_SPEED, MOD_BLOOM_MINING,
				active, stacks * 0.08, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		EquipmentEffects.syncModifier(player, Attributes.ATTACK_SPEED, MOD_BLOOM_ATK,
				active, stacks * 0.06, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	private static void tickMagmasteel(ServerPlayer player, int now) {
		if (!Magmasteel.SET.wearsFullSet(player)) {
			return;
		}
		ServerLevel level = player.level();
		// Fire immunity reinforcement.
		if (now % 10 == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 35, 0, true, false, false));
		}
		// Scorched trail particles when moving on ground or over lava.
		if (now % 3 == 0 && player.getDeltaMovement().horizontalDistanceSqr() > 0.004) {
			level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.1, player.getZ(),
					1, 0.18, 0.05, 0.18, 0.01);
			if (now % 9 == 0) {
				level.sendParticles(ParticleTypes.LAVA, player.getX(), player.getY() + 0.1, player.getZ(),
						1, 0.15, 0.05, 0.15, 0.0);
			}
		}
		// Smooth fast lava swimming boost!
		if (player.isInLava()) {
			Vec3 vel = player.getDeltaMovement();
			Vec3 look = player.getLookAngle();
			double targetSpeed = 0.24;
			Vec3 boosted = vel.add(look.x * 0.04, player.isShiftKeyDown() ? -0.04 : 0.035, look.z * 0.04);
			if (boosted.horizontalDistance() > targetSpeed) {
				double scale = targetSpeed / boosted.horizontalDistance();
				boosted = new Vec3(boosted.x * scale, Mth.clamp(boosted.y, -0.18, 0.22), boosted.z * scale);
			}
			player.setDeltaMovement(boosted);
			player.needsSync = true;
		}
	}

	private static void tickFroststeelSprint(ServerPlayer player, int now) {
		if (!Froststeel.coldProof(player) || !player.isSprinting()) {
			return;
		}
		ServerLevel level = player.level();
		if (now % 4 == 0) {
			level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.15, player.getZ(),
					2, 0.25, 0.05, 0.25, 0.01);
		}
		// Extra wide 4-block frosted ice sprint trail across water underfoot.
		if (player.onGround() && !player.isPassenger()) {
			BlockPos centre = player.blockPosition().below();
			BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
			Vec3 feet = player.position();
			int radius = 4;
			for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-radius, 0, -radius), centre.offset(radius, 0, radius))) {
				if (pos.distToCenterSqr(feet.x, pos.getY() + 0.5, feet.z) < radius * radius
						&& level.getBlockState(pos.above()).isAir()
						&& level.getBlockState(pos).is(Blocks.WATER)
						&& level.getFluidState(pos).is(Fluids.WATER)
						&& level.isUnobstructed(ice, pos, CollisionContext.empty())
						&& level.setBlockAndUpdate(pos, ice)) {
					level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
				}
			}
		}
	}

	// --- Damage & Kill Hooks -----------------------------------------------------------------------------------

	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player)) {
			return true;
		}
		// Voidsteel: Phase Shift lethal-damage cheat death (once per 60s).
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& amount >= player.getHealth() + player.getAbsorptionAmount()
				&& Voidsteel.SET.wearsFullSet(player)) {
			ServerLevel level = player.level();
			int now = level.getServer().getTickCount();
			if (NEXT_VOID_PHASE_OUT.getOrDefault(player.getUUID(), 0) <= now) {
				NEXT_VOID_PHASE_OUT.put(player.getUUID(), now + VOID_PHASE_OUT_CD);
				player.setHealth(Math.max(1.0f, Math.min(player.getHealth(), 1.0f)));
				player.removeAllEffects();
				player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 3)); // 3s Resistance IV
				player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0)); // 2s phase invisibility
				player.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1));

				// Short evasive phase-blink backward/up safely.
				Vec3 from = player.position();
				Vec3 back = player.getLookAngle().scale(-1.0);
				Vec3 horiz = new Vec3(back.x, 0.0, back.z);
				if (horiz.lengthSqr() > 1e-4) {
					Vec3 to = from.add(horiz.normalize().scale(3.5));
					if (level.noCollision(player, player.getBoundingBox().move(to.subtract(from)))) {
						player.teleportTo(to.x, to.y, to.z);
					}
				}
				player.resetFallDistance();
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(0.5), player.getZ(),
						36, 0.45, 0.7, 0.45, 0.08);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.75f, 1.35f);
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9f, 0.85f);
				player.sendOverlayMessage(Component.translatable("message.tomyen.setbonus.void_phase_out")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				return false;
			}
		}
		return true;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
		if (blocked || damageTaken <= 0.0f || !(victim.level() instanceof ServerLevel level)) {
			return;
		}
		int now = level.getServer().getTickCount();

		// --- Brittle-Frozen Shatter (2x damage on next hit!) ---
		Integer brittleUntil = BRITTLE_UNTIL.get(victim);
		if (brittleUntil != null) {
			BRITTLE_UNTIL.remove(victim);
			if (brittleUntil >= now && victim.isAlive()) {
				EquipmentEffects.dealBonusDamage(level, victim, level.damageSources().freeze(), damageTaken);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
						victim.getX(), victim.getY(0.5), victim.getZ(), 22, 0.35, 0.4, 0.35, 0.15);
				level.playSound(null, victim.getX(), victim.getY(), victim.getZ(),
						SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.15f);
			}
		}

		// --- Defender Armor Set Triggers ---
		if (victim instanceof ServerPlayer defender) {
			// Magmasteel: Molten Core fiery shockwave when hit (5s CD).
			if (Magmasteel.SET.wearsFullSet(defender) && NEXT_MOLTEN_SHOCKWAVE.getOrDefault(defender.getUUID(), 0) <= now) {
				NEXT_MOLTEN_SHOCKWAVE.put(defender.getUUID(), now + MOLTEN_SHOCKWAVE_CD);
				triggerMoltenShockwave(level, defender);
			}

			// Froststeel / Glacial: Permafrost marks melee attackers Brittle-Frozen!
			if (Froststeel.coldProof(defender)
					&& !source.is(DamageTypeTags.IS_PROJECTILE)
					&& source.getEntity() instanceof LivingEntity attacker
					&& attacker != defender && attacker.isAlive()) {
				BRITTLE_UNTIL.put(attacker, now + PERMAFROST_BRITTLE_TICKS);
				attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PERMAFROST_BRITTLE_TICKS, 1), defender);
				if (attacker.canFreeze()) {
					attacker.setTicksFrozen(Math.max(attacker.getTicksFrozen(), attacker.getTicksRequiredToFreeze() + 40));
				}
				level.sendParticles(ParticleTypes.SNOWFLAKE, attacker.getX(), attacker.getY(0.6), attacker.getZ(),
						14, 0.35, 0.45, 0.35, 0.04);
				level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
						SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.8f, 1.2f);
			}
		}

		// --- Attacker Armor Set Triggers ---
		if (source.getEntity() instanceof ServerPlayer attacker && victim != attacker) {
			boolean melee = source.getDirectEntity() == attacker && !source.is(DamageTypeTags.IS_PROJECTILE);

			// Bloom Steel: Blacksmith's Momentum builds stacks on melee hits.
			if (melee && Bloomery.SET.wearsFullSet(attacker)) {
				addBloomStack(attacker);
			}

			// Star Steel: Meteor Shower — critical hits call down a mini falling star explosion!
			if (melee && StarSteel.wearingFullSet(attacker)
					&& !attacker.onGround() && attacker.fallDistance > 0.0f && !attacker.isInWater()) {
				if (NEXT_METEOR_SHOWER.getOrDefault(attacker.getUUID(), 0) <= now) {
					int cd = EquipmentSlots.hasOverclocked(attacker) ? (int) (METEOR_SHOWER_CD * 0.7) : METEOR_SHOWER_CD;
					NEXT_METEOR_SHOWER.put(attacker.getUUID(), now + cd);
					callMiniFallingStar(level, attacker, victim);
				}
			}
		}
	}

	private static void triggerMoltenShockwave(ServerLevel level, ServerPlayer defender) {
		Vec3 center = defender.position();
		// Visual fiery ring.
		for (int i = 0; i < 24; i++) {
			double angle = (Math.PI * 2.0 * i) / 24.0;
			double rx = Math.cos(angle) * 2.8;
			double rz = Math.sin(angle) * 2.8;
			level.sendParticles(ParticleTypes.FLAME, center.x + rx * 0.4, center.y + 0.5, center.z + rz * 0.4,
					2, 0.1, 0.1, 0.1, 0.08);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.LAVA, center.x + rx * 0.5, center.y + 0.5, center.z + rz * 0.5,
						1, 0.1, 0.1, 0.1, 0.05);
			}
		}
		level.playSound(null, center.x, center.y, center.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.85f, 0.75f);

		for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, defender.getBoundingBox().inflate(4.5),
				e -> e.isAlive() && e instanceof Enemy)) {
			Vec3 push = enemy.position().subtract(center);
			if (push.lengthSqr() > 1e-4) {
				Vec3 dir = push.normalize();
				enemy.push(dir.x * 0.8, 0.3, dir.z * 0.8);
				enemy.needsSync = true;
			}
			enemy.igniteForSeconds(4.0f);
			EquipmentEffects.dealBonusDamage(level, enemy, level.damageSources().onFire(), 4.0f);
		}
	}

	private static void callMiniFallingStar(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
		Vec3 impact = target.position().add(0.0, 0.5, 0.0);
		Vec3 skyStart = impact.add(2.4, 9.0, -2.0);
		// Falling star diagonal streak.
		for (int i = 0; i <= 18; i++) {
			Vec3 at = skyStart.lerp(impact, i / 18.0);
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 2, 0.08, 0.08, 0.08, 0.02);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.02);
			}
		}
		// Impact star burst.
		level.sendParticles(ParticleTypes.FIREWORK, impact.x, impact.y, impact.z, 22, 0.4, 0.4, 0.4, 0.18);
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 0.9f, 1.25f);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.4f);

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.5),
				e -> e.isAlive() && e != attacker && (e == target || e instanceof Enemy))) {
			EquipmentEffects.dealBonusDamage(level, mob, level.damageSources().indirectMagic(attacker, attacker), 6.0f);
			mob.igniteForSeconds(2.0f);
		}
	}

	private static void afterKill(ServerLevel level, Entity killer, LivingEntity victim, DamageSource source) {
		if (!(killer instanceof ServerPlayer player) || !SoulSteel.SET.wearsFullSet(player)) {
			return;
		}
		// Soul Steel: Soul Harvest — glowing soul wisps fly to the player, healing HP and granting Speed + Haste!
		player.heal(3.0f);
		player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1)); // 5s Speed II
		player.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, 1)); // 5s Haste II

		Vec3 from = victim.getBoundingBox().getCenter();
		Vec3 to = player.getBoundingBox().getCenter();
		for (int i = 0; i <= 10; i++) {
			Vec3 at = from.lerp(to, i / 10.0);
			level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 2, 0.12, 0.12, 0.12, 0.02);
		}
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, from.x, from.y, from.z, 10, 0.3, 0.4, 0.3, 0.04);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 0.85f, 1.35f);
	}
}
