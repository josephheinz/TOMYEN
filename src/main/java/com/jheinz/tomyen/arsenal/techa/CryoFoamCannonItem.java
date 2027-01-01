package com.jheinz.tomyen.arsenal.techa;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Cryo-Foam Cannon (Froststeel / Industry): pressurized twin-tank freeze-foam launcher. Click or hold Right-Click to
 * spray glowing icy-cyan cryo-foam globs that freeze targets solid ({@link TechWeaponsA#CRYO_FROZEN}); follow-up
 * attacks shatter the ice for 2.5× burst damage and an ice-shard AoE.
 */
public class CryoFoamCannonItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "CANNON";
	}
	private static final int SPRAY_INTERVAL = 3;
	private static final double SPEED = 1.45;
	private static final DustParticleOptions MUZZLE_FROST = new DustParticleOptions(0xA6F8FF, 0.9f);

	public CryoFoamCannonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			sprayBurst(server, player, stack, hand);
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
		if (elapsed > 0 && elapsed % SPRAY_INTERVAL == 0) {
			sprayBurst(server, player, stack, player.getUsedItemHand());
		}
	}

	private void sprayBurst(ServerLevel level, Player player, ItemStack stack, InteractionHand hand) {
		Vec3 muzzle = TechWeaponsA.muzzlePos(player);
		Vec3 look = player.getViewVector(1.0f);

		for (int i = 0; i < 2; i++) {
			CryoFoamEntity glob = new CryoFoamEntity(level, player, muzzle);
			double sx = (level.getRandom().nextDouble() - 0.5) * 0.14;
			double sy = (level.getRandom().nextDouble() - 0.5) * 0.10;
			double sz = (level.getRandom().nextDouble() - 0.5) * 0.14;
			glob.setDeltaMovement(look.scale(SPEED).add(sx, sy + 0.04, sz));
			level.addFreshEntity(glob);
		}

		level.sendParticles(MUZZLE_FROST, muzzle.x, muzzle.y, muzzle.z, 4, 0.12, 0.12, 0.12, 0.04);
		level.sendParticles(ParticleTypes.SNOWFLAKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.1, 0.1, 0.1, 0.06);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.45f, 1.55f + level.getRandom().nextFloat() * 0.25f);

		if (level.getGameTime() % 6 == 0) {
			EquipmentSlot slot = hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
			stack.hurtAndBreak(1, player, slot);
		}
		player.awardStat(Stats.ITEM_USED.get(this));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Cryo Spray", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Spray cryo-foam globs that ", SkyblockTooltip.hl("freeze", ChatFormatting.AQUA),
				" foes solid. Striking frozen foes shatters for ",
				SkyblockTooltip.hl("2.5x", ChatFormatting.GOLD), " dmg + ice-shard AoE!");
	}
}
