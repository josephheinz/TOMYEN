package com.jheinz.tomyen.wyvern;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.equipment.EquipmentEffects;

/**
 * Passive &amp; full-set combat/flight mechanics for all four elemental dragonscale armor sets
 * (worn in armor slots or socketed inside an Exoskeleton):
 * <ul>
 *   <li><b>Quakescale (Earth):</b> Knockback resist + 50% fall-damage reduction; full set = <i>Seismic Slam</i>
 *       on heavy dive-landing (AoE shockwave launches &amp; damages nearby mobs).</li>
 *   <li><b>Emberscale (Fire):</b> Fire protection + lava swiftness; full set = <i>Fire/Lava Immunity + Thermal Updraft</i>
 *       (extra wing-flap lift over fire/lava or in the Nether + ignites melee attackers).</li>
 *   <li><b>Glacierscale (Ice):</b> Freeze &amp; powder-snow immunity; full set = <i>Permafrost Carapace</i>
 *       (melee attackers get Slowness II + freeze; dive-landing releases a chilling frost ring).</li>
 *   <li><b>Stormscale (Lightning):</b> Faster glide speed; full set = <i>Lightning Immunity + 4th Storm Flap + Static Dive</i>
 *       (swooping/landing near mobs discharges a chain-lightning arc).</li>
 * </ul>
 */
public final class WyvernArmorEffects {
	private static final DustParticleOptions QUAKE_DUST = new DustParticleOptions(0xC99038, 1.15f);
	private static final DustParticleOptions STORM_DUST = new DustParticleOptions(0x66F0FF, 1.0f);

	private static final int DIVE_SLAM_COOLDOWN = 50; // 2.5s
	private static final int STATIC_SWOOP_COOLDOWN = 45; // 2.25s

	private record AirState(boolean wasAirborne, boolean wasGliding, double peakFall, double peakDownSpeed) {
	}

	private static final Map<UUID, AirState> AIR_STATES = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_DIVE_TRIGGER = new HashMap<>();
	private static final Map<UUID, Integer> NEXT_STATIC_SWOOP = new HashMap<>();

