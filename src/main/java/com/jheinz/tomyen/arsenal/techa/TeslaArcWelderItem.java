package com.jheinz.tomyen.arsenal.techa;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Tesla Arc Welder (Copper Coil / Industry): industrial 3-ring copper lightning gun. Hold Right-Click to fire a
 * continuous crackling electric arc beam that rapidly zaps the aimed target and chains lightning to up to
 * {@value #MAX_CHAINS} nearby targets (+50% damage and extended chain range vs wet mobs, in rain, or metal/machine
 * mobs).
 */
public class TeslaArcWelderItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "ARC WELDER";
	}
	private static final int PULSE_INTERVAL = 4;
	private static final double RANGE = 18.0;
	private static final float BASE_TICK_DAMAGE = 3.5f;
	private static final int MAX_CHAINS = 3;
	private static final double BASE_CHAIN_RANGE = 6.0;
	private static final double BOOSTED_CHAIN_RANGE = 9.5;
	private static final float CONDUCTIVE_BONUS = 1.5f;

	private static final DustParticleOptions ARC_CYAN = new DustParticleOptions(0x6EEBFF, 0.85f);
	private static final DustParticleOptions ARC_WHITE = new DustParticleOptions(0xF0FFFF, 0.65f);
	private static final DustParticleOptions OVERLOAD_GOLD = new DustParticleOptions(0xFFEE88, 0.95f);

	public TeslaArcWelderItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			fireArcPulse(server, player, stack, hand, 0);
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
		if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) {
			return;
		}
		int elapsed = getUseDuration(stack, user) - ticksRemaining;
		if (elapsed > 0 && elapsed % PULSE_INTERVAL == 0) {
			fireArcPulse(server, player, stack, player.getUsedItemHand(), elapsed);
		}
	}

	private void fireArcPulse(ServerLevel level, Player player, ItemStack stack, InteractionHand hand, int elapsed) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 muzzle = TechWeaponsA.muzzlePos(player);

		Vec3 maxEnd = eye.add(look.scale(RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double maxDist = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceTo(eye) : RANGE;

		LivingEntity primary = findBeamTarget(level, player, eye, look, maxDist);
		Vec3 beamEnd = primary != null ? primary.getBoundingBox().getCenter()
				: (blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd);

		boolean primaryBoosted = primary != null && isConductive(level, primary);
		drawLightningArc(level, muzzle, beamEnd, primaryBoosted);

		if (primary != null) {
			DamageSource src = level.damageSources().playerAttack(player);
			float primaryDmg = BASE_TICK_DAMAGE * (primaryBoosted ? CONDUCTIVE_BONUS : 1.0f);
			primary.setInvulnerableTime(0);
			primary.hurtServer(level, src, primaryDmg);
			zapSparks(level, primary, primaryBoosted);

			// Chain lightning to up to 3 nearby targets
			Set<UUID> hitIds = new HashSet<>();
			hitIds.add(primary.getUUID());
			LivingEntity current = primary;
			boolean currentBoosted = primaryBoosted;

			for (int c = 0; c < MAX_CHAINS; c++) {
				double chainRange = currentBoosted ? BOOSTED_CHAIN_RANGE : BASE_CHAIN_RANGE;
				LivingEntity next = findChainTarget(level, player, current, hitIds, chainRange);
				if (next == null) {
					break;
				}
				hitIds.add(next.getUUID());
				boolean nextBoosted = isConductive(level, next);
				float chainDmg = BASE_TICK_DAMAGE * 0.78f * (nextBoosted ? CONDUCTIVE_BONUS : 1.0f);
				next.setInvulnerableTime(0);
				next.hurtServer(level, src, chainDmg);

				drawLightningArc(level, current.getBoundingBox().getCenter(), next.getBoundingBox().getCenter(),
						currentBoosted || nextBoosted);
				zapSparks(level, next, nextBoosted);

				current = next;
				currentBoosted = nextBoosted;
			}
		}

		// Crackling electric arc audio
		float pitch = 1.45f + level.getRandom().nextFloat() * 0.45f;
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.75f, pitch);
		if (elapsed % 8 == 0) {
			level.playSound(null, beamEnd.x, beamEnd.y, beamEnd.z,
					SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.22f, 1.85f);
		}

		if (elapsed % (PULSE_INTERVAL * 3) == 0) {
			EquipmentSlot slot = hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
			stack.hurtAndBreak(1, player, slot);
			player.awardStat(Stats.ITEM_USED.get(this));
		}
	}

	private static @Nullable LivingEntity findBeamTarget(ServerLevel level, Player player, Vec3 eye, Vec3 look, double maxDist) {
		Vec3 end = eye.add(look.scale(maxDist));
		AABB box = new AABB(eye, end).inflate(1.2);
		LivingEntity best = null;
		double bestDist = maxDist + 1.0;

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, box, e -> TechWeaponsA.canDamage(player, e))) {
			AABB inflated = mob.getBoundingBox().inflate(0.55);
			var clip = inflated.clip(eye, end);
			if (clip.isPresent()) {
				double d = clip.get().distanceTo(eye);
				if (d < bestDist) {
					bestDist = d;
					best = mob;
				}
			}
		}
		return best;
	}

	private static @Nullable LivingEntity findChainTarget(ServerLevel level, Player player, LivingEntity from,
			Set<UUID> alreadyHit, double range) {
		Vec3 origin = from.getBoundingBox().getCenter();
		LivingEntity best = null;
		double bestDistSq = range * range;

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(origin, origin).inflate(range), e -> !alreadyHit.contains(e.getUUID()) && TechWeaponsA.canDamage(player, e))) {
			double dSq = mob.getBoundingBox().getCenter().distanceToSqr(origin);
			if (dSq < bestDistSq) {
				bestDistSq = dSq;
				best = mob;
			}
		}
		return best;
	}

	/** Bonus conductivity check: wet mobs, rain at position, iron/metal golems, machine mobs, or metal-armored targets. */
	private static boolean isConductive(ServerLevel level, LivingEntity target) {
		if (target.isInWaterOrRain() || target.isInWater() || level.isRainingAt(target.blockPosition())) {
			return true;
		}
		if (target instanceof IronGolem) {
			return true;
		}
		String typePath = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath().toLowerCase(Locale.ROOT);
		if (typePath.contains("golem") || typePath.contains("mech") || typePath.contains("cathode")
				|| typePath.contains("drone") || typePath.contains("mainframe") || typePath.contains("tank")
				|| typePath.contains("cart") || typePath.contains("turret") || typePath.contains("robot")) {
			return true;
		}
		for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack armor = target.getItemBySlot(slot);
			if (armor.isEmpty()) {
				continue;
			}
			String itemPath = BuiltInRegistries.ITEM.getKey(armor.getItem()).getPath().toLowerCase(Locale.ROOT);
			if (itemPath.contains("iron") || itemPath.contains("copper") || itemPath.contains("gold")
					|| itemPath.contains("chain") || itemPath.contains("steel") || itemPath.contains("power_armor")
					|| itemPath.contains("exo")) {
				return true;
			}
		}
		return false;
	}

	private static void drawLightningArc(ServerLevel level, Vec3 from, Vec3 to, boolean boosted) {
		double dist = from.distanceTo(to);
		int segments = Math.max(4, Math.min(18, (int) (dist * 1.4)));
		List<Vec3> pts = new ArrayList<>(segments + 1);
		pts.add(from);
		for (int i = 1; i < segments; i++) {
			double t = i / (double) segments;
			double amp = Math.sin(t * Math.PI) * (boosted ? 0.36 : 0.24);
			Vec3 jitter = new Vec3(
					(level.getRandom().nextDouble() - 0.5) * 2.0 * amp,
					(level.getRandom().nextDouble() - 0.5) * 2.0 * amp,
					(level.getRandom().nextDouble() - 0.5) * 2.0 * amp);
			pts.add(from.lerp(to, t).add(jitter));
		}
		pts.add(to);

		for (int i = 0; i < pts.size() - 1; i++) {
			Vec3 a = pts.get(i);
			Vec3 b = pts.get(i + 1);
			for (int s = 0; s < 2; s++) {
				Vec3 p = a.lerp(b, s * 0.5);
				level.sendParticles(s == 0 ? ARC_CYAN : ARC_WHITE, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y, b.z, boosted ? 2 : 1, 0.08, 0.08, 0.08, 0.05);
			}
		}
	}

	private static void zapSparks(ServerLevel level, LivingEntity target, boolean boosted) {
		Vec3 c = target.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, boosted ? 10 : 5, 0.3, 0.4, 0.3, 0.12);
		if (boosted) {
			level.sendParticles(OVERLOAD_GOLD, c.x, c.y, c.z, 5, 0.3, 0.35, 0.3, 0.04);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Chain Lightning", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Channel an arc chaining to ",
				SkyblockTooltip.hl(String.valueOf(MAX_CHAINS), ChatFormatting.AQUA), " nearby foes (",
				SkyblockTooltip.hl("+50%", ChatFormatting.GOLD), " dmg & ",
				SkyblockTooltip.hl("9.5m", ChatFormatting.GREEN), " chain vs wet or metal targets).");
	}
}
