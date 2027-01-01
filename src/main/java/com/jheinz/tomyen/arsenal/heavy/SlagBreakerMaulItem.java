package com.jheinz.tomyen.arsenal.heavy;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Slag-Breaker Maul (Magmasteel): oversized molten-core furnace warhammer.
 * <ul>
 * <li><b>Left-Click:</b> Heavy sweeping molten melee strike that ignites targets and cleaves nearby foes in a fiery arc.
 * <li><b>Hold Right-Click:</b> Builds a 3-stage molten charge (12 / 28 / 46 ticks) with rising ember/lava particles and
 * escalating pitch cues; release to unleash a massive molten ground slam shockwave with AoE knockback, fire, and
 * bonus damage scaling by charge stage (1 / 2 / 3).
 * </ul>
 */
public class SlagBreakerMaulItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "HAMMER";
	}
	public static final int STAGE_1_TICKS = 12;
	public static final int STAGE_2_TICKS = 28;
	public static final int STAGE_3_TICKS = 46;
	private static final int MOLTEN_ORANGE = 0xFF6B1A;
	private static final int MOLTEN_GOLD = 0xFFD24C;

	public SlagBreakerMaulItem(Properties properties) {
		super(properties);
	}

	/** Returns current molten charge stage (0..3) for a given hold duration in ticks. */
	public static int chargeStage(int ticksHeld) {
		if (ticksHeld >= STAGE_3_TICKS) return 3;
		if (ticksHeld >= STAGE_2_TICKS) return 2;
		if (ticksHeld >= STAGE_1_TICKS) return 1;
		return 0;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		target.igniteForSeconds(5.0f);
		level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 10, 0.35, 0.35, 0.35, 0.06);
		level.sendParticles(ParticleTypes.LAVA, target.getX(), target.getY(0.5), target.getZ(), 4, 0.25, 0.25, 0.25, 0.04);

		// Heavy sweeping molten cleave on nearby foes around the primary target.
		if (attacker instanceof Player player) {
			float sweepDmg = Math.max(4.5f, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.52f);
			AABB sweepBox = target.getBoundingBox().inflate(2.4, 0.75, 2.4);
			Vec3 look = HeavyWeapons.flatLook(player);
			DamageSource source = level.damageSources().playerAttack(player);
			boolean cleaved = false;
			for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, sweepBox,
					e -> e != target && HeavyWeapons.canHit(player, e))) {
				if (other.distanceToSqr(target) > 7.5) {
					continue;
				}
				if (other.hurtServer(level, source, sweepDmg)) {
					other.igniteForSeconds(4.0f);
					other.push(look.x * 0.45, 0.22, look.z * 0.45);
					other.syncVelocity = true;
					level.sendParticles(ParticleTypes.FLAME, other.getX(), other.getY(0.5), other.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
					cleaved = true;
				}
			}
			if (cleaved) {
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.55), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
				level.playSound(null, target.getX(), target.getY(), target.getZ(),
						SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 0.65f);
			}
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
			return InteractionResult.PASS;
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
		return ItemUseAnimation.TRIDENT;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		int ticks = getUseDuration(stack, user) - ticksRemaining;
		int stage = chargeStage(ticks);

		// Stage transition audio + actionbar cues
		if (ticks == STAGE_1_TICKS || ticks == STAGE_2_TICKS || ticks == STAGE_3_TICKS) {
			float pitch = stage == 1 ? 0.85f : stage == 2 ? 1.2f : 1.6f;
			server.playSound(null, user.getX(), user.getY(), user.getZ(),
					stage == 3 ? SoundEvents.ANVIL_LAND : SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
					stage == 3 ? 0.7f : 0.85f, pitch);
			if (stage == 3) {
				server.playSound(null, user.getX(), user.getY(), user.getZ(),
						SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 1.35f);
			}
			// Burst ring of embers on stage lock-in
			int ringPts = 8 + stage * 6;
			double r = 0.8 + stage * 0.35;
			for (int i = 0; i < ringPts; i++) {
				double a = 2.0 * Math.PI * i / ringPts;
				server.sendParticles(stage == 3 ? ParticleTypes.LAVA : ParticleTypes.FLAME,
						user.getX() + Math.cos(a) * r, user.getY() + 0.9, user.getZ() + Math.sin(a) * r,
						1, 0.05, 0.15, 0.05, 0.04);
			}
			if (user instanceof ServerPlayer sp) {
				ChatFormatting color = stage == 3 ? ChatFormatting.RED : stage == 2 ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
				sp.sendOverlayMessage(Component.translatable("message.tomyen.slag_breaker_maul.stage_" + stage).withStyle(color));
			}
		}

		// Continuous rising ember & lava heat trail while charging
		if (ticks % 2 == 0) {
			double angle = ticks * 0.45;
			double rad = 0.75 + stage * 0.25;
			double px = user.getX() + Math.cos(angle) * rad;
			double pz = user.getZ() + Math.sin(angle) * rad;
			server.sendParticles(ParticleTypes.FLAME, px, user.getY() + 0.5 + (ticks % 10) * 0.1, pz, 1 + stage, 0.12, 0.15, 0.12, 0.02);
			if (stage >= 2) {
				server.sendParticles(ParticleTypes.LAVA, user.getX(), user.getY() + 1.1, user.getZ(), stage - 1, 0.45, 0.25, 0.45, 0.05);
			}
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
		int ticks = getUseDuration(stack, user) - remainingTime;
		int stage = chargeStage(ticks);
		if (!(user instanceof Player player) || stage <= 0) {
			return false;
		}
		if (level instanceof ServerLevel server) {
			moltenSlam(server, player, stage);
			stack.hurtAndBreak(2 + stage, player, EquipmentSlot.MAINHAND);
		}
		player.getCooldowns().addCooldown(stack, 30 + stage * 15);
		if (!level.isClientSide()) {
			player.swing(InteractionHand.MAIN_HAND, stack.getAttackAnimation(), true);
		}
		return true;
	}

	private static void moltenSlam(ServerLevel level, Player player, int stage) {
		double radius = switch (stage) {
			case 1 -> 3.6;
			case 2 -> 5.2;
			default -> 6.8;
		};
		float baseDamage = switch (stage) {
			case 1 -> 10.0f;
			case 2 -> 16.5f;
			default -> 24.0f;
		};
		float burnSeconds = switch (stage) {
			case 1 -> 4.0f;
			case 2 -> 6.5f;
			default -> 9.0f;
		};

		Vec3 look = HeavyWeapons.flatLook(player);
		Vec3 impact = player.position().add(look.scale(1.4));
		AABB box = new AABB(impact.x - radius, impact.y - 1.5, impact.z - radius,
				impact.x + radius, impact.y + 2.5, impact.z + radius);
		DamageSource source = level.damageSources().playerAttack(player);

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> HeavyWeapons.canHit(player, e))) {
			Vec3 away = new Vec3(target.getX() - impact.x, 0.0, target.getZ() - impact.z);
			double dist = away.length();
			if (dist > radius + target.getBbWidth() * 0.5) {
				continue;
			}
			float falloff = (float) (1.0 - 0.35 * Mth.clamp(dist / radius, 0.0, 1.0));
			if (target.hurtServer(level, source, baseDamage * falloff)) {
				target.igniteForSeconds(burnSeconds);
				Vec3 dir = dist > 1.0e-3 ? away.scale(1.0 / dist) : look;
				double knock = (0.55 + 0.38 * stage) * falloff;
				target.push(dir.x * knock, 0.35 + 0.16 * stage, dir.z * knock);
				target.syncVelocity = true;
			}
		}

		// Dramatic molten ground-slam shockwave rings
		BlockPos groundPos = BlockPos.containing(impact.x, impact.y - 0.5, impact.z);
		BlockState groundState = level.getBlockState(groundPos);
		BlockParticleOption debris = groundState.isAir() ? null : new BlockParticleOption(ParticleTypes.BLOCK, groundState);
		DustParticleOptions slagOrange = new DustParticleOptions(MOLTEN_ORANGE, 1.5f);
		DustParticleOptions slagGold = new DustParticleOptions(MOLTEN_GOLD, 1.2f);

		for (double r = 1.0; r <= radius; r += 1.1) {
			int pts = (int) (r * 8);
			for (int i = 0; i < pts; i++) {
				double a = 2.0 * Math.PI * i / pts;
				double x = impact.x + Math.cos(a) * r;
				double z = impact.z + Math.sin(a) * r;
				if (debris != null && i % 2 == 0) {
					level.sendParticles(debris, x, impact.y + 0.15, z, 2, 0.12, 0.08, 0.12, 0.18);
				}
				level.sendParticles(i % 2 == 0 ? slagOrange : slagGold, x, impact.y + 0.25, z, 1, 0.08, 0.12, 0.08, 0.0);
				if (i % 3 == 0) {
					level.sendParticles(ParticleTypes.FLAME, x, impact.y + 0.35, z, 1, 0.08, 0.15, 0.08, 0.07);
				}
			}
		}
		level.sendParticles(ParticleTypes.LAVA, impact.x, impact.y + 0.4, impact.z, 10 + stage * 12, radius * 0.35, 0.25, radius * 0.35, 0.12);
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.4, impact.z, stage, radius * 0.2, 0.15, radius * 0.2, 0.0);

		level.playSound(null, impact.x, impact.y, impact.z,
				stage >= 2 ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND,
				SoundSource.PLAYERS, 1.15f, 0.72f + 0.12f * stage);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.65f + 0.15f * stage, 0.75f);
		level.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 0.9f);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Molten Slam", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Charge up to ", SkyblockTooltip.hl("Stage 3", ChatFormatting.GOLD),
				", then release for a fiery ground slam shockwave.");
		SkyblockTooltip.cooldown(tooltip, "2.3s–3.8s");
	}
}
