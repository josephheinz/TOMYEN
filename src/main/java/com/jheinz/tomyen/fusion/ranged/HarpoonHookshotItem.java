package com.jheinz.tomyen.fusion.ranged;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import com.jheinz.tomyen.fusion.FusionTooltipItem;
import com.jheinz.tomyen.skullcrane.Skullcranes;

/**
 * Harpoon Hookshot (Grapple Claw + Harpoon Gun): "one throw, both catches."
 * Fires a high-velocity tethered barbed harpoon-claw:
 * <ul>
 * <li>Hitting a block reels the player smoothly straight to the anchor with a fall-damage cushion on release.</li>
 * <li>Hitting a mob deals heavy piercing harpoon damage (bonus underwater!) and simultaneously yanks light/medium foes
 * straight to you OR reels you into heavy bosses &amp; fliers for a momentum slam!</li>
 * </ul>
 */
public class HarpoonHookshotItem extends Item {
	private static final int COOLDOWN_TICKS = 7;

	public HarpoonHookshotItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			HarpoonHookshotEntity active = activeHook(serverLevel, player);
			if (active != null) {
				active.releaseWithCushion();
			} else {
				boolean underwater = player.isEyeInFluid(FluidTags.WATER);
				HarpoonHookshotEntity hook = new HarpoonHookshotEntity(serverLevel, player, underwater);
				float speed = (float) (underwater ? HarpoonHookshotEntity.WATER_SPEED : HarpoonHookshotEntity.SPEED);
				hook.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, speed, 0.0f);
				serverLevel.addFreshEntity(hook);

				serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9f, 1.15f);
				serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
						Skullcranes.RELEASE, SoundSource.PLAYERS, 0.75f, 1.55f);

				player.awardStat(Stats.ITEM_USED.get(this));
				if (!player.hasInfiniteMaterials()) {
					stack.hurtAndBreak(1, player, hand);
				}
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	private static @Nullable HarpoonHookshotEntity activeHook(ServerLevel level, Player player) {
		for (HarpoonHookshotEntity hook : level.getEntitiesOfClass(HarpoonHookshotEntity.class,
				new AABB(player.blockPosition()).inflate(HarpoonHookshotEntity.WATER_RANGE + 12.0),
				h -> h.getOwner() == player)) {
			return hook;
		}
		return null;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		FusionTooltipItem.appendFusionLines(tooltip,
				"item.tomyen.harpoon_hookshot.block",
				"item.tomyen.harpoon_hookshot.mob");
	}
}
