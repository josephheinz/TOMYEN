package com.jheinz.tomyen.wacky.microwave;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Cursed Fish ({@code tomyen:cursed_fish}): what comes out when you microwave any fish for 4 seconds.
 * Eating it inflicts chaotic randomized effects &amp; funny breakroom-microwave actionbar quips!
 */
public class CursedFishItem extends Item {
	private record ChaosEffect(Holder<MobEffect> effect, int duration, int amplifier) {
	}

	private static final List<ChaosEffect> EFFECT_POOL = List.of(
			new ChaosEffect(MobEffects.NAUSEA, 160, 0),
			new ChaosEffect(MobEffects.LEVITATION, 70, 0),
			new ChaosEffect(MobEffects.GLOWING, 300, 0),
			new ChaosEffect(MobEffects.SPEED, 240, 1),
			new ChaosEffect(MobEffects.JUMP_BOOST, 240, 2),
			new ChaosEffect(MobEffects.NIGHT_VISION, 300, 0),
			new ChaosEffect(MobEffects.HUNGER, 180, 0),
			new ChaosEffect(MobEffects.LUCK, 400, 1),
			new ChaosEffect(MobEffects.SLOW_FALLING, 200, 0),
			new ChaosEffect(MobEffects.REGENERATION, 120, 0),
			new ChaosEffect(MobEffects.DOLPHINS_GRACE, 220, 0),
			new ChaosEffect(MobEffects.POISON, 80, 0));

	private static final List<String> QUIPS = List.of(
			"It's still humming at 2.45 GHz in your stomach...",
			"Why can you taste purple?!",
			"The third eye winked on the way down.",
			"HR has been notified about the breakroom microwave.",
			"Rubber on the outside, frozen core on the inside. Perfection.",
			"You can smell the microwave from three biomes away.",
			"Your teeth feel slightly magnetized now.",
			"Definitely violated at least four food safety codes.");

	public CursedFishItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (level instanceof ServerLevel serverLevel) {
			RandomSource rng = serverLevel.getRandom();
			int first = rng.nextInt(EFFECT_POOL.size());
			int second = (first + 1 + rng.nextInt(EFFECT_POOL.size() - 1)) % EFFECT_POOL.size();
			ChaosEffect e1 = EFFECT_POOL.get(first);
			ChaosEffect e2 = EFFECT_POOL.get(second);
			entity.addEffect(new MobEffectInstance(e1.effect(), e1.duration(), e1.amplifier()));
			entity.addEffect(new MobEffectInstance(e2.effect(), e2.duration(), e2.amplifier()));

			serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
					SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.9f, 0.65f + rng.nextFloat() * 0.6f);
			serverLevel.sendParticles(ParticleTypes.WITCH,
					entity.getX(), entity.getY() + 1.1, entity.getZ(),
					16, 0.35, 0.35, 0.35, 0.05);
			serverLevel.sendParticles(ParticleTypes.SNEEZE,
					entity.getX(), entity.getY() + 1.2, entity.getZ(),
					8, 0.25, 0.25, 0.25, 0.04);

			if (entity instanceof ServerPlayer player) {
				String quip = QUIPS.get(rng.nextInt(QUIPS.size()));
				player.sendOverlayMessage(Component.literal(quip).withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
		return result;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.tomyen.cursed_fish.1").withStyle(ChatFormatting.LIGHT_PURPLE));
		tooltip.accept(Component.translatable("tooltip.tomyen.cursed_fish.2").withStyle(ChatFormatting.GREEN));
	}
}
