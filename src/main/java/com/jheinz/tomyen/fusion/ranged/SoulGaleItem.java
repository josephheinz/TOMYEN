package com.jheinz.tomyen.fusion.ranged;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.fusion.FusionTooltipItem;
import com.jheinz.tomyen.leafblower.LeafBlowers;
import com.jheinz.tomyen.soul.Souls;

/**
 * Soul Gale (Leaf Blower + Soul Vacuum, Reactor Tier 1): "One blows leaves, one swallows souls. With power enough,
 * the wind howls with the dead."
 * <ul>
 * <li><b>Hold Right-Click:</b> Unleashes a roaring continuous 12-block Spectral Gale cone of howling cyan soul-fire
 * wind that blasts enemies backward, strips/deflects projectiles, deals continuous spectral damage (bonus vs unarmored
 * or undead!), and harvests souls from killed enemies into its canister ({@code SOUL_CHARGE} 0..20).</li>
 * <li><b>Shift+Right-Click:</b> Consumes stored souls (or fires on a longer cooldown when empty) to launch a massive
 * {@link SoulVortexEntity} that pulls mobs into a ghostly whirlwind before detonating in soul fire!</li>
 * </ul>
 */
public class SoulGaleItem extends Item {
	public static final int MAX_SOULS = 20;
	public static final int VORTEX_SOUL_COST = 4;
	public static final double GALE_RANGE = 12.0;
	private static final double GALE_COS = Math.cos(Math.toRadians(26.0));
	private static final float BASE_TICK_DAMAGE = 2.5f;
	private static final float BONUS_TICK_DAMAGE = 4.0f;
	private static final int EMPOWERED_VORTEX_COOLDOWN = 28;
	private static final int DRY_VORTEX_COOLDOWN = 70;
	private static final int BAR_COLOR = 0x3CE0E6;

	public SoulGaleItem(Properties properties) {
		super(properties);
	}

	public static int getSouls(ItemStack stack) {
		return Mth.clamp(stack.getOrDefault(RangedFusions.SOUL_CHARGE, 0), 0, MAX_SOULS);
	}

	public static void setSouls(ItemStack stack, int souls) {
		stack.set(RangedFusions.SOUL_CHARGE, Mth.clamp(souls, 0, MAX_SOULS));
	}

