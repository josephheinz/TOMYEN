package com.jheinz.tomyen.wyvern;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ravager-tier roaming elemental wyvern miniboss sharing the heavy knuckle-walking wyvern chassis
 * (2 hind legs + 2 braced clawed wing-limbs, zero separate forelegs).
 *
 * <p>No boss bar clutter; spawns rarely as a territorial loner (128-block spacing) across element-matched biomes.
 */
public class ElementalWyvern extends Monster {
	// --- Synced action states ---------------------------------------------------------------------------------
	public static final byte ACTION_IDLE = 0;
	public static final byte ACTION_MELEE = 1;
	public static final byte ACTION_WING_HOP = 2;
	public static final byte ACTION_SPECIAL_WINDUP = 3;
	public static final byte ACTION_SPECIAL_EXEC = 4;

	public static final int MELEE_TICKS = 18;
	public static final int MELEE_HIT_TICK = 10;
	public static final int HOP_MAX_TICKS = 28;
	public static final int EARTH_SLAM_WINDUP = 18;
	public static final int BREATH_WINDUP = 16;
	/** 1.2 seconds (24 ticks) spark telegraph on ground before the Lightning arc-bolt strikes. */
	public static final int LIGHTNING_WINDUP = 24;

	private static final double SPACING_RADIUS = 128.0;
	private static final DustParticleOptions STORM_SPARK_DUST = new DustParticleOptions(0x55EEFF, 1.15f);
	private static final DustParticleOptions EARTH_AMBER_DUST = new DustParticleOptions(0xD99A3B, 1.05f);

	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(
			ElementalWyvern.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER = SynchedEntityData.defineId(
			ElementalWyvern.class, EntityDataSerializers.INT);

	private final WyvernElement element;

	// Client animation smoothing
	private byte clientLastAction = ACTION_IDLE;
	private float clientAnimTicks;
	private float clientPrevAnimTicks;
	private float clientHopBlend;
	private float clientPrevHopBlend;

	public ElementalWyvern(EntityType<? extends ElementalWyvern> type, Level level) {
		super(type, level);
		this.element = Wyverns.elementForType(type);
		this.xpReward = 35;
		if (element == WyvernElement.FIRE) {
			setPathfindingMalus(PathType.LAVA, 0.0f);
		} else if (element == WyvernElement.ICE) {
			setPathfindingMalus(PathType.POWDER_SNOW, 0.0f);
		}
	}

	public static AttributeSupplier.Builder createAttributes(WyvernElement element) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, element.maxHealth())
				.add(Attributes.ARMOR, element.armor())
				.add(Attributes.ARMOR_TOUGHNESS, element == WyvernElement.EARTH ? 3.0 : 2.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, element.knockbackResistance())
				.add(Attributes.MOVEMENT_SPEED, element.movementSpeed())
				.add(Attributes.ATTACK_DAMAGE, element.attackDamage())
				.add(Attributes.ATTACK_KNOCKBACK, element == WyvernElement.EARTH ? 1.5 : 1.0)
				.add(Attributes.FOLLOW_RANGE, 36.0)
				.add(Attributes.STEP_HEIGHT, 1.15);
	}

	public WyvernElement getElement() {
		return element;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new WyvernAttackGoal(this));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.78));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 14.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Spawning (Rare-but-findable, daytime-friendly, open sky, 128-block spacing) --------------------------

	public static boolean checkWyvernSpawnRules(EntityType<ElementalWyvern> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return checkMobSpawnRules(type, level, reason, pos, random);
		}
		// Daytime-friendly: skip dark-only light check!
		// Require open sky on Overworld surface biomes; allow cavern/Nether ceilings where sky does not exist.
		boolean inNether = !level.dimensionType().hasSkyLight();
		boolean isDripstone = level.getBiome(pos).is(net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES);
		if (!inNether && !isDripstone && !level.canSeeSky(pos)) {
			return false;
		}
		BlockState ground = level.getBlockState(pos.below());
		if (ground.isAir() || ground.is(Blocks.BEDROCK) || ground.is(BlockTags.LEAVES)) {
			return false;
		}
		// Enforce 128-block spacing from any other elemental wyvern
		return level.getEntitiesOfClass(ElementalWyvern.class, new AABB(pos).inflate(SPACING_RADIUS)).isEmpty();
	}

	@Override
	public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
		return true;
	}

	// --- Synced Action State ----------------------------------------------------------------------------------

	public byte getAction() {
		return entityData.get(DATA_ACTION);
	}

	public int getAnimTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	void setAction(byte action, int timer) {
		entityData.set(DATA_ACTION, action);
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	void setAnimTimer(int timer) {
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	public int specialWindupTicks() {
		return switch (element) {
			case EARTH -> EARTH_SLAM_WINDUP;
			case FIRE, ICE -> BREATH_WINDUP;
			case LIGHTNING -> LIGHTNING_WINDUP;
		};
	}

	// --- Immunities & Damage ----------------------------------------------------------------------------------

	@Override
	public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return element != WyvernElement.ICE && super.canFreeze();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (element == WyvernElement.FIRE && source.is(DamageTypeTags.IS_FIRE)) {
			return false;
		}
		if (element == WyvernElement.ICE && source.is(DamageTypeTags.IS_FREEZING)) {
			return false;
		}
		if (element == WyvernElement.LIGHTNING && source.is(DamageTypeTags.IS_LIGHTNING)) {
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	// --- Combat Moves -----------------------------------------------------------------------------------------

	Vec3 mouthPosition() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		return position().add(fwdX * 1.45, 1.45, fwdZ * 1.45);
	}

	void performMeleeStrike(ServerLevel level, @Nullable LivingEntity target) {
		Vec3 maw = mouthPosition();
		level.playSound(null, maw.x, maw.y, maw.z, SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.25f, 0.92f);

		float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(maw, maw).inflate(2.0, 1.5, 2.0),
				e -> e != this && !(e instanceof ElementalWyvern) && isValidTarget(e))) {
			if (victim.hurtServer(level, src, dmg)) {
				Vec3 push = victim.position().subtract(position());
				push = new Vec3(push.x, 0.0, push.z);
				push = push.lengthSqr() < 1.0E-4 ? getLookAngle() : push.normalize();
				double kb = element == WyvernElement.EARTH ? 1.25 : 0.85;
				victim.knockback(kb, -push.x, -push.z, src, dmg);
				if (element == WyvernElement.FIRE) {
					victim.igniteForSeconds(2);
				} else if (element == WyvernElement.ICE) {
					victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0), this);
				}
				victim.needsSync = true;
			}
		}
	}

	void spawnLandingDust(ServerLevel level, int count) {
		BlockState ground = level.getBlockState(blockPosition().below());
		if (ground.isAir()) ground = Blocks.STONE.defaultBlockState();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
				getX(), getY() + 0.15, getZ(), count, 0.75, 0.1, 0.75, 0.15);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.2f, 0.7f);
	}

	void spawnSpecialWindupParticles(ServerLevel level, Vec3 lockedPos, int ticks) {
		switch (element) {
			case EARTH -> {
				if (ticks % 2 == 0) {
					level.sendParticles(EARTH_AMBER_DUST, getX(), getY() + 1.1, getZ(), 5, 0.9, 0.5, 0.9, 0.04);
				}
			}
			case FIRE -> {
				Vec3 maw = mouthPosition();
				level.sendParticles(ParticleTypes.FLAME, maw.x, maw.y, maw.z, 4, 0.35, 0.25, 0.35, 0.04);
				if (ticks % 3 == 0) {
					level.sendParticles(ParticleTypes.LAVA, maw.x, maw.y, maw.z, 1, 0.2, 0.15, 0.2, 0.02);
				}
			}
			case ICE -> {
				Vec3 maw = mouthPosition();
				level.sendParticles(ParticleTypes.SNOWFLAKE, maw.x, maw.y, maw.z, 5, 0.4, 0.3, 0.4, 0.03);
			}
			case LIGHTNING -> {
				// Clear 1.2s ground spark telegraph ring at locked target location!
				double radius = 2.4;
				int pts = 14;
				float spin = ticks * 0.22f;
				for (int i = 0; i < pts; i++) {
					float angle = spin + i * Mth.TWO_PI / pts;
					double rx = lockedPos.x + Mth.cos(angle) * radius;
					double rz = lockedPos.z + Mth.sin(angle) * radius;
					level.sendParticles(STORM_SPARK_DUST, rx, lockedPos.y + 0.12, rz, 1, 0.04, 0.02, 0.04, 0.0);
				}
				if (ticks % 3 == 0) {
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, lockedPos.x, lockedPos.y + 0.35, lockedPos.z,
							6, 1.0, 0.25, 1.0, 0.08);
				}
			}
		}
	}

	/** Earth Wyvern: Boulder-Tail Seismic Slam (short AoE knock-up + dust shockwave, NO block griefing). */
	void performEarthSeismicSlam(ServerLevel level) {
		Vec3 at = position();
		BlockState ground = level.getBlockState(blockPosition().below());
		if (ground.isAir()) ground = Blocks.COBBLESTONE.defaultBlockState();

		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.68f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1.8f, 0.65f);

		int ring = 32;
		for (int i = 0; i < ring; i++) {
			float angle = i * Mth.TWO_PI / ring;
			double cx = Mth.cos(angle);
			double cz = Mth.sin(angle);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
					at.x + cx * 1.4, at.y + 0.2, at.z + cz * 1.4, 2, 0.25, 0.2, 0.25, 0.35);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					at.x + cx * 2.2, at.y + 0.25, at.z + cz * 2.2, 1, 0.15, 0.1, 0.15, 0.03);
			if (i % 2 == 0) {
				level.sendParticles(EARTH_AMBER_DUST,
						at.x + cx * 3.0, at.y + 0.4, at.z + cz * 3.0, 1, 0.15, 0.15, 0.15, 0.02);
			}
		}

		double radius = 5.0;
		float slamDmg = 11.5f;
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(radius, 2.5, radius),
				e -> e != this && !(e instanceof ElementalWyvern) && isValidTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(at.x, victim.getY(), at.z));
			if (dist > radius) continue;
			float falloff = (float) Math.max(0.45, 1.0 - dist / (radius + 1.0));
			if (victim.hurtServer(level, src, slamDmg * falloff)) {
				Vec3 away = victim.position().subtract(at);
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.35 * falloff, -away.x, -away.z, src, slamDmg * falloff);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.58 * falloff, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/** Fire & Ice Wyverns: 3-bolt swept ember / frost shard volley (strictly non-griefing). */
	void fireElementalVolleyBolt(ServerLevel level, @Nullable LivingEntity target, int volleyIndex) {
		Vec3 maw = mouthPosition();
		Vec3 aimDir;
		if (target != null && target.isAlive()) {
			aimDir = target.getEyePosition().add(0.0, -0.35, 0.0).subtract(maw);
			aimDir = aimDir.lengthSqr() < 1.0E-4 ? getLookAngle() : aimDir.normalize();
		} else {
			aimDir = Vec3.directionFromRotation(0.0f, yBodyRot);
		}
		float fanAngle = (volleyIndex - 1) * (10.0f * Mth.DEG_TO_RAD);
		Vec3 sweptDir = aimDir.yRot(fanAngle).normalize();

		boolean ice = (element == WyvernElement.ICE);
		WyvernBreathProjectile bolt = new WyvernBreathProjectile(level, this, maw, ice);
		bolt.shoot(sweptDir.x, sweptDir.y, sweptDir.z, 1.35f, 1.6f);
		level.addFreshEntity(bolt);

		level.playSound(null, maw.x, maw.y, maw.z,
				ice ? SoundEvents.PLAYER_HURT_FREEZE : SoundEvents.BLAZE_SHOOT,
				SoundSource.HOSTILE, 1.25f, (ice ? 1.15f : 0.88f) + volleyIndex * 0.06f);
	}

	/** Lightning Wyvern: Telegraphed electric arc-bolt strike (zap damage, NO fire griefing!). */
	void performLightningArcBolt(ServerLevel level, Vec3 strikePos) {
		level.playSound(null, strikePos.x, strikePos.y, strikePos.z,
				SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.5f, 1.15f);
		level.playSound(null, strikePos.x, strikePos.y, strikePos.z,
				SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.1f, 1.35f);

		// Vertical jagged cyan electric pillar + ground burst (zero fire blocks placed!)
		for (int h = 0; h < 18; h++) {
			double jx = (random.nextDouble() - 0.5) * 0.45;
			double jz = (random.nextDouble() - 0.5) * 0.45;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
					strikePos.x + jx, strikePos.y + h * 0.55, strikePos.z + jz, 3, 0.12, 0.12, 0.12, 0.04);
			if (h % 2 == 0) {
				level.sendParticles(STORM_SPARK_DUST,
						strikePos.x + jx, strikePos.y + h * 0.55, strikePos.z + jz, 2, 0.14, 0.1, 0.14, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, strikePos.x, strikePos.y + 0.6, strikePos.z, 24, 0.75, 0.5, 0.75, 0.25);

		double radius = 2.75;
		float zapDmg = 10.5f;
		DamageSource src = damageSources().lightningBolt();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(strikePos, strikePos).inflate(radius, 3.0, radius),
				e -> e != this && !(e instanceof ElementalWyvern) && isValidTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(strikePos.x, victim.getY(), strikePos.z));
			if (dist > radius) continue;
			float falloff = (float) Math.max(0.55, 1.0 - dist / (radius + 1.0));
			if (victim.hurtServer(level, src, zapDmg * falloff)) {
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.25, 0.0));
				victim.needsSync = true;
			}
		}
	}

	// --- Client Animation & Ambient Elemental Particles -------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientTick();
		}
	}

	private void clientTick() {
		byte action = getAction();
		clientPrevAnimTicks = clientAnimTicks;
		if (action != clientLastAction) {
			clientLastAction = action;
			clientAnimTicks = 0.0f;
			clientPrevAnimTicks = 0.0f;
		} else {
			clientAnimTicks += 1.0f;
		}

		clientPrevHopBlend = clientHopBlend;
		boolean airborne = action == ACTION_WING_HOP || (!onGround() && !isInWater());
		clientHopBlend = Mth.approach(clientHopBlend, airborne ? 1.0f : 0.0f, 0.18f);

		// Subtle calm ambient elemental particles (never noisy spam)
		if (random.nextInt(5) == 0) {
			switch (element) {
				case EARTH -> {
					if (getDeltaMovement().horizontalDistanceSqr() > 0.002) {
						level().addParticle(EARTH_AMBER_DUST,
								getRandomX(0.6), getY() + 0.35 + random.nextDouble() * 0.8, getRandomZ(0.6),
								0.0, 0.02, 0.0);
					}
				}
				case FIRE -> level().addParticle(ParticleTypes.FLAME,
						getRandomX(0.65), getY() + 0.5 + random.nextDouble() * 1.0, getRandomZ(0.65),
						0.0, 0.025, 0.0);
				case ICE -> level().addParticle(ParticleTypes.SNOWFLAKE,
						getRandomX(0.7), getY() + 0.6 + random.nextDouble() * 1.0, getRandomZ(0.7),
						0.0, -0.015, 0.0);
				case LIGHTNING -> level().addParticle(ParticleTypes.ELECTRIC_SPARK,
						getRandomX(0.7), getY() + 0.5 + random.nextDouble() * 1.1, getRandomZ(0.7),
						0.0, 0.02, 0.0);
			}
		}
	}

	public float getSmoothAnimTicks(float partialTicks) {
		return Mth.lerp(partialTicks, clientPrevAnimTicks, clientAnimTicks);
	}

	public float getHopBlend(float partialTicks) {
		return Mth.lerp(partialTicks, clientPrevHopBlend, clientHopBlend);
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 42;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENDER_DRAGON_GROWL;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENDER_DRAGON_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENDER_DRAGON_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.RAVAGER_STEP, 0.85f, element == WyvernElement.EARTH ? 0.72f : 0.92f);
	}

	@Override
	protected float getSoundVolume() {
		return 1.25f;
	}

	@Override
	public float getVoicePitch() {
		return switch (element) {
			case EARTH -> 0.72f;
			case FIRE -> 0.92f;
			case ICE -> 1.12f;
			case LIGHTNING -> 1.25f;
		} + (random.nextFloat() - random.nextFloat()) * 0.08f;
	}
}
