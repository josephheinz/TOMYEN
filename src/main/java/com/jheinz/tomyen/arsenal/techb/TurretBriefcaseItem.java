package com.jheinz.tomyen.arsenal.techb;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Deployable Turret Briefcase: throw onto the ground to unfold an autonomous twin-barrel {@link DeployedTurretBlock}
 * sentry that tracks &amp; shoots hostile mobs within 14 blocks for 30 seconds (or 40 shots) before self-destructing!
 */
public class TurretBriefcaseItem extends Item {
	private static final int COOLDOWN_TICKS = 30;

	public TurretBriefcaseItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			ThrownBriefcaseEntity thrown = new ThrownBriefcaseEntity(serverLevel, player, stack.copyWithCount(1));
			thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.15f, 1.0f);
			serverLevel.addFreshEntity(thrown);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7f, 0.75f);
			if (!player.hasInfiniteMaterials()) {
				stack.shrink(1);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.turret_briefcase.1").withStyle(ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.tomyen.turret_briefcase.2").withStyle(ChatFormatting.GRAY));
	}
}
