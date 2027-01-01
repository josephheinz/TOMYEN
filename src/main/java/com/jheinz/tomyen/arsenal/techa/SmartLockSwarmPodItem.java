package com.jheinz.tomyen.arsenal.techa;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Smart-Lock Swarm Pod (Data Centers / Launchers): high-tech multi-cell micro-missile box launcher. Hold Right-Click
 * while aiming to scan and lock onto up to {@value #MAX_LOCKS} targets (with glowing highlight, crisp ascending radar
 * beep per lock, and live actionbar lock counter); release Right-Click to unleash a curving salvo of homing
 * micro-missiles ({@link SwarmMissileEntity}).
 */
public class SmartLockSwarmPodItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "LAUNCHER";
	}
	public static final int MAX_LOCKS = 6;
	private static final int SCAN_INTERVAL = 5;
	private static final double LOCK_RANGE = 44.0;
	private static final double MIN_CONE_DOT = Math.cos(Math.toRadians(18.0));
	private static final DustParticleOptions RADAR_CYAN = new DustParticleOptions(0x52E4FF, 1.0f);

	private static final Map<UUID, List<UUID>> ACTIVE_LOCKS = new HashMap<>();

	public SmartLockSwarmPodItem(Properties properties) {
		super(properties);
	}

	public static void clear() {
		ACTIVE_LOCKS.clear();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			ACTIVE_LOCKS.put(player.getUUID(), new ArrayList<>());
			if (player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.translatable("hud.tomyen.swarm_pod.scanning", 0, MAX_LOCKS)
						.withStyle(ChatFormatting.AQUA));
			}
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.55f, 1.6f);
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
		if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) {
			return;
		}
		int elapsed = getUseDuration(stack, user) - ticksRemaining;
		if (elapsed < 2 || elapsed % SCAN_INTERVAL != 0) {
			return;
		}

		List<UUID> locks = ACTIVE_LOCKS.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
		// Prune dead or vanished locks & keep glowing refreshed on active locks
		locks.removeIf(uuid -> {
			Entity e = server.getEntity(uuid);
			return !(e instanceof LivingEntity living) || !living.isAlive() || living.distanceToSqr(player) > LOCK_RANGE * LOCK_RANGE;
		});
		for (UUID uuid : locks) {
			if (server.getEntity(uuid) instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
			}
		}

		if (locks.size() < MAX_LOCKS) {
			LivingEntity next = findTarget(server, player, locks);
			if (next != null) {
				locks.add(next.getUUID());
				next.addEffect(new MobEffectInstance(MobEffects.GLOWING, 45, 0, true, false, false));
				server.sendParticles(RADAR_CYAN, next.getX(), next.getY(0.65), next.getZ(), 6, 0.35, 0.35, 0.35, 0.02);

				float pitch = 0.95f + 0.16f * locks.size();
				server.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.9f, Math.min(2.0f, pitch));
			}
		}

		// Live actionbar lock counter
		if (locks.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("hud.tomyen.swarm_pod.scanning", 0, MAX_LOCKS)
					.withStyle(ChatFormatting.AQUA));
		} else {
			ChatFormatting color = locks.size() >= MAX_LOCKS ? ChatFormatting.GREEN : ChatFormatting.GOLD;
			player.sendOverlayMessage(Component.translatable("hud.tomyen.swarm_pod.locked", locks.size(), MAX_LOCKS)
					.withStyle(color));
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
		if (!(user instanceof Player player)) {
			return false;
		}
		if (!(level instanceof ServerLevel server)) {
			return true;
		}

		List<UUID> locks = ACTIVE_LOCKS.remove(player.getUUID());
		List<LivingEntity> targets = new ArrayList<>();
		if (locks != null) {
			for (UUID uuid : locks) {
				if (server.getEntity(uuid) instanceof LivingEntity living && living.isAlive()) {
					targets.add(living);
				}
			}
		}

		// If released without any locks after a brief hold, fire 2 unguided micro-missiles straight ahead
		int count = targets.isEmpty() ? 2 : targets.size();
		Vec3 muzzle = TechWeaponsA.muzzlePos(player);
		Vec3 look = player.getViewVector(1.0f);
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		right = right.lengthSqr() < 1.0e-5 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
		Vec3 up = right.cross(look).normalize();

		for (int i = 0; i < count; i++) {
			LivingEntity target = targets.isEmpty() ? null : targets.get(i);
			double fan = count == 1 ? 0.0 : ((i / (double) (count - 1)) - 0.5) * 2.0;
			double upArc = 0.42 + (i % 2) * 0.18;
			Vec3 launchPos = muzzle.add(right.scale(fan * 0.22)).add(up.scale((i % 2) * 0.14));
			Vec3 launchDir = look.scale(0.95).add(right.scale(fan * 0.48)).add(up.scale(upArc)).normalize();

			SwarmMissileEntity missile = new SwarmMissileEntity(server, player, launchPos, target);
			missile.launch(launchDir.scale(0.95));
			server.addFreshEntity(missile);
		}

		server.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.1f, 1.15f);
		if (count >= 3) {
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.9f, 1.45f);
		}

		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("hud.tomyen.swarm_pod.launched", count)
					.withStyle(ChatFormatting.RED));
		}

		EquipmentSlot slot = player.getUsedItemHand() == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
		stack.hurtAndBreak(Math.max(1, (count + 1) / 2), player, slot);
		player.getCooldowns().addCooldown(stack, 18 + count * 4);
		player.awardStat(Stats.ITEM_USED.get(this));
		return true;
	}

	private static @Nullable LivingEntity findTarget(ServerLevel level, Player player, List<UUID> existing) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		AABB search = player.getBoundingBox().inflate(LOCK_RANGE);
		Set<UUID> already = new HashSet<>(existing);

		LivingEntity bestNew = null;
		double bestNewScore = -1.0;
		LivingEntity bestStack = null;
		double bestStackScore = -1.0;

		for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, search,
				e -> TechWeaponsA.canDamage(player, e) && !(e instanceof Player))) {
			Vec3 toMob = mob.getBoundingBox().getCenter().subtract(eye);
			double dist = toMob.length();
			if (dist < 1.5 || dist > LOCK_RANGE) {
				continue;
			}
			double dot = toMob.scale(1.0 / dist).dot(look);
			if (dot < MIN_CONE_DOT || !player.hasLineOfSight(mob)) {
				continue;
			}
			// Strongly prefer hostile mobs & tightest alignment to crosshair
			double score = dot + (mob instanceof Enemy ? 0.25 : 0.0) - dist * 0.002;
			if (!already.contains(mob.getUUID())) {
				if (score > bestNewScore) {
					bestNewScore = score;
					bestNew = mob;
				}
			} else if (score > bestStackScore) {
				bestStackScore = score;
				bestStack = mob;
			}
		}
		// Always prioritize locking new distinct targets first; if aiming at a single boss, stack extra missiles cleanly!
		return bestNew != null ? bestNew : bestStack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Swarm Salvo", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Radar-lock up to ", SkyblockTooltip.hl(String.valueOf(MAX_LOCKS), ChatFormatting.AQUA),
				" targets within ", SkyblockTooltip.hl("44m", ChatFormatting.GREEN),
				", then release to fire homing micro-missiles.");
		SkyblockTooltip.cooldown(tooltip, "1.1s–2.1s");
	}
}
