package com.jheinz.tomyen.mobs.uranium;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.jheinz.tomyen.uranium.Radiation;
import com.jheinz.tomyen.uranium.Uranium;

/**
 * Glowing Rat King: a tangled radial ring of radioactive mutant rats bound at the tails, lurking in deep caves
 * ({@code y < 10}, especially near {@link Uranium#URANIUM_ORES}).
 *
 * <p>Uses a 3-tier cluster size ({@code 3 -> 2 -> 1}):
 * <ul>
 * <li>Size 3 ("Glowing Rat King", 30 HP, scale 1.0): full 5-rat ring. Splits into 2 Size-2 clusters on death (and can
 * shed 1 Size-1 rat once on a heavy hit &ge; 8 damage).</li>
 * <li>Size 2 ("Glowing Rat Cluster", 16 HP, scale 0.75): 3-rat tangle. Splits into 2 Size-1 rats on death.</li>
 * <li>Size 1 ("Glowing Rat", 8 HP, scale 0.55): single fast mutant rat.</li>
 * </ul>
 */
public class GlowingRatKing extends Monster {
	public static final int MAX_CLUSTER_SIZE = 3;
	public static final int MIN_CLUSTER_SIZE = 1;
	private static final float HEAVY_HIT_SHED_THRESHOLD = 8.0f;
	private static final DustParticleOptions RAD_SPARK = new DustParticleOptions(0x6AFF3D, 0.75f);

	private static final EntityDataAccessor<Integer> DATA_CLUSTER_SIZE = SynchedEntityData.defineId(
			GlowingRatKing.class, EntityDataSerializers.INT);

	private boolean hasSplit;
	private boolean shedOnHeavyHit;

