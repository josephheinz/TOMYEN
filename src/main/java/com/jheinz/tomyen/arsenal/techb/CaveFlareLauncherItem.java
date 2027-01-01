package com.jheinz.tomyen.arsenal.techb;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
 * Cave Flare Launcher: safety-orange flare gun firing glowing amber flares ({@link CaveFlareEntity}) that stick to
 * cave walls, ceilings, or floors as light-level-15 {@link StickyFlareBlock} beacons for 3 minutes!
 */
public class CaveFlareLauncherItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GADGET";
	}
	private static final int COOLDOWN_TICKS = 12;

	public CaveFlareLauncherItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			CaveFlareEntity flare = new CaveFlareEntity(serverLevel, player);
			Vec3 look = player.getLookAngle();
			flare.setPos(player.getX() + look.x * 0.6, player.getEyeY() - 0.1 + look.y * 0.4, player.getZ() + look.z * 0.6);
			flare.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.2f, 0.8f);
			serverLevel.addFreshEntity(flare);

			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.75f, 1.35f);
			serverLevel.sendParticles(ParticleTypes.FLAME, flare.getX(), flare.getY(), flare.getZ(),
					8, 0.1, 0.1, 0.1, 0.04);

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
		SkyblockTooltip.ability(tooltip, "Sticky Flare", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Fire a glowing amber flare (", SkyblockTooltip.hl("Light 15", ChatFormatting.GOLD),
				") onto walls or ceilings for ", SkyblockTooltip.hl("3m", ChatFormatting.GREEN), ".");
		SkyblockTooltip.cooldown(tooltip, "0.6s");
	}
}
