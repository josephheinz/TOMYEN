package com.jheinz.tomyen.boss.summoners;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Base class for craftable Terraria-style boss summoner items.
 *
 * <p>Guarantees safe, frustration-free consumption:
 * <ul>
 *   <li>Refuses to waste items in Peaceful difficulty (warns &amp; refunds).</li>
 *   <li>Only shrinks the stack after the summon action actually succeeds, and never consumes in Creative.</li>
 *   <li>Applies a brief {@value #COOLDOWN_TICKS}-tick cooldown on successful summon.</li>
 *   <li>Displays clear wrapped tooltips explaining what it summons and any environmental conditions.</li>
 * </ul>
 */
public class BossSummonerItem extends Item {
	public static final int COOLDOWN_TICKS = 40;

	@FunctionalInterface
	public interface SummonAction {
		/**
		 * Attempts to summon the boss. Return {@code true} if the summon succeeded (item will be consumed in Survival
		 * and cooldown applied), or {@code false} to refund the item (the action should send a warning overlay).
		 */
		boolean summon(ServerLevel level, ServerPlayer player, ItemStack stack);
	}

	private final String summonsTooltipKey;
	private final String conditionTooltipKey;
	private final ChatFormatting accentColor;
	private final SummonAction action;

	public BossSummonerItem(
			Properties properties,
			String summonsTooltipKey,
			String conditionTooltipKey,
			ChatFormatting accentColor,
			SummonAction action) {
		super(properties);
		this.summonsTooltipKey = summonsTooltipKey;
		this.conditionTooltipKey = conditionTooltipKey;
		this.accentColor = accentColor;
		this.action = action;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (sp.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (sl.getDifficulty() == Difficulty.PEACEFUL) {
			warn(sp, "message.tomyen.boss_summoner.peaceful");
			return InteractionResult.FAIL;
		}

		boolean summoned = action.summon(sl, sp, stack);
		if (!summoned) {
			return InteractionResult.FAIL;
		}

		if (!sp.hasInfiniteMaterials()) {
			stack.shrink(1);
		}
		sp.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		sp.awardStat(Stats.ITEM_USED.get(this));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(
			ItemStack stack,
			TooltipContext context,
			TooltipDisplay display,
			Consumer<Component> tooltip,
			TooltipFlag flag) {
		tooltip.accept(Component.translatable(summonsTooltipKey).withStyle(accentColor));
		tooltip.accept(Component.translatable(conditionTooltipKey).withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.tomyen.boss_summoner.use_hint")
				.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}

	/** Sends a polite warning overlay message and plays a subtle refusal sound without consuming the summoner. */
	static void warn(ServerPlayer player, String translationKey, Object... args) {
		player.sendOverlayMessage(Component.translatable(translationKey, args).withStyle(ChatFormatting.RED));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 0.9f);
	}
}