	public GlowingRatKing(EntityType<? extends GlowingRatKing> type, Level level) {
		super(type, level);
		xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CLUSTER_SIZE, MAX_CLUSTER_SIZE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Cluster size & tier stats ----------------------------------------------------------------------------

	public int getClusterSize() {
		return Mth.clamp(entityData.get(DATA_CLUSTER_SIZE), MIN_CLUSTER_SIZE, MAX_CLUSTER_SIZE);
	}

	public float renderScale() {
		return switch (getClusterSize()) {
			case 1 -> 0.55f;
			case 2 -> 0.75f;
			default -> 1.0f;
		};
	}

	public void setClusterSize(int size, boolean resetHealth) {
		int clamped = Mth.clamp(size, MIN_CLUSTER_SIZE, MAX_CLUSTER_SIZE);
		entityData.set(DATA_CLUSTER_SIZE, clamped);
		reapplyPosition();
		refreshDimensions();

		double maxHp;
		double speed;
		double damage;
		double kbRes;
		switch (clamped) {
			case 1 -> {
				maxHp = 8.0;
				speed = 0.35;
				damage = 2.5;
				kbRes = 0.0;
				xpReward = 2;
			}
			case 2 -> {
				maxHp = 16.0;
				speed = 0.30;
				damage = 3.5;
				kbRes = 0.1;
				xpReward = 5;
			}
			default -> {
				maxHp = 30.0;
				speed = 0.26;
				damage = 5.0;
				kbRes = 0.25;
				xpReward = 10;
			}
		}

		setAttr(Attributes.MAX_HEALTH, maxHp);
		setAttr(Attributes.MOVEMENT_SPEED, speed);
		setAttr(Attributes.ATTACK_DAMAGE, damage);
		setAttr(Attributes.KNOCKBACK_RESISTANCE, kbRes);
		if (resetHealth) {
			setHealth((float) maxHp);
		}
	}

	private void setAttr(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double value) {
		AttributeInstance instance = getAttribute(attr);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		if (DATA_CLUSTER_SIZE.equals(key)) {
			refreshDimensions();
		}
		super.onSyncedDataUpdated(key);
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return switch (getClusterSize()) {
			case 1 -> EntityDimensions.scalable(0.60f, 0.35f).withEyeHeight(0.22f);
			case 2 -> EntityDimensions.scalable(0.95f, 0.45f).withEyeHeight(0.28f);
			default -> super.getDefaultDimensions(pose);
		};
	}

	@Override
	protected Component getTypeName() {
		return switch (getClusterSize()) {
			case 1 -> Component.translatable("entity.tomyen.glowing_rat");
			case 2 -> Component.translatable("entity.tomyen.glowing_rat_cluster");
			default -> super.getTypeName();
		};
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData groupData) {
		setClusterSize(MAX_CLUSTER_SIZE, true);
		return super.finalizeSpawn(level, difficulty, reason, groupData);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("ClusterSize", getClusterSize());
		output.putBoolean("ShedUsed", shedOnHeavyHit);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		int size = input.getIntOr("ClusterSize", MAX_CLUSTER_SIZE);
		setClusterSize(size, false);
		shedOnHeavyHit = input.getBooleanOr("ShedUsed", false);
	}

	// --- Spawning (deep caves y < 10, boosted near Uranium Ore) -----------------------------------------------

	public static boolean checkGlowingRatKingSpawnRules(EntityType<GlowingRatKing> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!checkMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		if (pos.getY() >= 10) {
			return false;
		}
		if (nearUraniumOre(level, pos)) {
			return true;
		}
		// Still occasionally found in deep deepslate/stone caves away from uranium veins.
		return random.nextInt(3) == 0;
	}

	private static boolean nearUraniumOre(ServerLevelAccessor level, BlockPos pos) {
		BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
		for (int dx = -6; dx <= 6; dx += 2) {
			for (int dy = -4; dy <= 4; dy += 2) {
				for (int dz = -6; dz <= 6; dz += 2) {
					if (level.getBlockState(probe.setWithOffset(pos, dx, dy, dz)).is(Uranium.URANIUM_ORES)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	// --- Combat, radiation bite & splitting -------------------------------------------------------------------

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			int size = getClusterSize();
			if (living instanceof ServerPlayer player && !player.hasEffect(UraniumMobs.RADIATION_SHIELD)) {
				Radiation.irradiate(player, 200 * size);
			}
			living.addEffect(new MobEffectInstance(MobEffects.POISON, 60 + 20 * size, 0));
			living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100 + 20 * size, 0));
		}
		return hit;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && isAlive() && getClusterSize() == MAX_CLUSTER_SIZE && !shedOnHeavyHit && amount >= HEAVY_HIT_SHED_THRESHOLD) {
			shedOnHeavyHit = true;
			spawnSplitChild(level, MIN_CLUSTER_SIZE, 0.0f);
			playSound(SoundEvents.SILVERFISH_HURT, 1.0f, 1.35f);
			level.sendParticles(RAD_SPARK, getX(), getY() + 0.35, getZ(), 10, 0.35, 0.25, 0.35, 0.05);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!level().isClientSide() && !hasSplit && level() instanceof ServerLevel serverLevel) {
			int size = getClusterSize();
			if (size > MIN_CLUSTER_SIZE) {
				hasSplit = true;
				int childSize = size - 1;
				for (int i = 0; i < 2; i++) {
					float angle = (i == 0 ? -1.0f : 1.0f) * 1.2f + (random.nextFloat() - 0.5f) * 0.4f;
					spawnSplitChild(serverLevel, childSize, angle);
				}
				playSound(SoundEvents.SLIME_SQUISH, 1.0f, 1.1f + (MAX_CLUSTER_SIZE - childSize) * 0.15f);
				serverLevel.sendParticles(RAD_SPARK, getX(), getY() + 0.35, getZ(), 18, 0.45, 0.25, 0.45, 0.06);
			}
		}
	}

	private void spawnSplitChild(ServerLevel level, int childSize, float angleOffset) {
		GlowingRatKing child = UraniumMobs.GLOWING_RAT_KING.create(level, EntitySpawnReason.TRIGGERED);
		if (child == null) {
			return;
		}
		float yaw = (getYRot() * Mth.DEG_TO_RAD) + angleOffset;
		double offsetDist = 0.45;
		double cx = getX() + Mth.cos(yaw) * offsetDist;
		double cz = getZ() + Mth.sin(yaw) * offsetDist;
		child.snapTo(cx, getY() + 0.15, cz, random.nextFloat() * 360.0f, 0.0f);
		child.setClusterSize(childSize, true);
		child.setDeltaMovement(Mth.cos(yaw) * 0.22, 0.26, Mth.sin(yaw) * 0.22);
		if (hasCustomName()) {
			child.setCustomName(getCustomName());
			child.setCustomNameVisible(isCustomNameVisible());
		}
		if (getTarget() != null) {
			child.setTarget(getTarget());
		}
		level.addFreshEntity(child);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		// Full-size Rat King always guarantees at least 1 Raw Uranium in addition to the entity loot table.
		if (getClusterSize() == MAX_CLUSTER_SIZE) {
			spawnAtLocation(level, new ItemStack(Uranium.RAW_URANIUM, 1 + (random.nextFloat() < 0.35f ? 1 : 0)));
		}
	}

	// --- Ambient radioactive sparkles -------------------------------------------------------------------------

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() && isAlive()) {
			int size = getClusterSize();
			if (random.nextInt(size == 3 ? 3 : size == 2 ? 5 : 8) == 0) {
				double spread = 0.28 * size;
				level().addParticle(RAD_SPARK,
						getX() + (random.nextDouble() - 0.5) * spread * 2.0,
						getY() + 0.2 + random.nextDouble() * 0.45,
						getZ() + (random.nextDouble() - 0.5) * spread * 2.0,
						0.0, 0.03 + random.nextDouble() * 0.03, 0.0);
			}
			if (size >= 2 && random.nextInt(14) == 0) {
				level().addParticle(ParticleTypes.HAPPY_VILLAGER,
						getX() + (random.nextDouble() - 0.5) * 0.8,
						getY() + 0.35 + random.nextDouble() * 0.45,
						getZ() + (random.nextDouble() - 0.5) * 0.8,
						0.0, 0.04, 0.0);
			}
		}
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	public float getVoicePitch() {
		float base = switch (getClusterSize()) {
			case 1 -> 1.45f;
			case 2 -> 1.15f;
			default -> 0.85f;
		};
		return base + (random.nextFloat() - random.nextFloat()) * 0.12f;
	}
}
