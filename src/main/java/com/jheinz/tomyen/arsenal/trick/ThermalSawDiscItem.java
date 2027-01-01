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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Thermal Saw-Disc (Duralumin Boomerang Sawblade):
 * <ul>
 *   <li><b>Right-Click</b>: Hurls a spinning boomerang sawblade ({@link ThermalDiscEntity}) that slices through multiple enemies and curves back to you.</li>
 *   <li><b>Catching on return</b>: Superheats the disc up to <b>Tier 3</b> (lasting 12s), boosting damage (+3 per tier) and igniting every mob sliced!</li>
 * </ul>
 */
public class ThermalSawDiscItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "BOOMERANG";
	}
	public static final int MAX_HEAT = 3;
	private static final long HEAT_DURATION_TICKS = 240L; // 12 seconds

	public ThermalSawDiscItem(Properties properties) {
		super(properties);
	}

	public static int effectiveHeat(ItemStack stack, Level level) {
		int heat = stack.getOrDefault(TrickWeapons.THERMAL_HEAT, 0);
		if (heat <= 0) {
			return 0;
		}
		long expires = stack.getOrDefault(TrickWeapons.THERMAL_HEAT_EXPIRES, 0L);
		if (level != null && expires > 0L && level.getGameTime() > expires) {
			return 0;
		}
		return Math.clamp(heat, 0, MAX_HEAT);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ServerLevel sl = (ServerLevel) level;

		int heat = effectiveHeat(stack, sl);
		if (heat == 0 && stack.has(TrickWeapons.THERMAL_HEAT)) {
			stack.remove(TrickWeapons.THERMAL_HEAT);
			stack.remove(TrickWeapons.THERMAL_HEAT_EXPIRES);
		}

		ThermalDiscEntity disc = new ThermalDiscEntity(sl, sp, heat);
		sl.addFreshEntity(disc);

		sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9f,
				1.35f + heat * 0.12f);
		if (heat >= 1) {
			sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.55f, 1.3f + heat * 0.1f);
		}
		sp.swing(hand, stack.getAttackAnimation(), true);
		sp.getCooldowns().addCooldown(stack, 26); // Cleared early when caught!
		stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		return InteractionResult.SUCCESS;
	}

	/** Superheats the player's Thermal Saw-Disc on return catch and clears its cooldown for rapid chaining! */
	public static void onCatchDisc(ServerLevel sl, Player player, int thrownHeat) {
		ItemStack found = findDiscStack(player);
		int nextHeat = Math.min(MAX_HEAT, thrownHeat + 1);
		if (!found.isEmpty()) {
			found.set(TrickWeapons.THERMAL_HEAT, nextHeat);
			found.set(TrickWeapons.THERMAL_HEAT_EXPIRES, sl.getGameTime() + HEAT_DURATION_TICKS);
			player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(found));
		}

		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55f,
				1.45f + nextHeat * 0.15f);
		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.55f,
				1.2f + nextHeat * 0.15f);
		sl.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
				6 + nextHeat * 4, 0.25, 0.25, 0.25, 0.06);

		if (player instanceof ServerPlayer sp) {
			ChatFormatting col = nextHeat >= 3 ? ChatFormatting.RED : nextHeat == 2 ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
			sp.sendOverlayMessage(Component.translatable("message.tomyen.thermal_saw_disc.caught", nextHeat, MAX_HEAT)
					.withStyle(col, ChatFormatting.BOLD));
		}
	}

	private static ItemStack findDiscStack(Player player) {
		if (player.getMainHandItem().is(TrickWeapons.THERMAL_SAW_DISC)) return player.getMainHandItem();
		if (player.getOffhandItem().is(TrickWeapons.THERMAL_SAW_DISC)) return player.getOffhandItem();
		Inventory inv = player.getInventory();
		for (int i = 0; i < 36; i++) {
			ItemStack st = inv.getItem(i);
			if (st.is(TrickWeapons.THERMAL_SAW_DISC)) return st;
		}
		return ItemStack.EMPTY;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		int heat = stack.getOrDefault(TrickWeapons.THERMAL_HEAT, 0);
		if (heat > 0) {
			SkyblockTooltip.status(tooltip, "Superheat", "Tier " + heat + " / " + MAX_HEAT,
					heat >= 3 ? ChatFormatting.RED : ChatFormatting.GOLD);
			tooltip.accept(Component.empty());
		}
		SkyblockTooltip.ability(tooltip, "Boomerang Saw", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Hurl a piercing sawblade that curves back. Catch to stack ",
				SkyblockTooltip.hl("Superheat", ChatFormatting.GOLD), " up to Tier 3 (",
				SkyblockTooltip.hl("+3", ChatFormatting.RED), " dmg/tier & ignite).");
		SkyblockTooltip.cooldown(tooltip, "1.3s (Resets on catch)");
	}
}
