package com.jheinz.tomyen.fusion.ranged;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModDamageTypes;
import com.jheinz.tomyen.energy.EnergyWeapons;
import com.jheinz.tomyen.fusion.FusionTooltipItem;
import com.jheinz.tomyen.holy.HolyLight;
import com.jheinz.tomyen.silver.EvilBane;
import com.jheinz.tomyen.silver.HolySilver;
import com.jheinz.tomyen.vampire.Vampire;
import com.jheinz.tomyen.werewolf.WerewolfCurse;

/**
 * Holy Ray (Crucifix + Ray Gun, Reactor Tier 1): fires a piercing instant hitscan beam of radiant angelic-gold light.
 * Deals crisp radiant damage to normal mobs, 2.5× devastating smite damage + ignite + knockback to Undead, Vampires,
 * Revenants, Shades, Werewolves, and {@link EvilBane.Wary} foes, consecrates dropped silver, and gently heals &amp;
 * blesses any friendly player, villager, or pet it grazes!
 */
public class HolyRayItem extends Item {
	private static final double RANGE = 42.0;
	private static final double BEAM_RADIUS = 0.42;
	private static final float BASE_DAMAGE = 8.0f;
	private static final float EVIL_MULTIPLIER = 2.5f;
	private static final int COOLDOWN_TICKS = 10;
	private static final int SMITE_FIRE_TICKS = 100;
	private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(0xFFE066, 1.15f);

	public HolyRayItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			Vec3 eye = player.getEyePosition();
			Vec3 look = player.getViewVector(1.0f);
			Vec3 end = eye.add(look.scale(RANGE));
			HitResult blockHit = serverLevel.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (blockHit.getType() != HitResult.Type.MISS) {
				end = blockHit.getLocation();
			}

			Vec3 muzzle = RangedFusions.muzzlePos(player);
			boolean smoteEvil = false;

			List<HitEntry> hits = new ArrayList<>();
			AABB sweep = new AABB(eye, end).inflate(3.5);
			for (Entity entity : serverLevel.getEntities(player, sweep, Entity::isAlive)) {
				if (entity instanceof ItemEntity item) {
					Optional<Vec3> clip = item.getBoundingBox().inflate(0.75).clip(eye, end);
					if (clip.isPresent() || item.getBoundingBox().inflate(1.0).contains(end)) {
						HolySilver.consecrate(serverLevel, item);
					}
					continue;
				}
				if (entity instanceof Vampire vampire && distanceToSegment(vampire.position().add(0.0, 1.0, 0.0), eye, end) < 5.0) {
					vampire.reveal();
				}
				Optional<Vec3> clip = entity.getBoundingBox().inflate(BEAM_RADIUS).clip(eye, end);
				if (clip.isPresent()) {
					hits.add(new HitEntry(entity, clip.get(), eye.distanceToSqr(clip.get())));
				} else if (entity.getBoundingBox().contains(eye)) {
					hits.add(new HitEntry(entity, eye, 0.0));
				}
			}

			hits.sort(Comparator.comparingDouble(HitEntry::distSqr));
			DamageSource holySrc = serverLevel.damageSources().source(ModDamageTypes.HOLY_LIGHT, player, player);

			for (HitEntry entry : hits) {
				Entity entity = entry.entity();
				Vec3 at = entry.at();
				if (entity instanceof LivingEntity living && RangedFusions.isFriendly(player, living)) {
					// Bless & heal friendly players, villagers, golems, and own pets!
					living.heal(3.0f);
					living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, false, true, true));
					serverLevel.sendParticles(ParticleTypes.HEART, living.getX(), living.getY(0.85), living.getZ(),
							3, 0.25, 0.25, 0.25, 0.04);
					serverLevel.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.25, 0.35, 0.25, 0.06);
					continue;
				}
				if (entity instanceof LivingEntity living && !RangedFusions.canDamage(player, living)) {
					continue;
				}

				boolean evil = HolyLight.isEvil(entity) || entity instanceof EvilBane.Wary;
				if (entity instanceof EvilBane.Wary wary) {
					wary.struckBy(RangedFusions.HOLY_RAY_BANE);
				}

				float dmg = evil ? BASE_DAMAGE * EVIL_MULTIPLIER : BASE_DAMAGE;
				entity.hurtServer(serverLevel, holySrc, dmg);

				if (evil) {
					smoteEvil = true;
					entity.igniteForTicks(Math.max(entity.getRemainingFireTicks(), SMITE_FIRE_TICKS));
					WerewolfCurse.onHolyLight(serverLevel, entity);
					Vec3 kb = new Vec3(look.x, 0.0, look.z);
					if (kb.lengthSqr() > 1.0e-4) {
						kb = kb.normalize().scale(0.65);
						entity.push(kb.x, 0.28, kb.z);
						entity.needsSync = true;
					}
					serverLevel.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 18, 0.3, 0.45, 0.3, 0.12);
					serverLevel.sendParticles(GOLD_DUST, at.x, at.y, at.z, 16, 0.35, 0.4, 0.35, 0.04);
				} else {
					serverLevel.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.18, 0.25, 0.18, 0.08);
				}
			}

			// Sparkling golden beam trail particles + impact flare
			Vec3 ray = end.subtract(muzzle);
			double len = ray.length();
			int steps = Math.min(36, Math.max(4, (int) (len * 0.9)));
			for (int i = 1; i <= steps; i++) {
				Vec3 p = muzzle.add(ray.scale(i / (double) steps));
				if (i % 2 == 0) {
					serverLevel.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
				} else {
					serverLevel.sendParticles(GOLD_DUST, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
				}
			}
			serverLevel.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 14, 0.22, 0.22, 0.22, 0.14);

			// Broadcast clientbound angelic golden beam ribbon
			RangedFusions.sendHolyRayBeam(serverLevel, player, muzzle, end, smoteEvil);

			// Resonant choir chime + crisp alien laser zap
			float pitch = 1.15f + serverLevel.getRandom().nextFloat() * 0.12f;
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					EnergyWeapons.RAY_ZAP, SoundSource.PLAYERS, 0.72f, pitch);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.25f, smoteEvil ? 0.95f : 1.35f);
			if (smoteEvil) {
				serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.75f, 1.85f);
			}

			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(1, player, hand);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	private static double distanceToSegment(Vec3 point, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double t = Math.clamp(point.subtract(a).dot(ab) / Math.max(ab.lengthSqr(), 1.0e-6), 0.0, 1.0);
		return point.distanceTo(a.add(ab.scale(t)));
	}

	private record HitEntry(Entity entity, Vec3 at, double distSqr) {
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		FusionTooltipItem.appendFusionLines(tooltip,
				"item.tomyen.holy_ray.beam",
				"item.tomyen.holy_ray.smite",
				"item.tomyen.holy_ray.bless");
	}
}
