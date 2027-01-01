package com.jheinz.tomyen.arsenal.techb;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.soul.SoulVacuumItem;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Siphon Beam (Soul Vacuum Upgrade):
 * <ul>
 *   <li><b>Hold Right-Click</b>: projects a continuous 14-block spectral teal beam draining enemy HP into an internal
 *       Soul Reservoir (0..40) with live actionbar feedback.</li>
 *   <li><b>Shift+Right-Click</b>: unleashes stored reservoir energy as a dual Healing Mist Cloud (heals &amp; cleanses
 *       you and allies) and Spectral Soul Burst (damages &amp; pushes nearby hostiles)!</li>
 * </ul>
 */
public class SiphonBeamItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GADGET";
	}
	public static final int MAX_RESERVOIR = 40;
	private static final int MIN_RELEASE = 4;
	private static final double BEAM_RANGE = 14.0;
	private static final int BAR_COLOR = 0x33E6E0;
	private static final DustParticleOptions TEAL_BEAM = new DustParticleOptions(0x33E6E0, 1.15f);
	private static final DustParticleOptions HEAL_MIST = new DustParticleOptions(0x7DF5ED, 1.35f);

	public SiphonBeamItem(Properties properties) {
		super(properties);
	}

	public static int reservoir(ItemStack stack) {
		return stack.getOrDefault(TechWeaponsB.SOUL_RESERVOIR, 0);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			return unleash(level, player, stack);
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	private InteractionResult unleash(Level level, Player player, ItemStack stack) {
		int stored = reservoir(stack);
		if (stored < MIN_RELEASE) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.tomyen.siphon_beam.low", stored, MIN_RELEASE)
						.withStyle(ChatFormatting.GRAY));
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5f, 1.5f);
			}
			return InteractionResult.FAIL;
		}

		if (level instanceof ServerLevel serverLevel) {
			double radius = 5.0 + (stored / (double) MAX_RESERVOIR) * 3.0;
			float healAmount = 2.0f + stored * 0.3f;
			int regenTicks = 80 + stored * 3;
			float burstDamage = 4.0f + stored * 0.35f;

			// Heal & cleanse user + nearby allies
			healAndCleanse(player, healAmount, regenTicks, player);
			List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class,
					player.getBoundingBox().inflate(radius),
					e -> e != player && e.isAlive() && e.distanceToSqr(player) <= radius * radius);
			int foesHit = 0;
			for (LivingEntity target : nearby) {
				if (isAlly(target)) {
					healAndCleanse(target, healAmount, regenTicks, player);
				} else {
					target.hurtServer(serverLevel, serverLevel.damageSources().indirectMagic(player, player), burstDamage);
					target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0), player);
					target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0), player);
					Vec3 knock = target.position().subtract(player.position());
					double len = Math.max(0.1, knock.horizontalDistance());
					target.push(knock.x / len * 0.85, 0.35, knock.z / len * 0.85);
					foesHit++;
				}
			}

			// Swirling spectral ring + healing mist particles
			for (int i = 0; i < 36; i++) {
				double ang = (Math.PI * 2.0 * i) / 36.0;
				double r = radius * 0.72;
				double px = player.getX() + Math.cos(ang) * r;
				double pz = player.getZ() + Math.sin(ang) * r;
				serverLevel.sendParticles(HEAL_MIST, px, player.getY() + 0.9, pz, 2, 0.2, 0.3, 0.2, 0.02);
				serverLevel.sendParticles(ParticleTypes.SOUL, px, player.getY() + 0.5, pz, 1, 0.1, 0.2, 0.1, 0.05);
			}
			serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY(0.5), player.getZ(),
					28, radius * 0.35, 0.6, radius * 0.35, 0.06);

			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.25f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.1f, 0.9f);

			stack.set(TechWeaponsB.SOUL_RESERVOIR, 0);
			player.sendOverlayMessage(Component.translatable("message.tomyen.siphon_beam.unleashed", stored, foesHit)
					.withStyle(ChatFormatting.AQUA));
		}
		player.getCooldowns().addCooldown(stack, 25);
		return InteractionResult.SUCCESS;
	}

	private static void healAndCleanse(LivingEntity target, float heal, int regenTicks, Player source) {
		target.heal(heal);
		target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, regenTicks, 1), source);
		target.removeEffect(MobEffects.POISON);
		target.removeEffect(MobEffects.WITHER);
		target.removeEffect(MobEffects.WEAKNESS);
		target.removeEffect(MobEffects.SLOWNESS);
		target.removeEffect(MobEffects.NAUSEA);
		target.removeEffect(MobEffects.BLINDNESS);
	}

	private static boolean isAlly(LivingEntity entity) {
		if (entity instanceof Enemy) {
			return false;
		}
		return entity instanceof Player || entity instanceof AbstractVillager || entity instanceof IronGolem
				|| (entity instanceof TamableAnimal t && t.isTame());
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
		if (!(entity instanceof Player player)) {
			return;
		}
		int elapsed = getUseDuration(stack, entity) - ticksRemaining;
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (elapsed % 4 != 0) {
			return;
		}

		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 nozzle = SoulVacuumItem.nozzle(player);
		Vec3 maxEnd = eye.add(look.scale(BEAM_RANGE));
		BlockHitResult blockHit = serverLevel.clip(new ClipContext(eye, maxEnd,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		Vec3 endPos = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();
		double maxDist = eye.distanceTo(endPos);

		// Find best living target along the beam cone
		AABB searchBox = player.getBoundingBox().expandTowards(look.scale(maxDist)).inflate(1.2);
		LivingEntity best = null;
		double bestDist = maxDist + 0.5;
		for (LivingEntity cand : serverLevel.getEntitiesOfClass(LivingEntity.class, searchBox,
				e -> e != player && e.isAlive() && !e.isSpectator() && !isAlly(e))) {
			Vec3 toCand = cand.getEyePosition().subtract(eye);
			double along = toCand.dot(look);
			if (along < 0.5 || along > bestDist) {
				continue;
			}
			Vec3 closest = eye.add(look.scale(along));
			double perp = closest.distanceTo(cand.getBoundingBox().getCenter());
			if (perp <= Math.max(0.85, cand.getBbWidth() * 0.75)) {
				best = cand;
				bestDist = along;
			}
		}

		Vec3 beamTarget = best != null ? best.getBoundingBox().getCenter() : endPos;
		Vec3 delta = beamTarget.subtract(nozzle);
		int steps = Math.max(6, (int) (delta.length() * 2.2));
		for (int i = 1; i <= steps; i++) {
			double t = (double) i / steps;
			serverLevel.sendParticles(TEAL_BEAM,
					nozzle.x + delta.x * t, nozzle.y + delta.y * t, nozzle.z + delta.z * t,
					1, 0.04, 0.04, 0.04, 0.0);
			if (i % 3 == 0) {
				serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
						nozzle.x + delta.x * t, nozzle.y + delta.y * t, nozzle.z + delta.z * t,
						1, 0.03, 0.03, 0.03, 0.01);
			}
		}

		if (best != null) {
			boolean hurt = best.hurtServer(serverLevel, serverLevel.damageSources().indirectMagic(player, player), 2.0f);
			if (hurt) {
				int cur = reservoir(stack);
				int next = Math.min(MAX_RESERVOIR, cur + 2);
				stack.set(TechWeaponsB.SOUL_RESERVOIR, next);
				player.sendOverlayMessage(Component.translatable("message.tomyen.siphon_beam.reservoir", next, MAX_RESERVOIR)
						.withStyle(next >= MAX_RESERVOIR ? ChatFormatting.GREEN : ChatFormatting.AQUA));
				serverLevel.sendParticles(ParticleTypes.SOUL, best.getX(), best.getY(0.6), best.getZ(),
						3, 0.25, 0.3, 0.25, 0.04);
			}
			// Subtle siphon pull
			Vec3 pull = nozzle.subtract(best.position()).normalize().scale(0.08);
			best.push(pull.x, 0.02, pull.z);
		}

		if (elapsed % 8 == 0) {
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 0.45f, best != null ? 1.35f : 0.95f);
		}
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return reservoir(stack) > 0;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13.0f * reservoir(stack) / (float) MAX_RESERVOIR);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BAR_COLOR;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		int stored = reservoir(stack);
		SkyblockTooltip.status(tooltip, "Soul Reservoir", stored + " / " + MAX_RESERVOIR, ChatFormatting.AQUA);
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Soul Drain", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Drain enemy HP up to ", SkyblockTooltip.hl("14m", ChatFormatting.GREEN),
				" away to fill the reservoir.");
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Spectral Release", "SHIFT + RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Unleash ", SkyblockTooltip.hl("healing mist", ChatFormatting.GREEN),
				" for allies & a spectral burst on nearby foes.");
		SkyblockTooltip.cooldown(tooltip, "1.3s");
	}
}
