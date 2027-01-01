package com.jheinz.tomyen.arsenal.trick;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Grave-Harvester Scythe (Soul Steel War Scythe):
 * <ul>
 *   <li><b>Passive</b>: Killing mobs traps <b>Souls</b> (0..10) in the hanging soul censer.</li>
 *   <li><b>Right-Click</b> (1 Soul): Unleashes homing spectral soul wisps ({@link SoulWispProjectileEntity}) at nearby enemies.</li>
 *   <li><b>Shift+Right-Click</b> (3 Souls): Burns 3 souls for a wide 360&deg; spectral harvesting cleave that heals you!</li>
 * </ul>
 */
public class GraveHarvesterScytheItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "SCYTHE";
	}
	public static final int MAX_SOULS = 10;
	private static final int CLEAVE_COST = 3;

	public GraveHarvesterScytheItem(Properties properties) {
		super(properties);
	}

	public static int souls(ItemStack stack) {
		return Math.clamp(stack.getOrDefault(TrickWeapons.STORED_SOULS, 0), 0, MAX_SOULS);
	}

	public static void addSouls(ServerLevel sl, ServerPlayer sp, ItemStack stack, int amount) {
		int cur = souls(stack);
		int next = Math.min(MAX_SOULS, cur + amount);
		if (next == cur) {
			return;
		}
		stack.set(TrickWeapons.STORED_SOULS, next);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.7f, 1.35f);
		sl.sendParticles(ParticleTypes.SOUL, sp.getX(), sp.getY() + 1.1, sp.getZ(), 5, 0.35, 0.35, 0.35, 0.04);
		sp.sendOverlayMessage(Component.translatable("message.tomyen.grave_harvester_scythe.souls", next, MAX_SOULS)
				.withStyle(ChatFormatting.AQUA));
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		// Small siphon chance on heavy hits so boss fights can also build souls
		if (attacker instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl && sl.getRandom().nextFloat() < 0.20f) {
			addSouls(sl, sp, stack, 1);
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;
		int cur = souls(stack);

		if (sp.isShiftKeyDown()) {
			if (cur < CLEAVE_COST && !sp.isCreative()) {
				sp.sendOverlayMessage(Component.translatable("message.tomyen.grave_harvester_scythe.need_souls", CLEAVE_COST, cur)
						.withStyle(ChatFormatting.DARK_AQUA));
				return InteractionResult.FAIL;
			}
			if (!sp.isCreative()) {
				stack.set(TrickWeapons.STORED_SOULS, cur - CLEAVE_COST);
			}
			performHarvestCleave(sl, sp, stack, hand);
			return InteractionResult.SUCCESS;
		}

		if (cur < 1 && !sp.isCreative()) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.grave_harvester_scythe.empty")
					.withStyle(ChatFormatting.DARK_AQUA));
			return InteractionResult.FAIL;
		}
		if (!sp.isCreative()) {
			stack.set(TrickWeapons.STORED_SOULS, cur - 1);
		}

		int count = cur >= 6 ? 3 : 2;
		Vec3 eye = sp.getEyePosition();
		Vec3 look = sp.getLookAngle();
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		if (right.lengthSqr() > 1.0e-5) {
			right = right.normalize();
		}
		for (int i = 0; i < count; i++) {
			double spread = (i - (count - 1) * 0.5) * 0.42;
			Vec3 start = eye.add(look.scale(0.6)).add(right.scale(spread)).add(0.0, 0.15, 0.0);
			Vec3 dir = look.add(right.scale(spread * 0.55)).add(0.0, 0.12, 0.0);
			sl.addFreshEntity(new SoulWispProjectileEntity(sl, sp, start, dir));
		}

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0f, 1.15f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.45f);
		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 12);
		stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		sp.sendOverlayMessage(Component.translatable("message.tomyen.grave_harvester_scythe.souls", souls(stack), MAX_SOULS)
				.withStyle(ChatFormatting.AQUA));
		return InteractionResult.SUCCESS;
	}

	private void performHarvestCleave(ServerLevel sl, ServerPlayer sp, ItemStack stack, InteractionHand hand) {
		double radius = 5.5;
		AABB box = sp.getBoundingBox().inflate(radius, 1.8, radius);
		int hits = 0;
		for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != sp && e.isAlive() && !e.isSpectator())) {
			if (mob.distanceTo(sp) > radius + 0.5) {
				continue;
			}
			mob.hurtServer(sl, sl.damageSources().indirectMagic(sp, sp), 12.5f);
			Vec3 away = mob.position().subtract(sp.position());
			if (away.lengthSqr() > 1.0e-4) {
				away = away.normalize();
				mob.push(away.x * 0.7, 0.3, away.z * 0.7);
			}
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(),
					10, 0.25, 0.35, 0.25, 0.06);
			hits++;
		}

		float heal = Math.min(12.0f, Math.max(4.0f, hits * 2.5f));
		sp.heal(heal);

		// Wide glowing cyan spectral cleave ring!
		double cy = sp.getY() + 1.0;
		for (int i = 0; i < 28; i++) {
			double ang = (Math.PI * 2.0 * i) / 28.0;
			double px = sp.getX() + Math.cos(ang) * (radius * 0.8);
			double pz = sp.getZ() + Math.sin(ang) * (radius * 0.8);
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, cy, pz, 2, 0.1, 0.1, 0.1, 0.03);
			if (i % 4 == 0) {
				sl.sendParticles(ParticleTypes.SWEEP_ATTACK, px, cy, pz, 1, 0, 0, 0, 0);
			}
		}

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.85f, 1.35f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1f, 0.8f);
		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 24);
		stack.hurtAndBreak(2, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		sp.sendOverlayMessage(Component.translatable("message.tomyen.grave_harvester_scythe.cleave",
				String.format("%.1f", heal), souls(stack), MAX_SOULS).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		int cur = souls(stack);
		SkyblockTooltip.status(tooltip, "Trapped Souls", cur + " / " + MAX_SOULS, ChatFormatting.AQUA);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Soul Wisps", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Unleash homing spectral wisps at nearby foes. Kills trap Souls.");
		SkyblockTooltip.cost(tooltip, "Soul Cost", "1 Soul", ChatFormatting.AQUA);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Harvesting Cleave", "SHIFT + RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "360° spectral scythe cleave that ",
				SkyblockTooltip.hl("heals", ChatFormatting.GREEN), " you on hit.");
		SkyblockTooltip.cost(tooltip, "Soul Cost", CLEAVE_COST + " Souls", ChatFormatting.AQUA);
	}
}
