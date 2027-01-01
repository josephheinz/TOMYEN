package com.jheinz.tomyen.arsenal.trick;

import java.util.HashMap;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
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

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Pogo-Lance (Industrial Pneumatic Blast-Hammer):
 * <ul>
 *   <li><b>Airborne Right-Click</b> (or downward aerial strike): Triggers a downward blast-hammer slam that bounces you sky-high, deals shockwave AoE beneath you, and resets fall damage for chaining aerial pogo slams!</li>
 *   <li><b>Grounded Right-Click</b>: Fires the pneumatic recoil spring for an instant launch hop into the air.</li>
 * </ul>
 */
public class PogoLanceItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "POLEARM";
	}
	private static final double INSTANT_SLAM_HEIGHT = 4.2;
	private static final double SHOCKWAVE_RADIUS = 4.6;

	private static final class DiveState {
		int ticksLeft;
		int chainCount;
		long lastBounceTick;
	}

	private static final Map<UUID, DiveState> STATES = new HashMap<>();

	public PogoLanceItem(Properties properties) {
		super(properties);
	}

	static void clear() {
		STATES.clear();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;

		if (sp.onGround()) {
			// Grounded pneumatic spring-hop to launch straight into an aerial pogo chain!
			Vec3 look = sp.getLookAngle();
			Vec3 horiz = new Vec3(look.x, 0.0, look.z);
			if (horiz.lengthSqr() > 1.0e-5) {
				horiz = horiz.normalize().scale(0.32);
			}
			sp.setDeltaMovement(sp.getDeltaMovement().x + horiz.x, 0.72, sp.getDeltaMovement().z + horiz.z);
			sp.syncVelocity = true;
			sp.resetFallDistance();
			sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.9f, 1.35f);
			sl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.1, sp.getZ(), 10, 0.35, 0.05, 0.35, 0.08);
			sp.getCooldowns().addCooldown(stack, 10);
			return InteractionResult.SUCCESS;
		}

		// Airborne! Check if ground or an enemy is right beneath us for an INSTANT Pogo Blast,
		// otherwise engage high-speed Pneumatic Dive that auto-blasts on impact!
		if (hasTargetBeneath(sl, sp, INSTANT_SLAM_HEIGHT)) {
			triggerPogoBlast(sl, sp, stack, hand);
		} else {
			DiveState state = STATES.computeIfAbsent(sp.getUUID(), k -> new DiveState());
			state.ticksLeft = 45;
			sp.setDeltaMovement(sp.getDeltaMovement().x * 0.65, -1.35, sp.getDeltaMovement().z * 0.65);
			sp.syncVelocity = true;
			sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.95f, 0.85f);
			sl.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 0.4, sp.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
			sp.getCooldowns().addCooldown(stack, 8);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		// Downward aerial melee strike also bounces you sky-high & resets fall damage!
		if (attacker instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl
				&& !sp.onGround() && sp.getXRot() > 22.0f) {
			triggerPogoBlast(sl, sp, stack, InteractionHand.MAIN_HAND);
		}
	}

	/** Called every server level tick to auto-detonate active Pneumatic Dives and protect pogo chains from fall damage. */
	public static void tickLevel(ServerLevel sl) {
		for (ServerPlayer sp : sl.players()) {
			DiveState state = STATES.get(sp.getUUID());
			if (state == null) {
				continue;
			}
			// Reset chain count if player stood on ground for a beat
			if (sp.onGround() && state.ticksLeft <= 0) {
				if (sl.getGameTime() - state.lastBounceTick > 8) {
					state.chainCount = 0;
				}
				continue;
			}
			if (state.ticksLeft > 0) {
				state.ticksLeft--;
				sp.resetFallDistance();
				sl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.2, sp.getZ(), 2, 0.15, 0.05, 0.15, 0.02);
				ItemStack held = sp.getMainHandItem().is(TrickWeapons.POGO_LANCE)
						? sp.getMainHandItem()
						: (sp.getOffhandItem().is(TrickWeapons.POGO_LANCE) ? sp.getOffhandItem() : ItemStack.EMPTY);
				if (held.isEmpty()) {
					state.ticksLeft = 0;
					continue;
				}
				if (sp.onGround() || hasTargetBeneath(sl, sp, 1.9)) {
					state.ticksLeft = 0;
					triggerPogoBlast(sl, sp, held, sp.getMainHandItem() == held ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
				}
			}
		}
	}

	private static boolean hasTargetBeneath(ServerLevel sl, ServerPlayer sp, double depth) {
		Vec3 feet = sp.position();
		BlockHitResult hit = sl.clip(new ClipContext(feet.add(0, 0.2, 0), feet.add(0, -depth, 0),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return true;
		}
		AABB below = new AABB(feet.x - 1.5, feet.y - depth, feet.z - 1.5, feet.x + 1.5, feet.y + 0.5, feet.z + 1.5);
		return !sl.getEntitiesOfClass(LivingEntity.class, below, e -> e != sp && e.isAlive() && !e.isSpectator()).isEmpty();
	}

	private static void triggerPogoBlast(ServerLevel sl, ServerPlayer sp, ItemStack stack, InteractionHand hand) {
		DiveState state = STATES.computeIfAbsent(sp.getUUID(), k -> new DiveState());
		state.ticksLeft = 0;
		long now = sl.getGameTime();
		if (now - state.lastBounceTick <= 70) {
			state.chainCount = Math.min(5, state.chainCount + 1);
		} else {
			state.chainCount = 1;
		}
		state.lastBounceTick = now;

		float chainBonus = 1.0f + (state.chainCount - 1) * 0.15f;
		float blastDmg = 10.0f * chainBonus;

		Vec3 origin = sp.position();
		AABB box = new AABB(origin.x - SHOCKWAVE_RADIUS, origin.y - 4.0, origin.z - SHOCKWAVE_RADIUS,
				origin.x + SHOCKWAVE_RADIUS, origin.y + 1.8, origin.z + SHOCKWAVE_RADIUS);
		int hitCount = 0;
		for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != sp && e.isAlive() && !e.isSpectator())) {
			double dist = mob.position().distanceTo(origin);
			if (dist > SHOCKWAVE_RADIUS + 1.0) {
				continue;
			}
			float falloff = (float) Math.max(0.55, 1.0 - dist / (SHOCKWAVE_RADIUS + 2.0));
			mob.hurtServer(sl, sl.damageSources().playerAttack(sp), blastDmg * falloff);
			Vec3 away = mob.position().subtract(origin);
			Vec3 flat = new Vec3(away.x, 0.0, away.z);
			if (flat.lengthSqr() > 1.0e-4) {
				flat = flat.normalize();
			}
			mob.push(flat.x * 0.9, 0.42, flat.z * 0.9);
			hitCount++;
		}

		// Sky-high pneumatic rebound + full fall damage reset!
		Vec3 look = sp.getLookAngle();
		Vec3 horiz = new Vec3(look.x, 0.0, look.z);
		if (horiz.lengthSqr() > 1.0e-5) {
			horiz = horiz.normalize().scale(0.35);
		}
		double bounceY = Math.min(1.22, 0.96 + (state.chainCount - 1) * 0.06);
		sp.setDeltaMovement(sp.getDeltaMovement().x * 0.45 + horiz.x, bounceY, sp.getDeltaMovement().z * 0.45 + horiz.z);
		sp.syncVelocity = true;
		sp.resetFallDistance();

		sl.playSound(null, origin.x, origin.y, origin.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.85f, 1.45f);
		sl.playSound(null, origin.x, origin.y, origin.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.9f, 1.25f);
		sl.sendParticles(ParticleTypes.EXPLOSION, origin.x, origin.y, origin.z, 2, 0.4, 0.1, 0.4, 0.0);
		sl.sendParticles(ParticleTypes.FLAME, origin.x, origin.y + 0.1, origin.z, 18, 1.2, 0.15, 1.2, 0.12);
		sl.sendParticles(ParticleTypes.CLOUD, origin.x, origin.y + 0.1, origin.z, 22, 1.4, 0.15, 1.4, 0.1);

		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 10);
		stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);

		if (state.chainCount > 1 || hitCount > 0) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.pogo_lance.bounce",
					state.chainCount, String.format("%.1f", blastDmg)).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Blast Pogo", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Spring-hop from ground, or blast-slam mid-air to bounce sky-high, reset fall dmg, and unleash a ",
				SkyblockTooltip.hl("4.6m", ChatFormatting.GREEN), " shockwave.");
		SkyblockTooltip.line(tooltip, "Chain aerial bounces for ", SkyblockTooltip.hl("escalating", ChatFormatting.GOLD), " AoE damage!");
		SkyblockTooltip.cooldown(tooltip, "0.5s");
	}
}
