package com.jheinz.tomyen.worldevents.fishrain;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.fishing.FishSize;
import com.jheinz.tomyen.fishing.Fishing;
import com.jheinz.tomyen.fishing.FishingRecords;
import com.jheinz.tomyen.fishing.FishingSpecies;
import com.jheinz.tomyen.fishing.RodHook;
import com.jheinz.tomyen.fishing.TrophyFish;

/**
 * A tumbling fish falling out of the rainclouds during a Raining Fish event.
 * <ul>
 * <li>While airborne, leaves water splash trails and can be snagged mid-air within {@value #CATCH_RADIUS} blocks by any
 * vanilla {@link FishingHook} or TOMYEN {@link RodHook} for a celebratory "Sky-Caught!" bonus, XP, and Trophy chance.</li>
 * <li>Upon hitting the ground, splashes water and flops briefly before dropping as a regular fish item.</li>
 * </ul>
 */
public class SkyFishEntity extends Entity {
	/** Snag radius around an airborne sky-fish for both vanilla FishingHook and TOMYEN RodHook. */
	public static final double CATCH_RADIUS = 2.4;
	private static final int MAX_AIR_TICKS = 400;
	private static final int FLOP_DURATION = 34;

	private static final EntityDataAccessor<ItemStack> DATA_FISH =
			SynchedEntityData.defineId(SkyFishEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<Boolean> DATA_LANDED =
			SynchedEntityData.defineId(SkyFishEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_SPIN_SPEED =
			SynchedEntityData.defineId(SkyFishEntity.class, EntityDataSerializers.FLOAT);

	private int flopTicks;

	public SkyFishEntity(EntityType<? extends SkyFishEntity> type, Level level) {
		super(type, level);
	}

	public SkyFishEntity(Level level, double x, double y, double z, ItemStack fish) {
		super(RainingFish.SKY_FISH, level);
		setPos(x, y, z);
		setFishItem(fish);
		entityData.set(DATA_SPIN_SPEED, (random.nextBoolean() ? 1.0f : -1.0f) * (14.0f + random.nextFloat() * 12.0f));
		setDeltaMovement(
				(random.nextDouble() - 0.5) * 0.09,
				-0.22 - random.nextDouble() * 0.08,
				(random.nextDouble() - 0.5) * 0.09);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_FISH, new ItemStack(Items.COD));
		builder.define(DATA_LANDED, false);
		builder.define(DATA_SPIN_SPEED, 18.0f);
	}

	public ItemStack getFishItem() {
		ItemStack stack = entityData.get(DATA_FISH);
		return stack.isEmpty() ? new ItemStack(Items.COD) : stack;
	}

	public void setFishItem(ItemStack stack) {
		entityData.set(DATA_FISH, stack.isEmpty() ? new ItemStack(Items.COD) : stack.copyWithCount(1));
	}

	public boolean isLanded() {
		return entityData.get(DATA_LANDED);
	}

	public float getSpinSpeed() {
		return entityData.get(DATA_SPIN_SPEED);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128.0 * 128.0;
	}

	@Override
	public void tick() {
		super.tick();

		if (isLanded()) {
			tickFlopping();
			return;
		}

		// Gentle terminal velocity so players have time to spot and snag falling fish mid-air.
		Vec3 vel = getDeltaMovement();
		double vy = Math.max(-0.30, vel.y - 0.012);
		setDeltaMovement(vel.x * 0.99, vy, vel.z * 0.99);
		move(MoverType.SELF, getDeltaMovement());

		if (level().isClientSide()) {
			if (random.nextInt(2) == 0) {
				level().addParticle(ParticleTypes.FALLING_WATER,
						getX() + (random.nextDouble() - 0.5) * 0.35,
						getY() + 0.25,
						getZ() + (random.nextDouble() - 0.5) * 0.35,
						0.0, 0.0, 0.0);
			}
			if (random.nextInt(6) == 0) {
				level().addParticle(ParticleTypes.SPLASH, getX(), getY() + 0.2, getZ(), 0.0, 0.04, 0.0);
			}
			return;
		}

		ServerLevel serverLevel = (ServerLevel) level();

		// Check for mid-air snag by any vanilla FishingHook OR TOMYEN RodHook!
		if (tryMidAirCatch(serverLevel)) {
			return;
		}

		if (isInWater()) {
			serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.2, getZ(), 16, 0.3, 0.15, 0.3, 0.15);
			serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 0.65f, 1.25f);
			dropFishAndDiscard(serverLevel);
			return;
		}

