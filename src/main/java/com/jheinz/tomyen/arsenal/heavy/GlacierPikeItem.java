package com.jheinz.tomyen.arsenal.heavy;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Glacier Pike (Froststeel): oversized crystalline halberd with twin brass cryo-thrusters.
 * <ul>
 * <li><b>Left-Click:</b> Extended-reach froststeel halberd strike that chills and freezes targets.
 * <li><b>Hold Right-Click:</b> Ignites the cryo-thrusters to rocket-charge forward on an icy particle rail, impaling
 * and carrying mobs in your path, and dealing <b>2x shatter damage + an ice explosion</b> if you slam an impaled mob
 * into a solid wall!
 * </ul>
 */
public class GlacierPikeItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "POLEARM";
	}
	public static final int MAX_CHARGE_TICKS = 32;
	public static final double THRUST_SPEED = 0.86;
	public static final float IMPALE_DAMAGE = 10.0f;
	public static final float WALL_SHATTER_DAMAGE = IMPALE_DAMAGE * 2.0f;
	public static final float ICE_EXPLOSION_DAMAGE = 8.0f;
	public static final int COOLDOWN_NORMAL = 36;
	public static final int COOLDOWN_SHATTER = 52;
	private static final int ICE_CYAN = 0x7CE8FF;
	private static final int ICE_WHITE = 0xE6FBFF;

	private static final Map<UUID, CryoCharge> ACTIVE_CHARGES = new HashMap<>();

	public GlacierPikeItem(Properties properties) {
		super(properties);
	}

	private static final class CryoCharge {
		final ServerLevel level;
		final Set<Integer> impaledIds = new HashSet<>();
		int ticks;
		Vec3 dir;

		CryoCharge(ServerLevel level, Vec3 dir) {
			this.level = level;
			this.dir = dir;
		}
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 1), attacker);
		if (target.canFreeze()) {
			int cap = target.getTicksRequiredToFreeze() + 50;
			target.setTicksFrozen(Math.min(cap, Math.max(0, target.getTicksFrozen()) + 90));
		}
		level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.55), target.getZ(), 10, 0.3, 0.35, 0.3, 0.04);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(stack)
				|| player.isPassenger() || player.isFallFlying()) {
			return InteractionResult.PASS;
		}
		player.startUsingItem(hand);
		if (player instanceof ServerPlayer sp) {
			Vec3 dir = HeavyWeapons.flatLook(sp);
			ACTIVE_CHARGES.put(sp.getUUID(), new CryoCharge(sp.level(), dir));
			sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
					SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.9f, 1.35f);
			sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
					SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.85f, 1.2f);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return MAX_CHARGE_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.SPEAR;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
		if (user instanceof ServerPlayer sp) {
			finishCharge(sp, stack, false);
		}
		return true;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer sp) {
			finishCharge(sp, stack, false);
		}
		return stack;
	}

	private static void finishCharge(ServerPlayer player, ItemStack stack, boolean wallShattered) {
		CryoCharge removed = ACTIVE_CHARGES.remove(player.getUUID());
		if (removed == null) {
			return;
		}
		player.getCooldowns().addCooldown(stack, wallShattered ? COOLDOWN_SHATTER : COOLDOWN_NORMAL);
		stack.hurtAndBreak(wallShattered ? 3 : 2, player, EquipmentSlot.MAINHAND);
	}

	static void tick(ServerLevel level) {
		Iterator<Map.Entry<UUID, CryoCharge>> it = ACTIVE_CHARGES.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, CryoCharge> entry = it.next();
			CryoCharge charge = entry.getValue();
			if (charge.level != level) {
				continue;
			}
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.level() != level
					|| !player.isUsingItem() || !(player.getMainHandItem().getItem() instanceof GlacierPikeItem)
					|| charge.ticks >= MAX_CHARGE_TICKS) {
				if (player != null) {
					player.getCooldowns().addCooldown(player.getMainHandItem(), COOLDOWN_NORMAL);
				}
				it.remove();
				continue;
			}

			charge.ticks++;
			// Allow gentle steering into the current horizontal look vector.
			Vec3 targetLook = HeavyWeapons.flatLook(player);
			Vec3 steered = charge.dir.scale(0.82).add(targetLook.scale(0.18));
			if (steered.lengthSqr() > 1.0e-4) {
				charge.dir = steered.normalize();
			}

			// Propel player forward on the icy cryo-thruster rail
			Vec3 currentVel = player.getDeltaMovement();
			double vy = player.onGround() ? 0.08 : Math.max(currentVel.y, -0.06);
			player.setDeltaMovement(charge.dir.x * THRUST_SPEED, vy, charge.dir.z * THRUST_SPEED);
			player.syncVelocity = true;
			player.resetFallDistance();

			// Spawn icy thruster rail particles behind player
			spawnIceRail(level, player, charge.dir);
			if (charge.ticks % 5 == 0) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 0.7f, 1.55f);
			}

			// Impale new mobs directly ahead of the pike
			AABB tipBox = player.getBoundingBox().expandTowards(charge.dir.scale(2.1)).inflate(0.65, 0.25, 0.65);
			DamageSource source = level.damageSources().playerAttack(player);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, tipBox, e -> HeavyWeapons.canHit(player, e))) {
				if (charge.impaledIds.add(target.getId())) {
					target.hurtServer(level, source, IMPALE_DAMAGE);
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), player);
					if (target.canFreeze()) {
						target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 60, target.getTicksFrozen() + 100));
					}
					level.playSound(null, target.getX(), target.getY(), target.getZ(),
							SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.95f, 1.35f);
					level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(), 14, 0.35, 0.35, 0.35, 0.06);
				}
			}

			// Carry impaled mobs along in front of the pike & check for solid wall impact!
			Vec3 carryPoint = player.position().add(charge.dir.scale(1.65));
			boolean wallHit = charge.ticks >= 3 && (player.horizontalCollision || isSolidWallAhead(level, carryPoint, charge.dir));
			boolean hadCarried = false;

			for (Integer id : charge.impaledIds) {
				if (!(level.getEntity(id) instanceof LivingEntity carried) || !carried.isAlive()) {
					continue;
				}
				hadCarried = true;
				if (!wallHit && carried.horizontalCollision && charge.ticks >= 3) {
					wallHit = true;
				}
				// Pull impaled target onto the pike tip
				Vec3 toTip = carryPoint.subtract(carried.position());
				if (toTip.lengthSqr() < 25.0) {
					carried.setDeltaMovement(toTip.x * 0.65 + charge.dir.x * 0.45, 0.08, toTip.z * 0.65 + charge.dir.z * 0.45);
					carried.syncVelocity = true;
				}
				if (charge.ticks % 6 == 0) {
					carried.damageCooldownTime = 0;
					carried.hurtServer(level, source, 2.0f);
				}
			}

			if (wallHit) {
				if (hadCarried) {
					triggerWallShatter(level, player, charge, carryPoint);
				} else {
					level.playSound(null, player.getX(), player.getY(), player.getZ(),
							SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85f, 0.9f);
				}
				it.remove();
				player.stopUsingItem();
				player.getCooldowns().addCooldown(player.getMainHandItem(), hadCarried ? COOLDOWN_SHATTER : COOLDOWN_NORMAL);
				player.getMainHandItem().hurtAndBreak(hadCarried ? 3 : 2, player, EquipmentSlot.MAINHAND);
			}
		}
	}

	private static boolean isSolidWallAhead(ServerLevel level, Vec3 point, Vec3 dir) {
		Vec3 probe = point.add(dir.scale(0.85));
		BlockPos lower = BlockPos.containing(probe.x, probe.y + 0.35, probe.z);
		BlockPos upper = lower.above();
		return isBlockingWall(level, lower) || isBlockingWall(level, upper);
	}

	private static boolean isBlockingWall(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && !state.getCollisionShape(level, pos).isEmpty();
	}

	private static void triggerWallShatter(ServerLevel level, ServerPlayer player, CryoCharge charge, Vec3 impact) {
		DamageSource source = level.damageSources().playerAttack(player);
		// 2x Shatter Damage on every impaled & wall-slammed mob!
		for (Integer id : charge.impaledIds) {
			if (!(level.getEntity(id) instanceof LivingEntity target) || !target.isAlive()) {
				continue;
			}
			target.damageCooldownTime = 0;
			target.hurtServer(level, source, WALL_SHATTER_DAMAGE);
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 90, 3), player);
			if (target.canFreeze()) {
				target.setTicksFrozen(target.getTicksRequiredToFreeze() + 140);
			}
			target.push(-charge.dir.x * 0.5, 0.45, -charge.dir.z * 0.5);
			target.syncVelocity = true;
		}

		// Ice Explosion AoE around the wall impact point!
		double radius = 3.8;
		AABB blastBox = new AABB(impact.x - radius, impact.y - 1.5, impact.z - radius,
				impact.x + radius, impact.y + 2.5, impact.z + radius);
		for (LivingEntity bystander : level.getEntitiesOfClass(LivingEntity.class, blastBox, e -> HeavyWeapons.canHit(player, e))) {
			if (charge.impaledIds.contains(bystander.getId())) {
				continue;
			}
			if (bystander.distanceToSqr(impact) <= radius * radius) {
				bystander.hurtServer(level, source, ICE_EXPLOSION_DAMAGE);
				bystander.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2), player);
				if (bystander.canFreeze()) {
					bystander.setTicksFrozen(Math.min(bystander.getTicksRequiredToFreeze() + 80, bystander.getTicksFrozen() + 120));
				}
			}
		}

		// Shattering ice explosion visuals & audio
		BlockParticleOption iceShards = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
		level.sendParticles(iceShards, impact.x, impact.y + 0.9, impact.z, 55, 1.4, 1.0, 1.4, 0.28);
		level.sendParticles(ParticleTypes.SNOWFLAKE, impact.x, impact.y + 0.8, impact.z, 40, 1.6, 1.0, 1.6, 0.14);
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.8, impact.z, 2, 0.6, 0.4, 0.6, 0.0);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.3f, 0.85f);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.1f, 1.2f);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.2f, 0.8f);

		player.sendOverlayMessage(Component.translatable("message.tomyen.glacier_pike.wall_shatter").withStyle(ChatFormatting.AQUA));
	}

	private static void spawnIceRail(ServerLevel level, ServerPlayer player, Vec3 dir) {
		DustParticleOptions cyan = new DustParticleOptions(ICE_CYAN, 1.35f);
		DustParticleOptions frosty = new DustParticleOptions(ICE_WHITE, 1.1f);
		Vec3 right = new Vec3(-dir.z, 0.0, dir.x);
		Vec3 back = player.position().subtract(dir.scale(0.55));
		// Twin thruster exhaust trails + frosted ground rail
		for (double side : new double[]{-0.42, 0.42}) {
			double x = back.x + right.x * side;
			double z = back.z + right.z * side;
			level.sendParticles(cyan, x, back.y + 0.95, z, 2, 0.06, 0.06, 0.06, 0.0);
			level.sendParticles(ParticleTypes.SNOWFLAKE, x, back.y + 0.85, z, 2, 0.1, 0.1, 0.1, 0.04);
		}
		level.sendParticles(frosty, back.x, back.y + 0.15, back.z, 3, 0.35, 0.05, 0.35, 0.0);
		level.sendParticles(ParticleTypes.CLOUD, back.x, back.y + 0.9, back.z, 1, 0.15, 0.1, 0.15, 0.02);
	}

	static void clear() {
		ACTIVE_CHARGES.clear();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		SkyblockTooltip.ability(tooltip, "Cryo-Rail Charge", "HOLD RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Rocket-charge on an ice rail, impaling foes for ",
				SkyblockTooltip.hl("10", ChatFormatting.RED), " dmg. Wall-slams trigger ",
				SkyblockTooltip.hl("2x", ChatFormatting.GOLD), " shatter + ",
				SkyblockTooltip.hl("8", ChatFormatting.AQUA), " ice AoE.");
		SkyblockTooltip.cooldown(tooltip, "1.8s–2.6s");
	}
}
