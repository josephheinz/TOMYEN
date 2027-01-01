package com.jheinz.tomyen.arsenal.techb;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Platform Foam Gun (Rubber / Tar): sprays pressurized amber-gold foam globs ({@link FoamGlobEntity}) that expand
 * on any cave wall, floor, or ceiling into temporary 3x3 bouncy &amp; climbable {@link FoamPlatformBlock} ledges!
 */
public class PlatformFoamGunItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GADGET";
	}
	private static final int COOLDOWN_TICKS = 10;

	public PlatformFoamGunItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			FoamGlobEntity glob = new FoamGlobEntity(serverLevel, player);
			Vec3 look = player.getLookAngle();
			glob.setPos(player.getX() + look.x * 0.65, player.getEyeY() - 0.12 + look.y * 0.45, player.getZ() + look.z * 0.65);
			glob.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.75f, 1.0f);
			serverLevel.addFreshEntity(glob);

			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.85f, 1.35f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35f, 1.7f);
			serverLevel.sendParticles(new DustParticleOptions(0xF5B53D, 1.2f),
					glob.getX(), glob.getY(), glob.getZ(), 8, 0.15, 0.15, 0.15, 0.03);

			if (!player.hasInfiniteMaterials()) {
				EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
				stack.hurtAndBreak(1, player, slot);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Amber Ledge", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Spray foam that expands into a ", SkyblockTooltip.hl("3x3", ChatFormatting.GOLD),
				" bouncy, climbable ledge for ", SkyblockTooltip.hl("45s", ChatFormatting.GREEN), ".");
		SkyblockTooltip.cooldown(tooltip, "0.5s");
	}
}
