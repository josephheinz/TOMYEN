package com.jheinz.tomyen.arsenal.trick;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Switch-Glaive (Fae Silver / Steel Dual-Form Transforming Weapon):
 * <ul>
 *   <li><b>Sabre Mode</b>: Rapid curved blade (8.0 dmg, 2.2 atk/s).</li>
 *   <li><b>Glaive Mode</b>: Sweeping long-reach polearm (11.5 dmg, 1.15 atk/s, +2.25 melee reach).</li>
 *   <li><b>Right-Click</b>: Snap-transforms between Sabre &harr; Glaive with a metallic fae chime AND performs an immediate <b>Transform Flourish</b> (spinning AoE cleave + dash step)!</li>
 * </ul>
 */
public class SwitchGlaiveItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GLAIVE";
	}
	public SwitchGlaiveItem(Properties properties) {
		super(properties);
	}

	public static boolean isGlaiveMode(ItemStack stack) {
		return Boolean.TRUE.equals(stack.get(TrickWeapons.GLAIVE_MODE));
	}

	public static ItemAttributeModifiers sabreAttributes() {
		return ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE,
						new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 7.0, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED,
						new AttributeModifier(BASE_ATTACK_SPEED_ID, -1.8, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.build();
	}

	public static ItemAttributeModifiers glaiveAttributes() {
		return ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE,
						new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 10.5, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED,
						new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.85, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ENTITY_INTERACTION_RANGE,
						new AttributeModifier(MyMod.id("switch_glaive_reach"), 2.25, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.build();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;

		boolean toGlaive = !isGlaiveMode(stack);
		if (toGlaive) {
			stack.set(TrickWeapons.GLAIVE_MODE, true);
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, glaiveAttributes());
		} else {
			stack.remove(TrickWeapons.GLAIVE_MODE);
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, sabreAttributes());
		}

		// Transform Flourish: forward lunge + spinning 360-degree fae silver AoE cleave!
		Vec3 look = sp.getLookAngle();
		Vec3 horiz = new Vec3(look.x, 0.0, look.z);
		if (horiz.lengthSqr() > 1.0e-5) {
			horiz = horiz.normalize();
		}
		double dashSpeed = toGlaive ? 0.58 : 0.72;
		sp.setDeltaMovement(sp.getDeltaMovement().x * 0.3 + horiz.x * dashSpeed,
				Math.max(sp.getDeltaMovement().y, 0.16),
				sp.getDeltaMovement().z * 0.3 + horiz.z * dashSpeed);
		sp.syncVelocity = true;

		double radius = toGlaive ? 4.2 : 3.2;
		float flourishDmg = toGlaive ? 8.5f : 6.5f;
		AABB area = sp.getBoundingBox().inflate(radius, 1.4, radius);
		int hits = 0;
		for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, area,
				e -> e != sp && e.isAlive() && !e.isSpectator())) {
			if (mob.distanceTo(sp) > radius + 0.5) {
				continue;
			}
			mob.hurtServer(sl, sl.damageSources().playerAttack(sp), flourishDmg);
			Vec3 away = mob.position().subtract(sp.position());
			if (away.lengthSqr() > 1.0e-4) {
				away = away.normalize();
				mob.push(away.x * (toGlaive ? 0.65 : 0.4), 0.25, away.z * (toGlaive ? 0.65 : 0.4));
			}
			hits++;
		}

		// Spinning ring of fae cyan sparks + sweep attack particles
		double cy = sp.getY() + 1.05;
		for (int i = 0; i < 16; i++) {
			double ang = (Math.PI * 2.0 * i) / 16.0;
			double px = sp.getX() + Math.cos(ang) * (radius * 0.75);
			double pz = sp.getZ() + Math.sin(ang) * (radius * 0.75);
			sl.sendParticles(ParticleTypes.GLOW, px, cy, pz, 1, 0.05, 0.05, 0.05, 0.02);
			if (i % 4 == 0) {
				sl.sendParticles(ParticleTypes.SWEEP_ATTACK, px, cy, pz, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9f,
				toGlaive ? 1.15f : 1.65f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.95f,
				toGlaive ? 0.9f : 1.35f);
		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 12);
		if (hits > 0) {
			stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}

		sp.sendOverlayMessage(Component.translatable(
				toGlaive ? "message.tomyen.switch_glaive.glaive" : "message.tomyen.switch_glaive.sabre")
				.withStyle(ChatFormatting.AQUA));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		boolean glaive = isGlaiveMode(stack);
		SkyblockTooltip.status(tooltip, "Active Form", glaive ? "Glaive (Long Reach)" : "Sabre (Rapid Slash)", ChatFormatting.AQUA);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Transform Flourish", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Snap-shift between Sabre (",
				SkyblockTooltip.hl("8", ChatFormatting.RED), " dmg, fast) & Glaive (",
				SkyblockTooltip.hl("11.5", ChatFormatting.RED), " dmg, ",
				SkyblockTooltip.hl("+2.25m", ChatFormatting.GREEN), " reach) with an AoE dash.");
		SkyblockTooltip.cooldown(tooltip, "0.6s");
	}
}
