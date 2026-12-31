package com.jheinz.tomyen.worldevents.cheese;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.MyMod;

/**
 * Edible Moon Cheese Wedge: restores hunger and grants 60 seconds of Lunar Gravity.
 */
public class MoonCheeseWedgeItem extends Item {
	private static final DustParticleOptions LUNAR_DUST = new DustParticleOptions(0xFFE575, 0.9f);

	public MoonCheeseWedgeItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(LUNAR_DUST, entity.getX(), entity.getY() + 1.0, entity.getZ(), 14, 0.4, 0.5, 0.4, 0.04);
			serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
					SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.35f);
			if (entity instanceof ServerPlayer player) {
				AdvancementHolder advancement = serverLevel.getServer().getAdvancements().get(MyMod.id("exploration/moon_cheese"));
				if (advancement != null) {
					player.getAdvancements().award(advancement, "ate_moon_cheese");
				}
			}
		}
		return result;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.moon_cheese_wedge").withStyle(ChatFormatting.YELLOW));
	}
}
