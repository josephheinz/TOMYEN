package com.jheinz.tomyen.mobs.uranium;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.ModEffects;

/**
 * Anti-Radiation Milk Bucket: milked from a {@link TwoHeadedCow}. Drinking it returns an empty bucket, purges ALL
 * negative status effects and all {@link ModEffects#RADIATION_SICKNESS} buildup, and grants 2 minutes of
 * {@link UraniumMobs#RADIATION_SHIELD} (Radiation &amp; Poison immunity).
 */
public class AntiRadiationMilkItem extends Item {
	/** 2 minutes of Radiation & Poison immunity. */
	public static final int SHIELD_DURATION_TICKS = 2 * 60 * 20;
	private static final DustParticleOptions MINT_SPARK = new DustParticleOptions(0x88FF7A, 0.9f);

	public AntiRadiationMilkItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		ItemStack result = super.finishUsingItem(stack, level, user);
		if (level instanceof ServerLevel serverLevel) {
			List<Holder<MobEffect>> toRemove = new ArrayList<>();
			for (MobEffectInstance inst : user.getActiveEffects()) {
				Holder<MobEffect> holder = inst.getEffect();
				if (holder.value().getCategory() == MobEffectCategory.HARMFUL || holder.equals(ModEffects.RADIATION_SICKNESS)) {
					toRemove.add(holder);
				}
			}
			for (Holder<MobEffect> holder : toRemove) {
				user.removeEffect(holder);
			}
			user.addEffect(new MobEffectInstance(UraniumMobs.RADIATION_SHIELD, SHIELD_DURATION_TICKS, 0, false, true, true));
			serverLevel.sendParticles(MINT_SPARK, user.getX(), user.getY() + 1.0, user.getZ(), 18, 0.45, 0.55, 0.45, 0.04);
		}
		return result;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("item.tomyen.anti_radiation_milk_bucket.desc").withStyle(ChatFormatting.GREEN));
		tooltip.accept(Component.translatable("item.tomyen.anti_radiation_milk_bucket.shield").withStyle(ChatFormatting.GRAY));
	}
}