		if (onGround() || verticalCollision) {
			entityData.set(DATA_LANDED, true);
			flopTicks = 0;
			setDeltaMovement((random.nextDouble() - 0.5) * 0.14, 0.22, (random.nextDouble() - 0.5) * 0.14);
			serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.15, getZ(), 14, 0.25, 0.1, 0.25, 0.12);
			serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 0.55f, 1.3f);
			serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.COD_FLOP, SoundSource.WEATHER, 0.7f, 0.9f + random.nextFloat() * 0.25f);
			return;
		}

		if (tickCount > MAX_AIR_TICKS || getY() < serverLevel.getMinY()) {
			discard();
		}
	}

	private void tickFlopping() {
		Vec3 vel = getDeltaMovement();
		setDeltaMovement(vel.x * 0.88, vel.y - 0.05, vel.z * 0.88);
		move(MoverType.SELF, getDeltaMovement());

		if (level() instanceof ServerLevel serverLevel) {
			flopTicks++;
			if (onGround() && flopTicks % 10 == 4 && flopTicks < FLOP_DURATION - 4) {
				setDeltaMovement((random.nextDouble() - 0.5) * 0.18, 0.24, (random.nextDouble() - 0.5) * 0.18);
				serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.1, getZ(), 5, 0.15, 0.05, 0.15, 0.06);
				serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.COD_FLOP, SoundSource.WEATHER,
						0.6f, 0.95f + random.nextFloat() * 0.25f);
			}
			if (flopTicks >= FLOP_DURATION || isInWater()) {
				dropFishAndDiscard(serverLevel);
			}
		}
	}

	private boolean tryMidAirCatch(ServerLevel serverLevel) {
		List<FishingHook> hooks = serverLevel.getEntitiesOfClass(
				FishingHook.class, getBoundingBox().inflate(CATCH_RADIUS + 0.5));
		if (hooks.isEmpty()) {
			return false;
		}
		Vec3 center = position().add(0.0, 0.25, 0.0);
		double maxDistSq = CATCH_RADIUS * CATCH_RADIUS;
		for (FishingHook hook : hooks) {
			if (!hook.isAlive() || hook.isRemoved()) {
				continue;
			}
			if (hook instanceof RodHook rodHook && rodHook.isFighting()) {
				continue;
			}
			if (hook.position().distanceToSqr(center) > maxDistSq) {
				continue;
			}
			if (hook.getPlayerOwner() instanceof ServerPlayer player) {
				performSkyCatch(serverLevel, player, hook);
				return true;
			}
		}
		return false;
	}

	private void performSkyCatch(ServerLevel serverLevel, ServerPlayer player, FishingHook hook) {
		ItemStack baseFish = getFishItem().copy();
		float trophyChance = 0.22f + Math.max(0.0f, (float) player.getLuck()) * 0.05f;
		if (hook instanceof RodHook rodHook) {
			trophyChance += rodHook.stats().tier() * 0.04f;
		}
		trophyChance = Math.min(0.55f, trophyChance);

		boolean isTrophy = random.nextFloat() < trophyChance;
		ItemStack reward = baseFish;
		float trophyWeight = 0.0f;
		if (isTrophy) {
			FishingSpecies species = FishingSpecies.forItem(baseFish.getItem());
			long day = TrophyFish.day(serverLevel);
			if (species != null && species.size() != null) {
				FishSize size = species.size();
				trophyWeight = FishSize.round(size.at(0.85 + random.nextDouble() * 0.145));
				reward = TrophyFish.make(baseFish, new TrophyFish(trophyWeight, size.avg(), player.getScoreboardName(), day));
				FishingRecords.submit(player, species.id().toString(), trophyWeight, day);
			} else {
				float avg = fallbackAverageWeight(baseFish.getItem());
				trophyWeight = FishSize.round(avg * (1.85f + random.nextFloat() * 1.15f));
				reward = TrophyFish.make(baseFish, new TrophyFish(trophyWeight, avg, player.getScoreboardName(), day));
			}
		}

		Component displayName = reward.getHoverName();
		player.getInventory().placeItemBackInInventory(reward, Prediction.SERVER_ONLY);
		player.giveExperiencePoints(isTrophy ? 35 : 15);

		// Celebratory chime & water-sparkle burst!
		serverLevel.playSound(null, getX(), getY(), getZ(), Fishing.CATCH_SPLASH, SoundSource.PLAYERS, 0.9f, 1.25f);
		serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85f, 1.35f);
		serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f,
				isTrophy ? 1.5f : 1.25f);

		serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.25, getZ(), 24, 0.4, 0.35, 0.4, 0.2);
		serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.25, getZ(), 14, 0.35, 0.35, 0.35, 0.08);
		serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.25, getZ(), isTrophy ? 20 : 10, 0.35, 0.35, 0.35, 0.08);
		if (isTrophy) {
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.2, player.getZ(), 12, 0.5, 0.5, 0.5, 0.05);
		}

		Component banner = isTrophy
				? Component.translatable("message.tomyen.sky_caught.trophy", displayName, FishSize.format(trophyWeight)).withStyle(ChatFormatting.GOLD)
				: Component.translatable("message.tomyen.sky_caught", displayName).withStyle(ChatFormatting.AQUA);
		player.sendOverlayMessage(banner);

		AdvancementHolder advancement = serverLevel.getServer().getAdvancements().get(MyMod.id("exploration/raining_fish"));
		if (advancement != null) {
			player.getAdvancements().award(advancement, "sky_caught_fish");
		}

		hook.discard();
		discard();
	}

	private static float fallbackAverageWeight(Item item) {
		if (item == Items.SALMON) {
			return 8.0f;
		}
		if (item == Items.COD) {
			return 3.5f;
		}
		if (item == Items.PUFFERFISH) {
			return 1.8f;
		}
		if (item == Items.TROPICAL_FISH) {
			return 0.4f;
		}
		return 3.0f;
	}

	private void dropFishAndDiscard(ServerLevel serverLevel) {
		ItemEntity drop = new ItemEntity(serverLevel, getX(), getY() + 0.1, getZ(), getFishItem().copy());
		drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.1, 0.15, (random.nextDouble() - 0.5) * 0.1);
		drop.setDefaultPickUpDelay();
		serverLevel.addFreshEntity(drop);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith(@Nullable Entity other) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(DATA_LANDED, input.getBooleanOr("landed", false));
		flopTicks = input.getIntOr("flop_ticks", 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putBoolean("landed", isLanded());
		output.putInt("flop_ticks", flopTicks);
	}
}
