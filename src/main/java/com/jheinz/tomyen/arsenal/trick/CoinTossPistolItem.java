package com.jheinz.tomyen.arsenal.trick;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.casino.CasinoChipItem;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Coin-Toss Marksman Pistol (Casino Trick Weapon):
 * <ul>
 *   <li><b>Shift+Right-Click</b>: Flips a gleaming spinning Casino Chip ({@link TossedCoinEntity}) into the air (uses 1 chip from inventory for higher denomination multiplier, or flips a free $1 house coin).</li>
 *   <li><b>Right-Click</b>: Fires a crisp hitscan marksman shot. Passing near any mid-air tossed coin auto-ricochets a high-damage golden crit beam into the nearest enemy (chaining through extra airborne coins!).</li>
 * </ul>
 */
public class CoinTossPistolItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "PISTOL";
	}
	private static final double RANGE = 48.0;
	private static final float BASE_DAMAGE = 9.0f;
	private static final double COIN_MAGNET_RADIUS = 1.25;
	private static final double RICOCHET_RANGE = 32.0;

	public CoinTossPistolItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;

		if (sp.isShiftKeyDown()) {
			tossCoin(sl, sp, stack);
			return InteractionResult.SUCCESS;
		}

		fireShot(sl, sp, stack, hand);
		return InteractionResult.SUCCESS;
	}

	private void tossCoin(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		// Cap active airborne coins per player to 4 for clean multi-coin chains
		long active = sl.getEntitiesOfClass(TossedCoinEntity.class, sp.getBoundingBox().inflate(32.0),
				c -> c.getOwner() == sp && c.isAlive()).size();
		if (active >= 4) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.coin_toss_pistol.max_coins").withStyle(ChatFormatting.GOLD));
			return;
		}

		int value = 1;
		int color = 0xF5C842; // Free $1 gold house coin
		boolean usedChip = false;

		// Prefer offhand chip first so player can pick an exact denomination, else scan inventory
		ItemStack off = sp.getOffhandItem();
		if (off.getItem() instanceof CasinoChipItem chip) {
			value = chip.value();
			color = chip.colorRgb();
			usedChip = true;
			if (!sp.isCreative()) {
				off.shrink(1);
			}
		} else {
			Inventory inv = sp.getInventory();
			for (int i = 0; i < 36; i++) {
				ItemStack slot = inv.getItem(i);
				if (slot.getItem() instanceof CasinoChipItem chip) {
					value = chip.value();
					color = chip.colorRgb();
					usedChip = true;
					if (!sp.isCreative()) {
						slot.shrink(1);
					}
					break;
				}
			}
		}

		TossedCoinEntity coin = new TossedCoinEntity(sl, sp, value, color);
		sl.addFreshEntity(coin);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85f, 1.75f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65f, 1.6f);
		sp.getCooldowns().addCooldown(stack, 5);
		sp.sendOverlayMessage(Component.translatable(
				usedChip ? "message.tomyen.coin_toss_pistol.tossed_chip" : "message.tomyen.coin_toss_pistol.tossed_house",
				value, String.format("%.1f", coin.damageMultiplier())).withStyle(ChatFormatting.GOLD));
	}

	private void fireShot(ServerLevel sl, ServerPlayer sp, ItemStack stack, InteractionHand hand) {
		Vec3 eye = sp.getEyePosition();
		Vec3 look = sp.getLookAngle();
		Vec3 maxEnd = eye.add(look.scale(RANGE));

		BlockHitResult blockHit = sl.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
		Vec3 end = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : maxEnd;
		double maxDist = eye.distanceTo(end);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.95f, 1.65f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.6f, 1.9f);
		sp.getCooldowns().addCooldown(stack, 7);
		stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);

		// 1. Check if shot passes near any mid-air TossedCoinEntity (generous marksman coin-snap!)
		AABB rayBox = new AABB(eye, end).inflate(COIN_MAGNET_RADIUS + 0.5);
		TossedCoinEntity hitCoin = null;
		double bestCoinDist = maxDist;
		for (TossedCoinEntity coin : sl.getEntitiesOfClass(TossedCoinEntity.class, rayBox, TossedCoinEntity::isAlive)) {
			Vec3 coinPos = coin.position().add(0.0, 0.15, 0.0);
			double proj = coinPos.subtract(eye).dot(look);
			if (proj < 0.2 || proj > bestCoinDist) {
				continue;
			}
			Vec3 closest = eye.add(look.scale(proj));
			if (closest.distanceTo(coinPos) <= COIN_MAGNET_RADIUS) {
				bestCoinDist = proj;
				hitCoin = coin;
			}
		}

		if (hitCoin != null && hitCoin.tryConsume()) {
			performCoinRicochet(sl, sp, eye, hitCoin);
			return;
		}

		// 2. Otherwise normal crisp hitscan marksman shot
		LivingEntity hitMob = null;
		Vec3 hitPoint = end;
		double bestMobDist = maxDist;
		for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(0.8),
				e -> e != sp && e.isAlive() && !e.isSpectator() && e.isPickable())) {
			var opt = mob.getBoundingBox().inflate(0.3).clip(eye, end);
			if (opt.isPresent()) {
				double d = eye.distanceTo(opt.get());
				if (d < bestMobDist) {
					bestMobDist = d;
					hitMob = mob;
					hitPoint = opt.get();
				}
			}
		}

		TrickWeapons.sendBeam(sl, sp, eye.add(look.scale(0.5)).add(0, -0.1, 0), hitPoint, 0xFFE680, 0.045f, 180);
		if (hitMob != null) {
			hitMob.hurtServer(sl, sl.damageSources().playerAttack(sp), BASE_DAMAGE);
			sl.sendParticles(ParticleTypes.CRIT, hitPoint.x, hitPoint.y, hitPoint.z, 8, 0.15, 0.15, 0.15, 0.1);
		} else if (blockHit.getType() == HitResult.Type.BLOCK) {
			sl.sendParticles(ParticleTypes.SMOKE, hitPoint.x, hitPoint.y, hitPoint.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
	}

	private void performCoinRicochet(ServerLevel sl, ServerPlayer sp, Vec3 startPos, TossedCoinEntity firstCoin) {
		Vec3 beamStart = startPos.add(sp.getLookAngle().scale(0.45)).add(0, -0.1, 0);
		Vec3 coinPos = firstCoin.position().add(0.0, 0.15, 0.0);
		TrickWeapons.sendBeam(sl, sp, beamStart, coinPos, 0xFFD83B, 0.085f, 380);

		float totalMult = firstCoin.damageMultiplier();
		int maxDenom = firstCoin.chipValue();
		int chainCount = 1;
		Set<Integer> visited = new HashSet<>();
		visited.add(firstCoin.getId());

		// Spark burst & jackpot chime on coin impact!
		spawnCoinPingFx(sl, coinPos, maxDenom);

		// Chain through any other airborne coins within 18 blocks for ULTRAKILL multi-coin combos!
		Vec3 curPos = coinPos;
		while (chainCount < 4) {
			final Vec3 anchor = curPos;
			TossedCoinEntity nextCoin = sl.getEntitiesOfClass(TossedCoinEntity.class, new AABB(anchor, anchor).inflate(18.0),
							c -> c.isAlive() && !visited.contains(c.getId()))
					.stream()
					.min(Comparator.comparingDouble(c -> c.position().distanceToSqr(anchor)))
					.orElse(null);
			if (nextCoin == null || !nextCoin.tryConsume()) {
				break;
			}
			visited.add(nextCoin.getId());
			Vec3 nextPos = nextCoin.position().add(0.0, 0.15, 0.0);
			TrickWeapons.sendBeam(sl, sp, curPos, nextPos, 0xFFEE55, 0.095f, 440);
			spawnCoinPingFx(sl, nextPos, nextCoin.chipValue());
			totalMult += nextCoin.damageMultiplier() * 0.65f;
			maxDenom = Math.max(maxDenom, nextCoin.chipValue());
			chainCount++;
			curPos = nextPos;
		}

		// Auto-ricochet straight into the nearest enemy!
		final Vec3 finalOrigin = curPos;
		List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class,
				new AABB(finalOrigin, finalOrigin).inflate(RICOCHET_RANGE),
				e -> e != sp && e.isAlive() && !e.isSpectator());

		LivingEntity target = candidates.stream()
				.filter(e -> e instanceof Enemy)
				.min(Comparator.comparingDouble(e -> e.position().distanceToSqr(finalOrigin)))
				.orElseGet(() -> candidates.stream()
						.filter(e -> !(e instanceof Player))
						.min(Comparator.comparingDouble(e -> e.position().distanceToSqr(finalOrigin)))
						.orElse(null));

		if (target != null) {
			Vec3 targetPos = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
			float critDmg = BASE_DAMAGE * totalMult;
			target.hurtServer(sl, sl.damageSources().playerAttack(sp), critDmg);
			target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0));

			TrickWeapons.sendBeam(sl, sp, finalOrigin, targetPos, 0xFFE033, 0.12f, 480);
			sl.sendParticles(ParticleTypes.CRIT, targetPos.x, targetPos.y, targetPos.z, 20, 0.35, 0.35, 0.35, 0.18);
			sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, targetPos.x, targetPos.y, targetPos.z,
					maxDenom >= 100 ? 28 : 12, 0.35, 0.4, 0.35, 0.25);
			sl.playSound(null, targetPos.x, targetPos.y, targetPos.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.1f, 1.25f);
			if (maxDenom >= 100 || chainCount >= 2) {
				sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0f, 1.4f);
			}
			sp.sendOverlayMessage(Component.translatable(
					chainCount > 1 ? "message.tomyen.coin_toss_pistol.chain_ricochet" : "message.tomyen.coin_toss_pistol.ricochet",
					chainCount, maxDenom, String.format("%.1f", totalMult), String.format("%.1f", critDmg))
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		} else {
			// No enemy nearby: dazzling skyward gold spark burst
			Vec3 skyEnd = finalOrigin.add(0, 8.0, 0);
			TrickWeapons.sendBeam(sl, sp, finalOrigin, skyEnd, 0xFFE033, 0.08f, 340);
		}
	}

	private void spawnCoinPingFx(ServerLevel sl, Vec3 pos, int denom) {
		sl.playSound(null, pos.x, pos.y, pos.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.1f, 2.0f);
		sl.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55f, 2.0f);
		sl.sendParticles(ParticleTypes.WAX_ON, pos.x, pos.y, pos.z, 14, 0.25, 0.25, 0.25, 0.12);
		if (denom >= 100) {
			sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y, pos.z, 18, 0.3, 0.3, 0.3, 0.2);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Trick Flip", "SHIFT + RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Flip a spinning Casino Chip into the air (free ",
				SkyblockTooltip.hl("$1", ChatFormatting.GOLD), " house coin if empty).");
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Ricochet Shot", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Fire a ", SkyblockTooltip.hl("9", ChatFormatting.RED),
				" dmg hitscan shot. Grazing a mid-air coin auto-ricochets a ",
				SkyblockTooltip.hl("1.5x–4x", ChatFormatting.GOLD), " crit beam!");
		SkyblockTooltip.cooldown(tooltip, "0.3s");
	}
}
