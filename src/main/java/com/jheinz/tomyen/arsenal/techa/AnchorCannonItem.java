package com.jheinz.tomyen.arsenal.techa;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Anchor Cannon (Nautical Bronze / Iron): heavy portable ship-anchor harpoon launcher. Right-Click fires a massive
 * barbed iron anchor trailing chain particles that deals heavy impact damage and pins mobs/fliers/bosses to the ground
 * for 4 seconds.
 */
public class AnchorCannonItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "CANNON";
	}
	private static final int COOLDOWN_TICKS = 34;
	private static final double LAUNCH_SPEED = 2.05;

	public AnchorCannonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			Vec3 muzzle = TechWeaponsA.muzzlePos(player);
			Vec3 look = player.getViewVector(1.0f);

			AnchorProjectileEntity anchor = new AnchorProjectileEntity(server, player, muzzle);
			anchor.launch(look.scale(LAUNCH_SPEED).add(0.0, 0.08, 0.0));
			server.addFreshEntity(anchor);

			// Heavy recoil nudge & muzzle cannon smoke/sparks
			Vec3 recoil = look.scale(-0.28);
			player.push(recoil.x, Math.max(0.0, recoil.y * 0.4), recoil.z);
			player.needsSync = true;

			server.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 10, 0.18, 0.18, 0.18, 0.05);
			server.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.12, 0.12, 0.12, 0.06);
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.65f, 0.72f);
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.15f, 0.65f);

			EquipmentSlot slot = hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
			stack.hurtAndBreak(1, player, slot);
			player.awardStat(Stats.ITEM_USED.get(this));
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Barbed Anchor", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Launch a chained ship anchor that pins foes for ",
				SkyblockTooltip.hl("4s", ChatFormatting.GREEN), " and drags fliers & bosses to the ground.");
		SkyblockTooltip.cooldown(tooltip, "1.7s");
	}
}
