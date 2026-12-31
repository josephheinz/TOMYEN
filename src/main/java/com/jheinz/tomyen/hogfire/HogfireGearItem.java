package com.jheinz.tomyen.hogfire;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * A piece of Hogfire gear: the flight harness, the wings or the rocket engine, fitted in that order. Using the
 * harness on an adult pig straps it in, turning it into a {@link Hogfire}; using it on a cow, chicken, horse, sheep,
 * goat, llama, or camel commissions it into a specialized {@link AirForceCraft} of the Hogfire Air Force!
 */
public class HogfireGearItem extends Item {
	private final int stage;

	public HogfireGearItem(Properties properties, int stage) {
		super(properties);
		this.stage = stage;
	}

	/** Which piece this is: one of Hogfire's HARNESS, WINGS or ENGINE. */
	public int stage() {
		return stage;
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (target instanceof Hogfire || target instanceof AirForceCraft) {
			return InteractionResult.PASS;
		}
		if (target instanceof Pig pig) {
			if (stage != Hogfire.HARNESS || pig.isBaby()) {
				if (!player.level().isClientSide()) {
					player.sendOverlayMessage(Component.translatable(pig.isBaby() ? "entity.tomyen.hogfire.too_small" : "entity.tomyen.hogfire.harness_first")
							.withStyle(ChatFormatting.RED));
				}
				return InteractionResult.FAIL;
			}
			if (!player.level().isClientSide() && Hogfire.harness(pig) != null) {
				stack.consume(1, player);
			}
			return InteractionResult.SUCCESS;
		}

		AirForceRole role = AirForceRole.fromAnimal(target);
		if (role == null || !(target instanceof Mob mob)) {
			return InteractionResult.PASS;
		}
		if (stage != Hogfire.HARNESS || mob.isBaby()) {
			if (!player.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable(mob.isBaby() ? "entity.tomyen.air_force.too_small" : "entity.tomyen.hogfire.harness_first")
						.withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!player.level().isClientSide() && AirForceCraft.harness(mob, player) != null) {
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		String key = switch (stage) {
			case Hogfire.ENGINE -> "item.tomyen.rocket_engine.air_force_hint";
			case Hogfire.WINGS -> "item.tomyen.pig_wings.air_force_hint";
			default -> "item.tomyen.pig_flight_harness.air_force_hint";
		};
		tooltip.accept(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}
}