	private WyvernArmorEffects() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(WyvernArmorEffects::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(WyvernArmorEffects::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(WyvernArmorEffects::afterDamage);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			AIR_STATES.clear();
			NEXT_DIVE_TRIGGER.clear();
			NEXT_STATIC_SWOOP.clear();
		});
	}

	// --- Shared Mixin & DragonscaleArmor Hooks ----------------------------------------------------------------

	/** Emberscale pieces add Fire Protection points alongside original Dragonscale. */
	public static float extraFireProtection(LivingEntity entity, DamageSource source) {
		if (!source.is(DamageTypeTags.IS_FIRE)) return 0.0f;
		return Wyverns.piecesWorn(entity, WyvernElement.FIRE) * 2.0f;
	}

	/** Full Emberscale set grants full Fire &amp; Lava immunity (checked on both client &amp; server). */
	public static boolean isFireImmune(LivingEntity entity) {
		return Wyverns.hasFullSet(entity, WyvernElement.FIRE);
	}

	/** Any Glacierscale pieces protect from freezing &amp; powder-snow sinking (full immunity at 2+ pieces or 1+ piece). */
	public static boolean isFreezeImmune(LivingEntity entity) {
		return Wyverns.piecesWorn(entity, WyvernElement.ICE) > 0;
	}

	/** Quakescale reduces fall damage by up to 50% (15% per piece, capped at 50%). */
	public static float fallDamageScale(LivingEntity entity) {
		int pieces = Wyverns.piecesWorn(entity, WyvernElement.EARTH);
		if (pieces <= 0) return 1.0f;
		float reduction = Math.min(0.5f, pieces * 0.15f);
		return 1.0f - reduction;
	}

	/** Max mid-air wing flaps allowed for the wearer's currently active dragonscale/wyvern set. */
	public static int maxFlaps(LivingEntity entity) {
		if (Wyverns.hasFullSet(entity, WyvernElement.LIGHTNING)) {
			Level level = entity.level();
			if (level.isRaining() || level.isThundering()) {
				return 4; // 4th Storm Flap!
			}
		}
		return 3;
	}

	/** Extra upward lift for full Emberscale Thermal Updraft when flapping over fire/lava or in the Nether. */
	public static boolean hasThermalUpdraft(ServerPlayer player) {
		if (!Wyverns.hasFullSet(player, WyvernElement.FIRE)) {
			return false;
		}
		ServerLevel level = player.level();
		if (level.dimension() == Level.NETHER) {
			return true;
		}
		BlockPos origin = player.blockPosition();
		for (int dy = 0; dy <= 8; dy++) {
			BlockPos check = origin.below(dy);
			BlockState state = level.getBlockState(check);
			if (state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK) || state.is(BlockTags.FIRE)
					|| state.is(BlockTags.CAMPFIRES)) {
				return true;
			}
			if (dy > 0 && state.isSolidRender()) {
				break;
			}
		}
		return false;
	}

	// --- Tick: Lava Swiftness, Stormscale Faster Glide, Static Swoop, & Dive-Landings -------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator()) {
				AIR_STATES.remove(player.getUUID());
				continue;
			}
			tickEmberscaleLavaSwiftness(player, now);
			tickStormscaleGlide(player, now);
			tickDiveLanding(player, now);
		}
	}

	private static void tickEmberscaleLavaSwiftness(ServerPlayer player, int now) {
		int firePieces = Wyverns.piecesWorn(player, WyvernElement.FIRE);
		if (firePieces <= 0 || !player.isInLava()) {
			return;
		}
		Vec3 vel = player.getDeltaMovement();
		Vec3 look = player.getLookAngle();
		double maxSpeed = 0.16 + firePieces * 0.035; // Up to 0.30 at full set
		Vec3 boosted = vel.add(look.x * (0.015 * firePieces),
				player.isShiftKeyDown() ? -0.04 : 0.025,
				look.z * (0.015 * firePieces));
		if (boosted.horizontalDistance() > maxSpeed) {
			double scale = maxSpeed / boosted.horizontalDistance();
			boosted = new Vec3(boosted.x * scale, Mth.clamp(boosted.y, -0.20, 0.24), boosted.z * scale);
		}
		player.setDeltaMovement(boosted);
		player.syncVelocity = true;
		if (now % 6 == 0) {
			player.level().sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.3, player.getZ(),
					1, 0.2, 0.1, 0.2, 0.01);
		}
	}

	private static void tickStormscaleGlide(ServerPlayer player, int now) {
		int stormPieces = Wyverns.piecesWorn(player, WyvernElement.LIGHTNING);
		if (stormPieces <= 0 || !player.isFallFlying()) {
			return;
		}
		// Faster glide cruise speed scaling with pieces worn
		Vec3 vel = player.getDeltaMovement();
		Vec3 look = player.getLookAngle();
		double boost = 0.008 * stormPieces; // Gentle +20-25% faster glide at full set
		double cap = 1.65 + stormPieces * 0.12;
		Vec3 next = vel.add(look.x * boost, look.y * boost * 0.35, look.z * boost);
		if (next.length() > cap) {
			next = next.normalize().scale(cap);
		}
		player.setDeltaMovement(next);
		player.syncVelocity = true;

		if (now % 5 == 0) {
			player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,
					player.getX(), player.getY() + 0.6, player.getZ(), 1, 0.35, 0.15, 0.35, 0.02);
		}

		// Full Stormscale: Static Dive swoop discharges chain-lightning when swooping closely past mobs!
		if (stormPieces >= 4 && vel.lengthSqr() > 0.35
				&& NEXT_STATIC_SWOOP.getOrDefault(player.getUUID(), 0) <= now) {
			ServerLevel level = player.level();
			List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
					player.getBoundingBox().inflate(4.2, 3.0, 4.2),
					e -> e.isAlive() && e != player && e instanceof Enemy);
			if (!nearby.isEmpty()) {
				NEXT_STATIC_SWOOP.put(player.getUUID(), now + STATIC_SWOOP_COOLDOWN);
				triggerChainLightning(level, player, nearby.get(0));
			}
		}
	}

	private static void tickDiveLanding(ServerPlayer player, int now) {
		UUID id = player.getUUID();
		AirState prev = AIR_STATES.get(id);
		boolean airborne = !player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable();
		boolean gliding = player.isFallFlying();

		if (airborne) {
			double peakFall = prev != null ? Math.max(prev.peakFall(), player.fallDistance) : player.fallDistance;
			double downSpeed = Math.max(0.0, -player.getDeltaMovement().y);
			double peakDown = prev != null ? Math.max(prev.peakDownSpeed(), downSpeed) : downSpeed;
			AIR_STATES.put(id, new AirState(true, (prev != null && prev.wasGliding()) || gliding, peakFall, peakDown));
			return;
		}

		AIR_STATES.remove(id);
		if (prev == null || !prev.wasAirborne()) {
			return;
		}

		boolean heavyDive = prev.peakFall() >= 3.5 || (prev.wasGliding() && prev.peakDownSpeed() >= 0.38);
		if (!heavyDive || NEXT_DIVE_TRIGGER.getOrDefault(id, 0) > now) {
			return;
		}

		WyvernElement full = Wyverns.wornFullElement(player);
		if (full == null) {
			return;
		}

		ServerLevel level = player.level();
		if (full == WyvernElement.EARTH) {
			NEXT_DIVE_TRIGGER.put(id, now + DIVE_SLAM_COOLDOWN);
			triggerSeismicSlam(level, player, prev.peakFall(), prev.peakDownSpeed());
		} else if (full == WyvernElement.ICE) {
			NEXT_DIVE_TRIGGER.put(id, now + DIVE_SLAM_COOLDOWN);
			triggerFrostRing(level, player);
		} else if (full == WyvernElement.LIGHTNING) {
			List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
					player.getBoundingBox().inflate(6.0, 3.0, 6.0),
					e -> e.isAlive() && e != player && e instanceof Enemy);
			if (!nearby.isEmpty()) {
				NEXT_DIVE_TRIGGER.put(id, now + DIVE_SLAM_COOLDOWN);
				triggerChainLightning(level, player, nearby.get(0));
			}
		}
	}

	// --- Damage Hooks -----------------------------------------------------------------------------------------

	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		// Stormscale full set: Lightning immunity
		if (source.is(DamageTypeTags.IS_LIGHTNING) && Wyverns.hasFullSet(entity, WyvernElement.LIGHTNING)) {
			entity.clearFire();
			if (entity.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY(0.6), entity.getZ(),
						14, 0.45, 0.6, 0.45, 0.1);
			}
			return false;
		}
		// Glacierscale: Freeze damage immunity
		if (source.is(DamageTypeTags.IS_FREEZING) && isFreezeImmune(entity)) {
			return false;
		}
		return true;
	}

	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
		if (blocked || damageTaken <= 0.0f || !(victim.level() instanceof ServerLevel level)) {
			return;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			return;
		}
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == victim || !attacker.isAlive()) {
			return;
		}

		// Emberscale full set: ignites melee attackers
		if (Wyverns.hasFullSet(victim, WyvernElement.FIRE)) {
			attacker.igniteForSeconds(4);
			level.sendParticles(ParticleTypes.FLAME, attacker.getX(), attacker.getY(0.5), attacker.getZ(),
					10, 0.3, 0.4, 0.3, 0.04);
		}

		// Glacierscale full set: Permafrost Carapace slows & chills melee attackers
		if (Wyverns.hasFullSet(victim, WyvernElement.ICE)) {
			attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), victim);
			if (attacker.canFreeze()) {
				attacker.setTicksFrozen(Math.min(attacker.getTicksRequiredToFreeze() + 100,
						attacker.getTicksFrozen() + 160));
			}
			level.sendParticles(ParticleTypes.SNOWFLAKE, attacker.getX(), attacker.getY(0.6), attacker.getZ(),
					12, 0.35, 0.45, 0.35, 0.04);
			level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
					SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.75f, 1.25f);
		}
	}

	// --- Set Bonus Active Effects -----------------------------------------------------------------------------

	private static void triggerSeismicSlam(ServerLevel level, ServerPlayer player, double peakFall, double peakDownSpeed) {
		Vec3 at = player.position();
		BlockState ground = level.getBlockState(player.blockPosition().below());
		if (ground.isAir()) ground = Blocks.STONE.defaultBlockState();

		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.15f, 0.72f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.5f, 0.65f);

		int pts = 28;
		for (int i = 0; i < pts; i++) {
			float angle = i * Mth.TWO_PI / pts;
			double cx = Mth.cos(angle);
			double cz = Mth.sin(angle);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
					at.x + cx * 1.5, at.y + 0.2, at.z + cz * 1.5, 2, 0.2, 0.15, 0.2, 0.28);
			if (i % 2 == 0) {
				level.sendParticles(QUAKE_DUST, at.x + cx * 2.8, at.y + 0.3, at.z + cz * 2.8, 1, 0.1, 0.1, 0.1, 0.02);
			}
		}

		float power = Mth.clamp((float) (peakFall * 0.6 + peakDownSpeed * 6.0), 8.0f, 14.0f);
		double radius = 5.5;
		DamageSource src = level.damageSources().playerAttack(player);
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(radius, 2.5, radius),
				e -> e.isAlive() && e != player && e instanceof Enemy)) {
			double dist = Math.sqrt(mob.distanceToSqr(at.x, mob.getY(), at.z));
			if (dist > radius) continue;
			float falloff = (float) Math.max(0.45, 1.0 - dist / (radius + 1.0));
			EquipmentEffects.dealBonusDamage(level, mob, src, power * falloff);
			Vec3 away = mob.position().subtract(at);
			away = new Vec3(away.x, 0.0, away.z);
			away = away.lengthSqr() < 1.0E-4 ? player.getLookAngle() : away.normalize();
			mob.push(away.x * 0.75 * falloff, 0.62 * falloff, away.z * 0.75 * falloff);
			mob.needsSync = true;
		}
	}

	private static void triggerFrostRing(ServerLevel level, ServerPlayer player) {
		Vec3 at = player.position();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.15f, 1.0f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85f, 1.35f);

		int pts = 30;
		for (int i = 0; i < pts; i++) {
			float angle = i * Mth.TWO_PI / pts;
			double cx = Mth.cos(angle);
			double cz = Mth.sin(angle);
			level.sendParticles(ParticleTypes.SNOWFLAKE,
					at.x + cx * 2.2, at.y + 0.35, at.z + cz * 2.2, 2, 0.25, 0.15, 0.25, 0.05);
			if (i % 3 == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
						at.x + cx * 1.6, at.y + 0.25, at.z + cz * 1.6, 1, 0.15, 0.15, 0.15, 0.12);
			}
		}

		double radius = 5.5;
		DamageSource src = level.damageSources().freeze();
		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(radius, 2.5, radius),
				e -> e.isAlive() && e != player && e instanceof Enemy)) {
			double dist = Math.sqrt(mob.distanceToSqr(at.x, mob.getY(), at.z));
			if (dist > radius) continue;
			EquipmentEffects.dealBonusDamage(level, mob, src, 6.5f);
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), player);
			if (mob.canFreeze()) {
				mob.setTicksFrozen(Math.min(mob.getTicksRequiredToFreeze() + 120, mob.getTicksFrozen() + 180));
			}
		}
	}

	private static void triggerChainLightning(ServerLevel level, ServerPlayer player, LivingEntity firstTarget) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.9f, 1.45f);

		Set<LivingEntity> hit = new HashSet<>();
		List<LivingEntity> chain = new ArrayList<>();
		LivingEntity current = firstTarget;
		Vec3 prevPos = player.getBoundingBox().getCenter();
		DamageSource src = level.damageSources().lightningBolt();

		for (int jump = 0; jump < 4 && current != null; jump++) {
			hit.add(current);
			chain.add(current);
			Vec3 nextPos = current.getBoundingBox().getCenter();
			spawnLightningBeam(level, prevPos, nextPos);

			float dmg = Math.max(4.5f, 8.0f - jump * 1.0f);
			EquipmentEffects.dealBonusDamage(level, current, src, dmg);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, nextPos.x, nextPos.y, nextPos.z,
					10, 0.3, 0.4, 0.3, 0.08);

			prevPos = nextPos;
			LivingEntity anchor = current;
			current = level.getEntitiesOfClass(LivingEntity.class,
					anchor.getBoundingBox().inflate(6.0),
					e -> e.isAlive() && e != player && e instanceof Enemy && !hit.contains(e))
					.stream()
					.min((a, b) -> Double.compare(a.distanceToSqr(anchor), b.distanceToSqr(anchor)))
					.orElse(null);
		}
	}

	private static void spawnLightningBeam(ServerLevel level, Vec3 from, Vec3 to) {
		int steps = 10;
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.lerp(to, i / (double) steps);
			double jx = (level.getRandom().nextDouble() - 0.5) * 0.22;
			double jy = (level.getRandom().nextDouble() - 0.5) * 0.22;
			double jz = (level.getRandom().nextDouble() - 0.5) * 0.22;
			level.sendParticles(STORM_DUST, p.x + jx, p.y + jy, p.z + jz, 1, 0.0, 0.0, 0.0, 0.0);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x + jx, p.y + jy, p.z + jz, 1, 0.04, 0.04, 0.04, 0.02);
			}
		}
	}
}