	/** Adds souls to the first Soul Gale carried by {@code player} (preferring held hands) and updates actionbar. */
	public static void harvestSouls(ServerLevel level, Player player, ItemStack preferredStack, int amount, Vec3 fromPos) {
		ItemStack targetStack = preferredStack.getItem() instanceof SoulGaleItem ? preferredStack : findSoulGale(player);
		if (targetStack.isEmpty()) {
			return;
		}
		int before = getSouls(targetStack);
		int after = Math.min(MAX_SOULS, before + amount);
		setSouls(targetStack, after);

		level.sendParticles(ParticleTypes.SOUL, fromPos.x, fromPos.y + 0.5, fromPos.z, 6, 0.25, 0.35, 0.25, 0.06);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				Souls.SOUL_WAIL, SoundSource.PLAYERS, 0.65f, 1.15f + level.getRandom().nextFloat() * 0.2f);
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendOverlayMessage(Component.translatable("item.tomyen.soul_gale.hud", after, MAX_SOULS)
					.withStyle(after >= VORTEX_SOUL_COST ? ChatFormatting.AQUA : ChatFormatting.DARK_AQUA));
		}
	}

	private static ItemStack findSoulGale(Player player) {
		if (player.getMainHandItem().getItem() instanceof SoulGaleItem) {
			return player.getMainHandItem();
		}
		if (player.getOffhandItem().getItem() instanceof SoulGaleItem) {
			return player.getOffhandItem();
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.getItem() instanceof SoulGaleItem) {
				return s;
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			return fireVortex(level, player, hand, stack);
		}
		player.startUsingItem(hand);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.9f, 0.9f);
		}
		return InteractionResult.CONSUME;
	}

	private InteractionResult fireVortex(Level level, Player player, InteractionHand hand, ItemStack stack) {
		int souls = getSouls(stack);
		boolean empowered = souls >= VORTEX_SOUL_COST || player.hasInfiniteMaterials();
		if (level instanceof ServerLevel serverLevel) {
			if (!player.hasInfiniteMaterials() && souls >= VORTEX_SOUL_COST) {
				setSouls(stack, souls - VORTEX_SOUL_COST);
			}
			int remaining = getSouls(stack);
			Vec3 nozzle = RangedFusions.muzzlePos(player);
			Vec3 look = player.getViewVector(1.0f);

			SoulVortexEntity vortex = new SoulVortexEntity(serverLevel, player, nozzle, empowered);
			vortex.launch(look.scale(SoulVortexEntity.SPEED));
			serverLevel.addFreshEntity(vortex);

			serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, nozzle.x, nozzle.y, nozzle.z,
					empowered ? 24 : 14, 0.3, 0.3, 0.3, 0.12);
			serverLevel.sendParticles(ParticleTypes.SOUL, nozzle.x, nozzle.y, nozzle.z,
					empowered ? 12 : 6, 0.25, 0.25, 0.25, 0.08);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					Souls.SOUL_WAIL, SoundSource.PLAYERS, 1.15f, empowered ? 0.78f : 1.05f);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.05f, empowered ? 0.72f : 0.95f);

			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.translatable("item.tomyen.soul_gale.hud", remaining, MAX_SOULS)
						.withStyle(empowered ? ChatFormatting.AQUA : ChatFormatting.GRAY));
			}
			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(empowered ? 3 : 2, player, hand);
			}
		}
		player.getCooldowns().addCooldown(stack, empowered ? EMPOWERED_VORTEX_COOLDOWN : DRY_VORTEX_COOLDOWN);
		return InteractionResult.SUCCESS;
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
		int held = getUseDuration(stack, entity) - ticksRemaining;
		Vec3 nozzle = RangedFusions.muzzlePos(player);
		Vec3 dir = player.getViewVector(1.0f);

		if (level.isClientSide()) {
			spawnClientGaleParticles(level, nozzle, dir);
			return;
		}

		ServerLevel serverLevel = (ServerLevel) level;
		long now = serverLevel.getGameTime();
		boolean damageTick = (held % 5) == 0;

		// Roaring blower + howling soul audio cadence
		if (held % 10 == 0) {
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					LeafBlowers.ENGINE, SoundSource.PLAYERS, 0.55f, 1.15f);
		}
		if (held % 16 == 0) {
			serverLevel.playSound(null, nozzle.x, nozzle.y, nozzle.z,
					SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.75f,
					0.85f + serverLevel.getRandom().nextFloat() * 0.3f);
		}

		// Server-side ghostly particles visible to nearby players
		if (held % 2 == 0) {
			Vec3 mid = nozzle.add(dir.scale(2.5));
			serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mid.x, mid.y, mid.z, 3, 0.45, 0.35, 0.45, 0.08);
			if (held % 4 == 0) {
				Vec3 far = nozzle.add(dir.scale(6.0));
				serverLevel.sendParticles(ParticleTypes.SOUL, far.x, far.y, far.z, 2, 0.7, 0.5, 0.7, 0.06);
			}
		}

		// Cone push, projectile strip/deflect, spectral damage, and soul harvesting!
		AABB box = new AABB(nozzle, nozzle.add(dir.scale(GALE_RANGE))).inflate(GALE_RANGE * 0.45);
		DamageSource magicSrc = serverLevel.damageSources().indirectMagic(player, player);

		for (Entity e : serverLevel.getEntities(player, box, ent -> !ent.isSpectator() && !ent.isRemoved())) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(nozzle);
			double dist = to.length();
			if (dist > GALE_RANGE || dist < 0.05) {
				continue;
			}
			if (to.scale(1.0 / dist).dot(dir) < GALE_COS && dist > 1.6) {
				continue;
			}
			float falloff = (float) Math.max(0.25, 1.0 - dist / GALE_RANGE);

			// Strip / reflect incoming projectiles!
			if (e instanceof AbstractHurtingProjectile fireball) {
				double spd = Math.max(0.9, fireball.getDeltaMovement().length());
				fireball.setDeltaMovement(dir.scale(spd));
				fireball.accelerationPower = Math.abs(fireball.accelerationPower);
				fireball.needsSync = true;
				continue;
			}
			if (e instanceof Projectile proj && !(proj instanceof SoulVortexEntity)) {
				proj.setDeltaMovement(dir.scale(1.15).add(0.0, 0.15, 0.0));
				proj.needsSync = true;
				continue;
			}

			if (e instanceof ItemEntity || e instanceof ExperienceOrb) {
				Vec3 v = e.getDeltaMovement().add(dir.scale(0.14 * falloff));
				e.setDeltaMovement(v);
				e.needsSync = true;
				continue;
			}

			if (e instanceof LivingEntity living && RangedFusions.canDamage(player, living)) {
				double resist = 1.0 - Math.min(0.85, living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				double pushMag = 0.16 * falloff * resist;
				Vec3 v = living.getDeltaMovement().add(dir.x * pushMag, dir.y * pushMag * 0.55 + (living.onGround() ? 0.04 * falloff : 0.0), dir.z * pushMag);
				double flat = Math.sqrt(v.x * v.x + v.z * v.z);
				if (flat > 1.15) {
					v = new Vec3(v.x / flat * 1.15, v.y, v.z / flat * 1.15);
				}
				living.setDeltaMovement(v);
				living.needsSync = true;

				if (damageTick) {
					boolean aliveBefore = living.isAlive();
					boolean bonusTarget = living.getArmorValue() <= 4 || living.is(EntityTypeTags.UNDEAD);
					float dmg = (bonusTarget ? BONUS_TICK_DAMAGE : BASE_TICK_DAMAGE) * (0.65f + 0.35f * falloff);
					living.hurtServer(serverLevel, magicSrc, dmg);
					if (aliveBefore && !living.isAlive()) {
						int soulsGained = living.getMaxHealth() >= 30.0f ? 4 : 2;
						harvestSouls(serverLevel, player, stack, soulsGained, living.position());
					}
				}
			}
		}

		// Gentle durability wear & stat tick
		if (now % 20 == 0) {
			player.awardStat(Stats.ITEM_USED.get(this));
			if (!player.hasInfiniteMaterials()) {
				stack.hurtAndBreak(1, player, player.getUsedItemHand());
			}
		}
	}

	private static void spawnClientGaleParticles(Level level, Vec3 nozzle, Vec3 dir) {
		RandomSource rng = level.getRandom();
		for (int i = 0; i < 4; i++) {
			double spread = 0.16 + rng.nextDouble() * 0.24;
			Vec3 vel = dir.scale(0.55 + rng.nextDouble() * 0.45).add(
					(rng.nextDouble() - 0.5) * spread,
					(rng.nextDouble() - 0.5) * spread,
					(rng.nextDouble() - 0.5) * spread);
			level.addParticle(i == 0 ? ParticleTypes.SOUL : (i == 3 ? ParticleTypes.CLOUD : ParticleTypes.SOUL_FIRE_FLAME),
					nozzle.x, nozzle.y, nozzle.z, vel.x, vel.y, vel.z);
		}
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return getSouls(stack) > 0;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13.0f * (getSouls(stack) / (float) MAX_SOULS));
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BAR_COLOR;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		FusionTooltipItem.appendFusionLines(tooltip,
				"item.tomyen.soul_gale.gale",
				"item.tomyen.soul_gale.vortex");
		int souls = getSouls(stack);
		tooltip.accept(Component.translatable("item.tomyen.soul_gale.souls", souls, MAX_SOULS)
				.withStyle(ChatFormatting.AQUA));
	}
}
