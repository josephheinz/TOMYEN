package com.jheinz.tomyen.mobs.machines;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.herbalism.Herbalism;
import com.jheinz.tomyen.sodajetpack.SodaJetpacks;

/**
 * Vending Mimic: retro teal-and-cream village snack vending machine with a glowing snack display window.
 * Starts dormant/disguised (closed jaw, folded stubby pipe legs).
 * <ul>
 *   <li>Right-Click with an Emerald while calm: dispenses a fun random snack/drink (80%) or jams &amp; starts rumbling (20%).</li>
 *   <li>Attack it or Shift+Right-Click empty-handed ("shake the machine"): jaw hinges wide open exposing metal teeth and glowing red interior eyes, stubby pipe legs pop out, and it lunges chomping!</li>
 * </ul>
 */
public class VendingMimic extends Monster {
	public static final byte STATE_DORMANT = 0;
	public static final byte STATE_RUMBLING = 1;
	public static final byte STATE_HOSTILE = 2;

	private static final int RUMBLE_TICKS = 40;
	private static final int CALM_TICKS = 300;
	private static final double LONER_RADIUS = 64.0;
	private static final int SPAWN_CHANCE = 4;

	private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(VendingMimic.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_BITE_TICKS = SynchedEntityData.defineId(VendingMimic.class,
			EntityDataSerializers.INT);

	// Server side
	private int rumbleTimer;
	private int calmTimer;
	private @Nullable Player jamProvoker;

	// Client animation smoothing
	private float openAmount;
	private float openAmountO;

	public VendingMimic(EntityType<? extends VendingMimic> type, Level level) {
		super(type, level);
		xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 45.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.45)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.ATTACK_KNOCKBACK, 0.8)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_DORMANT);
		builder.define(DATA_BITE_TICKS, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new MimicChompGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75) {
			@Override
			public boolean canUse() {
				return isHostileState() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return isHostileState() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0f) {
			@Override
			public boolean canUse() {
				return isHostileState() && super.canUse();
			}
		});

		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	public static boolean checkVendingMimicSpawnRules(EntityType<VendingMimic> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (!checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		BlockState ground = level.getBlockState(pos.below());
		boolean goodGround = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT_PATH) || ground.is(Blocks.COBBLESTONE)
				|| ground.is(BlockTags.SNOW) || ground.is(BlockTags.DIRT);
		return random.nextInt(SPAWN_CHANCE) == 0
				&& level.canSeeSky(pos)
				&& goodGround
				&& level.getEntitiesOfClass(VendingMimic.class, new AABB(pos).inflate(LONER_RADIUS)).isEmpty();
	}

	@Override
	public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
		return true;
	}

	// --- State accessors --------------------------------------------------------------------------------------

	public byte mimicState() {
		return entityData.get(DATA_STATE);
	}

	public void setMimicState(byte state) {
		entityData.set(DATA_STATE, state);
	}

	public boolean isDormant() {
		return mimicState() == STATE_DORMANT;
	}

	public boolean isRumbling() {
		return mimicState() == STATE_RUMBLING;
	}

	public boolean isHostileState() {
		return mimicState() == STATE_HOSTILE;
	}

	public int biteTicks() {
		return entityData.get(DATA_BITE_TICKS);
	}

	public float openAmount(float partialTicks) {
		return Mth.lerp(partialTicks, openAmountO, openAmount);
	}

	public void wakeUp(@Nullable LivingEntity provoker) {
		if (isHostileState()) {
			if (provoker != null && provoker.isAlive()) {
				setTarget(provoker);
			}
			return;
		}
		setMimicState(STATE_HOSTILE);
		rumbleTimer = 0;
		calmTimer = 0;
		jamProvoker = null;
		if (provoker != null && provoker.isAlive() && !(provoker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
			setTarget(provoker);
		}
		if (level() instanceof ServerLevel serverLevel) {
			serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.HOSTILE, 1.3f, 0.55f);
			serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9f, 1.45f);
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 18, 0.45, 0.45, 0.45, 0.12);
			serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.55), getZ(), 8, 0.35, 0.3, 0.35, 0.03);
		}
	}

	// --- Interactive Gameplay ---------------------------------------------------------------------------------

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (isHostileState()) {
			return super.mobInteract(player, hand);
		}
		ItemStack held = player.getItemInHand(hand);

		// Shift + Right-Click empty-handed: shake the vending machine -> instant wake-up!
		if (player.isShiftKeyDown() && held.isEmpty()) {
			if (level() instanceof ServerLevel) {
				if (player instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.vending_mimic.shook").withStyle(ChatFormatting.RED));
				}
				wakeUp(player);
			}
			return InteractionResult.SUCCESS;
		}

		// Right-Click with an Emerald while calm: vend a snack (or 20% jam & rumble!)
		if (isDormant() && held.is(Items.EMERALD)) {
			if (level() instanceof ServerLevel serverLevel) {
				if (!player.hasInfiniteMaterials()) {
					held.shrink(1);
				}
				if (random.nextFloat() < 0.20f) {
					// Jammed!
					setMimicState(STATE_RUMBLING);
					rumbleTimer = RUMBLE_TICKS;
					jamProvoker = player;
					serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.HOSTILE, 1.0f, 0.65f);
					serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.4f, 0.7f);
					serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY(0.55), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
					if (player instanceof ServerPlayer sp) {
						sp.sendOverlayMessage(Component.translatable("message.tomyen.vending_mimic.jammed").withStyle(ChatFormatting.GOLD));
					}
				} else {
					dispenseSnack(serverLevel, player);
				}
			}
			return InteractionResult.SUCCESS;
		}

		return super.mobInteract(player, hand);
	}

	private void dispenseSnack(ServerLevel level, Player player) {
		ItemStack snack = rollSnack();
		float yawRad = yBodyRot * Mth.DEG_TO_RAD;
		double fx = -Mth.sin(yawRad);
		double fz = Mth.cos(yawRad);
		ItemEntity drop = new ItemEntity(level, getX() + fx * 0.65, getY() + 0.45, getZ() + fz * 0.65, snack);
		Vec3 toward = player.position().subtract(position()).horizontal();
		if (toward.lengthSqr() > 1.0E-4) {
			toward = toward.normalize().scale(0.18);
		} else {
			toward = new Vec3(fx * 0.18, 0.0, fz * 0.18);
		}
		drop.setDeltaMovement(toward.x, 0.22, toward.z);
		level.addFreshEntity(drop);

		level.playSound(null, getX(), getY(), getZ(), SoundEvents.DISPENSER_DISPENSE, SoundSource.NEUTRAL, 1.0f, 1.15f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.NEUTRAL, 0.7f, 1.4f);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX() + fx * 0.55, getY() + 0.9, getZ() + fz * 0.55, 5, 0.25, 0.25, 0.25, 0.02);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.translatable("message.tomyen.vending_mimic.vended", snack.getHoverName())
					.withStyle(ChatFormatting.AQUA));
		}
	}

	private ItemStack rollSnack() {
		return switch (random.nextInt(10)) {
			case 0, 1 -> new ItemStack(Items.COOKIE, 2 + random.nextInt(3));
			case 2 -> new ItemStack(Items.GOLDEN_CARROT, 1);
			case 3 -> new ItemStack(Items.PUMPKIN_PIE, 1);
			case 4 -> new ItemStack(Items.HONEY_BOTTLE, 1);
			case 5 -> new ItemStack(SodaJetpacks.FIZZ_CHARGE, 1);
			case 6 -> new ItemStack(Herbalism.CALMING_TEA, 1);
			case 7 -> new ItemStack(Herbalism.VIGOR_TONIC, 1);
			case 8 -> new ItemStack(Items.SWEET_BERRIES, 3 + random.nextInt(3));
			default -> new ItemStack(Items.MELON_SLICE, 3 + random.nextInt(3));
		};
	}

	// --- Ticking & Combat -------------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			openAmountO = openAmount;
			float targetOpen = switch (mimicState()) {
				case STATE_HOSTILE -> 1.0f;
				case STATE_RUMBLING -> 0.22f + 0.08f * Mth.sin(tickCount * 1.4f);
				default -> 0.0f;
			};
			openAmount = Mth.approach(openAmount, targetOpen, isHostileState() ? 0.22f : 0.12f);
			if (isRumbling() && random.nextInt(3) == 0) {
				level().addParticle(ParticleTypes.SMOKE, getRandomX(0.6), getY(0.65), getRandomZ(0.6), 0.0, 0.04, 0.0);
			}
			if (isHostileState() && random.nextInt(14) == 0) {
				level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getY(0.55), getRandomZ(0.5), 0.0, 0.02, 0.0);
			}
			return;
		}

		int bite = biteTicks();
		if (bite > 0) {
			entityData.set(DATA_BITE_TICKS, bite - 1);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		byte state = mimicState();
		if (state == STATE_DORMANT) {
			getNavigation().stop();
			setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
			setTarget(null);
			return;
		}
		if (state == STATE_RUMBLING) {
			getNavigation().stop();
			setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
			if (rumbleTimer % 8 == 0) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.COPPER_GRATE_HIT, SoundSource.HOSTILE, 0.85f,
						0.7f + random.nextFloat() * 0.4f);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 5, 0.35, 0.3, 0.35, 0.05);
			}
			if (--rumbleTimer <= 0) {
				Player target = (jamProvoker != null && jamProvoker.isAlive()) ? jamProvoker
						: level.getNearestPlayer(this, 14.0);
				wakeUp(target);
			}
			return;
		}
		// STATE_HOSTILE: return to dormant disguise if calm for a while
		if (getTarget() == null || !getTarget().isAlive()) {
			if (++calmTimer >= CALM_TICKS) {
				setMimicState(STATE_DORMANT);
				calmTimer = 0;
				playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.9f, 0.7f);
			}
		} else {
			calmTimer = 0;
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
			wakeUp(attacker);
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		entityData.set(DATA_BITE_TICKS, 10);
		playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.1f, 0.65f);
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.9f, 0.9f + random.nextFloat() * 0.2f);
		}
		return hit;
	}

	@Override
	public boolean isPushable() {
		return isHostileState() && super.isPushable();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putByte("MimicState", mimicState());
		output.putInt("RumbleTimer", rumbleTimer);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setMimicState(input.getByteOr("MimicState", STATE_DORMANT));
		rumbleTimer = input.getIntOr("RumbleTimer", 0);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return isHostileState() ? SoundEvents.IRON_TRAPDOOR_OPEN : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 160;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (isHostileState()) {
			playSound(SoundEvents.IRON_GOLEM_STEP, 0.7f, 1.2f);
		}
	}

	/** Chomping lunge attack goal active only when woken up. */
	private static final class MimicChompGoal extends MeleeAttackGoal {
		private final VendingMimic mimic;
		private int lungeCooldown;

		MimicChompGoal(VendingMimic mimic) {
			super(mimic, 1.25, true);
			this.mimic = mimic;
		}

		@Override
		public boolean canUse() {
			return mimic.isHostileState() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return mimic.isHostileState() && super.canContinueToUse();
		}

		@Override
		public void tick() {
			super.tick();
			LivingEntity target = mimic.getTarget();
			if (target == null) {
				return;
			}
			if (lungeCooldown > 0) {
				lungeCooldown--;
			}
			double distSq = mimic.distanceToSqr(target);
			if (lungeCooldown <= 0 && mimic.onGround() && distSq > 6.0 && distSq < 36.0) {
				Vec3 leap = target.position().subtract(mimic.position()).horizontal();
				if (leap.lengthSqr() > 1.0E-4) {
					leap = leap.normalize().scale(0.55);
					mimic.setDeltaMovement(leap.x, 0.34, leap.z);
					mimic.playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.8f, 0.9f);
					lungeCooldown = 50;
				}
			}
		}
	}
}
