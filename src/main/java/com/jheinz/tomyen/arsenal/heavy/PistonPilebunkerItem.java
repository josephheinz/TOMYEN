package com.jheinz.tomyen.arsenal.heavy;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Piston Pilebunker (Steel / Copper Pneumatic): arm-mounted industrial hydraulic spike ram.
 * <ul>
 * <li><b>Left-Click:</b> Fast, heavy hydraulic jabs with crisp pneumatic steam puffs.
 * <li><b>Right-Click:</b> Fires an explosive pneumatic armor-piercing punch — high burst damage (physical +
 * armor-piercing spike damage), huge knockback, shield-break, billowing steam cloud, and a short pneumatic vent
 * cooldown.
 * </ul>
 */
public class PistonPilebunkerItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "PILEBUNKER";
	}
	public static final double PUNCH_REACH = 4.2;
	public static final float PHYSICAL_BURST_DAMAGE = 12.0f;
	public static final float ARMOR_PIERCE_DAMAGE = 6.5f;
	public static final double PUNCH_KNOCKBACK = 2.1;
	public static final int VENT_COOLDOWN_TICKS = 36;
	private static final int VENT_STEAM_TICKS = 14;

	private static final Map<UUID, Integer> VENTING = new HashMap<>();

	public PistonPilebunkerItem(Properties properties) {
		super(properties);
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY(0.55), target.getZ(), 5, 0.25, 0.2, 0.25, 0.05);
		level.playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.55f, 1.35f);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			firePneumaticPunch(server, player, stack);
			stack.hurtAndBreak(3, player, EquipmentSlot.MAINHAND);
			VENTING.put(player.getUUID(), VENT_STEAM_TICKS);
		}
		player.getCooldowns().addCooldown(stack, VENT_COOLDOWN_TICKS);
		if (!level.isClientSide()) {
			player.swing(InteractionHand.MAIN_HAND, stack.getAttackAnimation(), true);
		}
		return InteractionResult.SUCCESS;
	}

	private static void firePneumaticPunch(ServerLevel level, Player player, ItemStack stack) {
		Vec3 look = player.getLookAngle().normalize();
		Vec3 flat = HeavyWeapons.flatLook(player);
		Vec3 eye = player.getEyePosition();

		// Short violent forward hydraulic lunge
		player.push(flat.x * 0.42, 0.06, flat.z * 0.42);
		player.syncVelocity = true;

		// Narrow, high-impact piston ram corridor straight ahead
		AABB corridor = player.getBoundingBox().expandTowards(look.scale(PUNCH_REACH)).inflate(0.95, 0.55, 0.95);
		DamageSource physical = level.damageSources().playerAttack(player);
		DamageSource armorPierce = level.damageSources().sonicBoom(player);

		int hits = 0;
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, corridor, e -> HeavyWeapons.canHit(player, e))) {
			Vec3 toTarget = target.getEyePosition().subtract(eye);
			double along = toTarget.dot(look);
			if (along < -0.4 || along > PUNCH_REACH + target.getBbWidth()) {
				continue;
			}
			Vec3 closest = eye.add(look.scale(Math.max(0.0, Math.min(PUNCH_REACH, along))));
			double perpSq = target.getBoundingBox().inflate(0.55).distanceToSqr(closest);
			if (perpSq > 1.35 * 1.35) {
				continue;
			}

			// Explicit Shield-Break before impact!
			if (target.isBlocking() || target.getUseItem().is(Items.SHIELD)) {
				ItemStack shield = target.getUseItem();
				target.stopUsingItem();
				if (target instanceof Player blockedPlayer && !shield.isEmpty()) {
					blockedPlayer.getCooldowns().addCooldown(shield, 120);
				}
				level.playSound(null, target.getX(), target.getY(), target.getZ(),
						SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1.2f, 0.9f);
			}

			// Physical hit + Armor-Piercing hydraulic spike penetration!
			target.hurtServer(level, physical, PHYSICAL_BURST_DAMAGE);
			if (target.isAlive()) {
				target.damageCooldownTime = 0;
				target.hurtServer(level, armorPierce, ARMOR_PIERCE_DAMAGE);
			}

			// Massive pneumatic knockback
			target.push(flat.x * PUNCH_KNOCKBACK, 0.45, flat.z * PUNCH_KNOCKBACK);
			target.syncVelocity = true;

			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.55), target.getZ(), 18, 0.35, 0.35, 0.35, 0.32);
			level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(0.5), target.getZ(), 1, 0.1, 0.1, 0.1, 0.0);
			hits++;
		}

		// Explosive pressurized steam jet & side vent cloud!
		for (double d = 0.8; d <= PUNCH_REACH; d += 0.55) {
			Vec3 pt = eye.add(look.scale(d));
			level.sendParticles(ParticleTypes.CLOUD, pt.x, pt.y - 0.15, pt.z, 3, 0.22, 0.22, 0.22, 0.08);
			level.sendParticles(ParticleTypes.POOF, pt.x, pt.y - 0.15, pt.z, 2, 0.18, 0.18, 0.18, 0.05);
		}
		Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
		Vec3 ventPos = eye.add(look.scale(0.8)).add(0.0, -0.25, 0.0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, ventPos.x + right.x * 0.6, ventPos.y, ventPos.z + right.z * 0.6, 8, 0.25, 0.2, 0.25, 0.05);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, ventPos.x - right.x * 0.6, ventPos.y, ventPos.z - right.z * 0.6, 8, 0.25, 0.2, 0.25, 0.05);

		// Heavy hydraulic firing boom + steam hiss
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.3f, 0.55f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.85f, 1.35f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.9f, 1.25f);

		if (hits > 0 && player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.piston_pilebunker.pierce", hits)
					.withStyle(ChatFormatting.GOLD));
		}
	}

	static void tick(ServerLevel level) {
		Iterator<Map.Entry<UUID, Integer>> it = VENTING.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Integer> entry = it.next();
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
			if (player == null || player.level() != level) {
				continue;
			}
			int remaining = entry.getValue() - 1;
			if (remaining <= 0) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.55f, 1.15f);
				it.remove();
				continue;
			}
			entry.setValue(remaining);
			if (remaining % 3 == 0) {
				Vec3 pos = player.getEyePosition().add(player.getLookAngle().scale(0.65)).add(0.0, -0.3, 0.0);
				level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 2, 0.25, 0.15, 0.25, 0.04);
			}
		}
	}

	static void clear() {
		VENTING.clear();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Hydraulic Punch", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Explosive blast dealing ",
				SkyblockTooltip.hl("12", ChatFormatting.RED), " physical + ",
				SkyblockTooltip.hl("6.5", ChatFormatting.GOLD), " armor-pierce dmg, breaking shields.");
		SkyblockTooltip.cooldown(tooltip, "1.8s");
	}
}
