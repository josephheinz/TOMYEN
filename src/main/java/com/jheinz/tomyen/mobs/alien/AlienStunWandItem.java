package com.jheinz.tomyen.mobs.alien;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.energy.EnergyWeapons;

/**
 * The Grey Scout's cyan-tipped Alien Stun Wand, usable by players.
 * Right-clicking fires a fast {@link StunBoltProjectile} that zaps targets with Slowness II, Weakness, and Mining Fatigue.
 */
public class AlienStunWandItem extends Item {
	private static final int COOLDOWN_TICKS = 18;
	private static final float DAMAGE = 5.0f;

	public AlienStunWandItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (level instanceof ServerLevel serverLevel) {
			Vec3 look = player.getLookAngle();
			Vec3 start = player.getEyePosition().add(look.scale(0.65)).add(0.0, -0.1, 0.0);
			StunBoltProjectile bolt = new StunBoltProjectile(serverLevel, player, start, DAMAGE);
			bolt.shoot(look.x, look.y, look.z, StunBoltProjectile.SPEED, 0.8f);
			serverLevel.addFreshEntity(bolt);
			serverLevel.sendParticles(new DustParticleOptions(StunBoltProjectile.CYAN_COLOR, 0.9f),
					start.x, start.y, start.z, 6, 0.1, 0.1, 0.1, 0.02);
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, start.x, start.y, start.z, 5, 0.1, 0.1, 0.1, 0.08);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					EnergyWeapons.RAY_ZAP, SoundSource.PLAYERS, 0.85f, 1.55f + player.getRandom().nextFloat() * 0.15f);
			player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(1, player, hand);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		tooltip.accept(Component.translatable("item.tomyen.alien_stun_wand.hint").withStyle(ChatFormatting.AQUA));
	}
}
