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
 * Dual-Mode Hook Shooter (Industrial Chain-Hook Launcher):
 * <ul>
 *   <li><b>Right-Click</b>: Toggles instantly between <b>YANK MODE</b> (amber-red) &harr; <b>GRAPPLE MODE</b> (cyan) with chime, HUD message, and 3D model swap!</li>
 *   <li><b>Left-Click</b>: Fires the chain-hook cleanly into air or at any target/block without breaking blocks!
 *     <ul>
 *       <li><i>Yank Mode</i>: Roadhog chain-hook grabs the hit mob and yanks it straight to point-blank in front of you with a brief stun.</li>
 *       <li><i>Grapple Mode</i>: Doom meathook latches onto mobs, bosses, fliers, or blocks and reels YOU straight into them with a bonus momentum slam!</li>
 *     </ul>
 *   </li>
 * </ul>
 */
public class DualModeHookShooterItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "HOOKSHOT";
	}
	private static final Map<UUID, HookShotEntity> ACTIVE_HOOKS = new HashMap<>();

	public DualModeHookShooterItem(Properties properties) {
		super(properties);
	}

	public static boolean isGrappleMode(ItemStack stack) {
		return Boolean.TRUE.equals(stack.get(TrickWeapons.HOOK_GRAPPLE_MODE));
	}

	public static @Nullable HookShotEntity activeHook(Player player) {
		HookShotEntity hook = ACTIVE_HOOKS.get(player.getUUID());
		if (hook != null && (!hook.isAlive() || hook.level() != player.level())) {
			ACTIVE_HOOKS.remove(player.getUUID());
			return null;
		}
		return hook;
	}

	static void clear() {
		ACTIVE_HOOKS.clear();
	}

	/** Right-Click toggles between Yank Mode (amber-red) and Grapple Mode (cyan). */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;

		boolean toGrapple = !isGrappleMode(stack);
		if (toGrapple) {
			stack.set(TrickWeapons.HOOK_GRAPPLE_MODE, true);
		} else {
			stack.remove(TrickWeapons.HOOK_GRAPPLE_MODE);
		}

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.9f,
				toGrapple ? 1.45f : 0.85f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.65f,
				toGrapple ? 1.55f : 1.0f);
		sp.sendOverlayMessage(Component.translatable(
				toGrapple ? "message.tomyen.dual_mode_hook_shooter.grapple" : "message.tomyen.dual_mode_hook_shooter.yank")
				.withStyle(toGrapple ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD));
		return InteractionResult.SUCCESS;
	}

	/** Called server-side when the client sends {@link TrickWeapons.FireHookPayload} on Left-Click. */
	public void fireHook(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
		HookShotEntity existing = activeHook(sp);
		if (existing != null) {
			existing.discard();
			ACTIVE_HOOKS.remove(sp.getUUID());
			sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.7f, 1.3f);
			return;
		}

		if (sp.getCooldowns().isOnCooldown(stack)) {
			return;
		}

		boolean grapple = isGrappleMode(stack);
		HookShotEntity hook = new HookShotEntity(sl, sp, grapple);
		sl.addFreshEntity(hook);
		ACTIVE_HOOKS.put(sp.getUUID(), hook);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0f,
				grapple ? 1.3f : 0.85f);
		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.85f, 1.25f);
		sp.getCooldowns().addCooldown(stack, 14);
		stack.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		boolean grapple = isGrappleMode(stack);
		SkyblockTooltip.status(tooltip, "Hook Mode", grapple ? "GRAPPLE (Reel-In)" : "YANK (Pull Foes)",
				grapple ? ChatFormatting.AQUA : ChatFormatting.RED);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Chain-Hook", "LEFT CLICK");
		SkyblockTooltip.line(tooltip, SkyblockTooltip.hl("Yank", ChatFormatting.RED),
				" stuns & pulls foes in; ", SkyblockTooltip.hl("Grapple", ChatFormatting.AQUA),
				" reels you in for a momentum slam.");
		SkyblockTooltip.cooldown(tooltip, "0.7s");
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Swap Mode", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Toggle instantly between Yank and Grapple modes.");
	}
}
