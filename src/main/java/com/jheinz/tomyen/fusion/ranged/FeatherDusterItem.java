package com.jheinz.tomyen.fusion.ranged;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fusion.FusionTooltipItem;
import com.jheinz.tomyen.shrimp.Shrimps;

/**
 * Feather Duster (Shrimp Pistol + Crow Feather, Pond Tier 1): "flies quiet and finds its way."
 * Rapid, whisper-quiet pistol firing fast, curving homing feather-tipped cavitation darts that subtly seek the
 * nearest hostile near the crosshair, make almost zero noise/aggro, and pop with a cavitation snap + black crow-feather
 * burst!
 */
public class FeatherDusterItem extends Item {
	private static final int COOLDOWN_TICKS = 5;
	private static final double DART_SPEED = 2.35;
	private static final double LOCK_RANGE = 30.0;
	private static final double LOCK_COS = Math.cos(Math.toRadians(18.0));
	private static final DustParticleOptions CROW_FEATHER_DUST = new DustParticleOptions(0x23293D, 0.75f);

	public FeatherDusterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			Vec3 eye = player.getEyePosition();
			Vec3 look = player.getViewVector(1.0f);
			Vec3 muzzle = RangedFusions.muzzlePos(player);

			LivingEntity target = findNearestHostileNearCrosshair(serverLevel, player, eye, look);
			Vec3 aimPoint = target != null ? target.getBoundingBox().getCenter() : eye.add(look.scale(24.0));
			Vec3 dir = aimPoint.subtract(muzzle).normalize();

			FeatherDartProjectile dart = new FeatherDartProjectile(serverLevel, player, muzzle, target);
			dart.launch(dir.scale(DART_SPEED));
			serverLevel.addFreshEntity(dart);

			// Whisper-quiet stealth sound (low volume, high pitch flutter + soft snap)
			float jitter = serverLevel.getRandom().nextFloat() * 0.14f;
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.28f, 1.75f + jitter);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					Shrimps.SNAP, SoundSource.PLAYERS, 0.18f, 1.85f + jitter);

			serverLevel.sendParticles(CROW_FEATHER_DUST, muzzle.x, muzzle.y, muzzle.z, 4, 0.08, 0.08, 0.08, 0.02);

			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(1, player, hand);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	private static @Nullable LivingEntity findNearestHostileNearCrosshair(ServerLevel level, Player player, Vec3 eye, Vec3 look) {
		AABB box = new AABB(eye, eye.add(look.scale(LOCK_RANGE))).inflate(8.0);
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;

		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box,
				e -> RangedFusions.canDamage(player, e) && (e instanceof Enemy || e.getLastHurtByMob() == player))) {
			Vec3 to = candidate.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist < 1.0 || dist > LOCK_RANGE) {
				continue;
			}
			double dot = to.scale(1.0 / dist).dot(look);
			if (dot < LOCK_COS) {
				continue;
			}
			if (!player.hasLineOfSight(candidate)) {
				continue;
			}
			// Prefer entities closest to the center of the crosshair, weighted lightly by distance
			double anglePenalty = (1.0 - dot) * 45.0;
			double score = anglePenalty + dist * 0.18;
			if (score < bestScore) {
				bestScore = score;
				best = candidate;
			}
		}
		return best;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		FusionTooltipItem.appendFusionLines(tooltip,
				"item.tomyen.feather_duster.rapid",
				"item.tomyen.feather_duster.homing");
	}
}
