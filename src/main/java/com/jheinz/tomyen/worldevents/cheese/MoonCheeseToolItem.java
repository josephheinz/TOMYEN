package com.jheinz.tomyen.worldevents.cheese;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Moon Cheese Tool (Sword, Pickaxe, Axe, Shovel, Hoe):
 * <ul>
 *   <li>Hitting any {@link LivingEntity} applies 2 seconds (40 ticks) of Lunar Gravity and bursts golden cheese crumbs.</li>
 *   <li>Mines Moon Cheese Block and Crusted Moon Cheese at boosted 12.0x speed.</li>
 * </ul>
 */
public class MoonCheeseToolItem extends Item {
	private static final int HIT_LUNAR_GRAVITY_TICKS = 40;
	private static final float CHEESE_MINING_SPEED = 12.0f;
	private static final DustParticleOptions CHEESE_DUST = new DustParticleOptions(0xFFE575, 0.85f);

	public MoonCheeseToolItem(Properties properties) {
		super(properties);
	}

	@Override
	public float getDestroySpeed(ItemStack stack, BlockState state) {
		float base = super.getDestroySpeed(stack, state);
		if (MoonCheeseGear.isCheeseBlock(state)) {
			return Math.max(base, CHEESE_MINING_SPEED);
		}
		return base;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		if (attacker.level() instanceof ServerLevel serverLevel) {
			target.addEffect(new MobEffectInstance(MoonCheese.LUNAR_GRAVITY, HIT_LUNAR_GRAVITY_TICKS, 0), attacker);
			serverLevel.sendParticles(
					new BlockParticleOption(ParticleTypes.BLOCK, MoonCheese.MOON_CHEESE_BLOCK.defaultBlockState()),
					target.getX(), target.getY(0.55), target.getZ(),
					12, 0.3, 0.35, 0.3, 0.12);
			serverLevel.sendParticles(CHEESE_DUST,
					target.getX(), target.getY(0.6), target.getZ(),
					6, 0.25, 0.3, 0.25, 0.04);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.moon_cheese_tool.bounce")
				.withStyle(ChatFormatting.YELLOW));
		tooltip.accept(Component.translatable("tooltip.tomyen.moon_cheese_tool.mining")
				.withStyle(ChatFormatting.GRAY));
	}
}
