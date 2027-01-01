package com.jheinz.tomyen.arsenal.trick;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Gravity Well Flail (Voidsteel):
 * <ul>
 *   <li><b>Right-Click</b>: Launches a glowing tethered Void Orb ({@link GravityOrbEntity}) that anchors hovering in place.</li>
 *   <li><b>Right-Click (orb active)</b>: Yanks YOU straight to the anchored Void Orb (resetting fall damage).</li>
 *   <li><b>Shift+Right-Click (orb active)</b>: Detonates an inward Gravity Implosion pulling all nearby enemies together &amp; dealing void damage!</li>
 * </ul>
 */
public class GravityWellFlailItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "FLAIL";
	}
	private static final Map<UUID, GravityOrbEntity> ACTIVE_ORBS = new HashMap<>();

	public GravityWellFlailItem(Properties properties) {
		super(properties);
	}

	public static @Nullable GravityOrbEntity activeOrb(Player player) {
		GravityOrbEntity orb = ACTIVE_ORBS.get(player.getUUID());
		if (orb != null && (!orb.isAlive() || orb.level() != player.level())) {
			ACTIVE_ORBS.remove(player.getUUID());
			return null;
		}
		return orb;
	}

	static void clear() {
		ACTIVE_ORBS.clear();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;
		GravityOrbEntity active = activeOrb(sp);

		if (active != null) {
			ACTIVE_ORBS.remove(sp.getUUID());
			if (sp.isShiftKeyDown()) {
				active.detonateImplosion(sl, sp);
				sp.getCooldowns().addCooldown(stack, 24);
			} else {
				active.yankOwner(sl, sp);
				sp.getCooldowns().addCooldown(stack, 16);
			}
			sp.swing(hand, stack.getAttackAnimation(), true);
			return InteractionResult.SUCCESS;
		}

		GravityOrbEntity orb = new GravityOrbEntity(sl, sp);
		sl.addFreshEntity(orb);
		ACTIVE_ORBS.put(sp.getUUID(), orb);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.9f, 0.65f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.7f, 0.85f);
		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 8);
		stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		sp.sendOverlayMessage(Component.translatable("message.tomyen.gravity_well_flail.launched").withStyle(ChatFormatting.LIGHT_PURPLE));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Void Anchor", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Launch a tethered ", SkyblockTooltip.hl("Void Orb", ChatFormatting.LIGHT_PURPLE),
				" mid-air. Click again to yank yourself to it.");
		SkyblockTooltip.cooldown(tooltip, "0.8s");
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Singularity Implosion", "SHIFT + RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Detonate the anchored orb to pull and crush nearby foes inward.");
		SkyblockTooltip.cooldown(tooltip, "1.2s");
	}
}
