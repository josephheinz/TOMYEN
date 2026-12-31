package com.jheinz.tomyen.mobs.uranium;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.CowSoundVariant;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Two-Headed Cow: a friendly Overworld uranium mutant with mottled brown/cream fur, glowing toxic-lime patches,
 * a faintly glowing green udder, and two independently animated heads.
 *
 * <p>Follows and breeds on Wheat just like a vanilla cow. Right-clicking an adult with an Empty Bucket milks an
 * {@link UraniumMobs#ANTI_RADIATION_MILK_BUCKET} (60-second cooldown per cow).
 */
public class TwoHeadedCow extends Animal {
	/** 60-second cooldown between Anti-Radiation Milk buckets per cow. */
	public static final int MILK_COOLDOWN_TICKS = 60 * 20;
	private static final DustParticleOptions RADIOACTIVE_MOTE = new DustParticleOptions(0x88FF66, 0.7f);

	private static final EntityDataAccessor<Boolean> DATA_MILK_READY = SynchedEntityData.defineId(
			TwoHeadedCow.class, EntityDataSerializers.BOOLEAN);

	private int milkCooldown;

	public TwoHeadedCow(EntityType<? extends TwoHeadedCow> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MILK_READY, true);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new PanicGoal(this, 2.0));
		goalSelector.addGoal(2, new BreedGoal(this, 1.0));
		goalSelector.addGoal(3, new TemptGoal(this, 1.25, stack -> stack.is(Items.WHEAT), false));
		goalSelector.addGoal(4, new FollowParentGoal(this, 1.25));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	public boolean isMilkReady() {
		return entityData.get(DATA_MILK_READY);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("MilkCooldown", milkCooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		milkCooldown = Math.max(0, input.getIntOr("MilkCooldown", 0));
		entityData.set(DATA_MILK_READY, milkCooldown <= 0);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide()) {
			if (milkCooldown > 0) {
				milkCooldown--;
				if (milkCooldown == 0) {
					entityData.set(DATA_MILK_READY, true);
				}
			}
		} else if (isAlive()) {
			// Subtle glowing toxic-lime motes drifting off radioactive spots (and extra sparkle when milk is ready).
			if (random.nextInt(12) == 0) {
				level().addParticle(RADIOACTIVE_MOTE,
						getRandomX(0.75), getY() + 0.55 + random.nextDouble() * 0.65, getRandomZ(0.75),
						0.0, 0.025, 0.0);
			}
			if (!isBaby() && isMilkReady() && random.nextInt(18) == 0) {
				level().addParticle(RADIOACTIVE_MOTE,
						getRandomX(0.35), getY() + 0.35, getRandomZ(0.35),
						0.0, 0.015, 0.0);
			}
		}
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(Items.WHEAT);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(Items.BUCKET) && !isBaby()) {
			if (!level().isClientSide()) {
				if (milkCooldown <= 0) {
					player.playSound(SoundEvents.COW_MILK, 1.0f, 1.0f);
					ItemStack filled = ItemUtils.createFilledResult(stack, player, new ItemStack(UraniumMobs.ANTI_RADIATION_MILK_BUCKET));
					player.setItemInHand(hand, filled);
					milkCooldown = MILK_COOLDOWN_TICKS;
					entityData.set(DATA_MILK_READY, false);
					if (level() instanceof ServerLevel serverLevel) {
						serverLevel.sendParticles(RADIOACTIVE_MOTE, getX(), getY() + 0.6, getZ(), 10, 0.35, 0.25, 0.35, 0.03);
					}
				} else {
					int secondsLeft = Math.max(1, (milkCooldown + 19) / 20);
					playSound(cowSounds().ambientSound().value(), 0.7f, 1.25f);
					if (player instanceof ServerPlayer serverPlayer) {
						serverPlayer.sendOverlayMessage(Component.translatable("message.tomyen.two_headed_cow.cooldown", secondsLeft)
								.withStyle(ChatFormatting.YELLOW));
					}
				}
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return UraniumMobs.TWO_HEADED_COW.create(level, EntitySpawnReason.BREEDING);
	}

	private static CowSoundVariant cowSounds() {
		return SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return cowSounds().ambientSound().value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return cowSounds().hurtSound().value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return cowSounds().deathSound().value();
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(cowSounds().stepSound().value(), 0.15f, 1.0f);
	}

	@Override
	protected float getSoundVolume() {
		return 0.4f;
	}

	@Override
	public float getVoicePitch() {
		return isBaby() ? 1.45f : 0.9f + (random.nextFloat() - random.nextFloat()) * 0.12f;
	}
}
