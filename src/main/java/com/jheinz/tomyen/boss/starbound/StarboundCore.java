package com.jheinz.tomyen.boss.starbound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tier 3.5 Boss: the <b>Starbound Core</b> ({@code tomyen:starbound_core}).
 *
 * <p>A hovering cosmic construct of cracked dark obsidian and blazing white-violet starlight, girded by two
 * interlocking gilded octagonal gyroscopic rings and four orbiting meteorite asteroid shards. Immune to knockback,
 * fall damage, fire, and suffocation, it hovers 2.0–4.0 blocks above ground and cycles through three telegraphed
 * attacks:
 * <ol>
 *   <li><b>Meteorite Shard Volley</b> — orbiting shards flare violet and launch 4 staggered {@link StarShardProjectile}s.</li>
 *   <li><b>Starlight Sweep Beam</b> — gyro rings spin wildly and align for 24 ticks with a bright violet sightline,
 *       then unleash a sweeping cosmic ray dealing heavy damage + brief Levitation I, immediately followed by a
 *       3.5-second <b>EXPOSED</b> recovery window where the outer shell flares open and takes <b>1.5x bonus damage</b>!</li>
 *   <li><b>Gravity Pulse &amp; Mini-Meteors (Phase 2 &lt;50% HP)</b> — pulses an expanding purple gravity wave pulling
 *       nearby entities inward/upward, then marks 3 targeted ground rings (1.4s warning) before calling down
 *       non-griefing cosmic mini-meteors ({@link Level.ExplosionInteraction#NONE}).</li>
 * </ol>
 */
public class StarboundCore extends Monster {
	public static final byte STATE_IDLE = 0;
	public static final byte STATE_SHARD_VOLLEY = 1;
	public static final byte STATE_BEAM_CHARGE = 2;
	public static final byte STATE_BEAM_FIRE = 3;
	public static final byte STATE_EXPOSED = 4;
	public static final byte STATE_GRAVITY_PULSE = 5;

	public static final int VOLLEY_TICKS = 42;
	public static final int BEAM_CHARGE_TICKS = 24;
	public static final int BEAM_FIRE_TICKS = 18;
	public static final int EXPOSED_TICKS = 70; // 3.5 seconds
	public static final int GRAVITY_PULSE_TICKS = 36;
	public static final int METEOR_WARNING_TICKS = 28; // 1.4 seconds

	private static final double BOSS_BAR_RANGE = 48.0;
	private static final double BEAM_RANGE = 24.0;
	private static final float BEAM_DAMAGE = 13.0f;
	private static final float EXPOSED_DAMAGE_MULTIPLIER = 1.5f;
	private static final double GRAVITY_PULL_RADIUS = 13.5;
	private static final int GROUND_SCAN_DEPTH = 16;

	private static final DustParticleOptions VIOLET_DUST = new DustParticleOptions(0xB86BFF, 1.35f);
	private static final DustParticleOptions TELEGRAPH_DUST = new DustParticleOptions(0xE0A2FF, 1.15f);
	private static final DustParticleOptions BEAM_DUST = new DustParticleOptions(0xC564FF, 1.85f);
	private static final DustParticleOptions GOLD_RING_DUST = new DustParticleOptions(0xF6D365, 1.25f);
	private static final DustParticleOptions WHITE_CORE_DUST = new DustParticleOptions(0xFAF0FF, 1.5f);
	private static final PowerParticleOption DRAGON_BREATH = PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f);

	private static final EntityDataAccessor<Byte> DATA_STATE =
			SynchedEntityData.defineId(StarboundCore.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(StarboundCore.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASE2 =
			SynchedEntityData.defineId(StarboundCore.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.tomyen.starbound_core"),
			BossEvent.BossBarColor.PURPLE,
			BossEvent.BossBarOverlay.NOTCHED_12);

	// Server-side AI & attack state
	private int attackCooldown = 45;
	private int attackCycle;
	private boolean phase2Announced;
	private float strafeSign = 1.0f;
	private int strafeFlipTimer = 100;

	// Beam sweep state (server-side)
	private float beamBaseYaw;
	private float beamPitch;
	private float beamSweepDir = 1.0f;
	private final Map<UUID, Integer> beamHitCooldowns = new HashMap<>();

	// Pending Phase 2 mini-meteors (server-side)
	private final List<PendingMeteor> pendingMeteors = new ArrayList<>();

	// Client-side smooth animation state
	private float exposedAnim;
	private float exposedAnimO;
	private float chargeAnim;
	private float chargeAnimO;
	private float volleyAnim;
	private float volleyAnimO;
	private float gravityAnim;
	private float gravityAnimO;
	private float gyroAngleInner;
	private float gyroAngleInnerO;
	private float gyroAngleOuter;
	private float gyroAngleOuterO;

	private static final class PendingMeteor {
		final Vec3 pos;
		int ticksLeft;

		PendingMeteor(Vec3 pos, int ticksLeft) {
			this.pos = pos;
			this.ticksLeft = ticksLeft;
		}
	}

	public StarboundCore(EntityType<? extends StarboundCore> type, Level level) {
		super(type, level);
		xpReward = 240;
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 320.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ARMOR_TOUGHNESS, 4.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.FLYING_SPEED, 0.50)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_PHASE2, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- State accessors --------------------------------------------------------------------------------------

	public byte bossState() {
		return entityData.get(DATA_STATE);
	}

	public int animTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isPhase2() {
		return entityData.get(DATA_PHASE2);
	}

	private void setBossState(byte state) {
		entityData.set(DATA_STATE, state);
		entityData.set(DATA_ANIM_TIMER, 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Phase2Announced", phase2Announced);
		output.putInt("AttackCycle", attackCycle);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		phase2Announced = input.getBooleanOr("Phase2Announced", false);
		attackCycle = input.getIntOr("AttackCycle", 0);
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	// --- Immunities & physics ---------------------------------------------------------------------------------

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected void checkFallDamage(double fallY, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
		return false;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL)
				|| source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)) {
			return false;
		}
		boolean exposed = bossState() == STATE_EXPOSED;
		float finalDamage = exposed ? amount * EXPOSED_DAMAGE_MULTIPLIER : amount;
		boolean hurt = super.hurtServer(level, source, finalDamage);
		if (hurt && exposed) {
			Vec3 center = coreCenter();
			level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_CHIME,
					SoundSource.HOSTILE, 2.0f, 1.35f + random.nextFloat() * 0.3f);
			level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_CLUSTER_BREAK,
					SoundSource.HOSTILE, 1.0f, 1.65f);
			level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 14, 0.55, 0.55, 0.55, 0.12);
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, center.x, center.y, center.z, 10, 0.65, 0.65, 0.65, 0.14);
			level.sendParticles(WHITE_CORE_DUST, center.x, center.y, center.z, 8, 0.45, 0.45, 0.45, 0.04);
		}
		return hurt;
	}

	// --- Core ticking & boss bar ------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientTick();
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		// Check Phase 2 transition (< 50% HP)
		if (!phase2Announced && getHealth() <= getMaxHealth() * 0.5f && isAlive()) {
			phase2Announced = true;
			entityData.set(DATA_PHASE2, true);
			triggerPhase2Burst(level);
		} else if (phase2Announced && !isPhase2()) {
			entityData.set(DATA_PHASE2, true);
		}

		LivingEntity target = getTarget();
		if (target != null && !fairTarget(target)) {
			setTarget(null);
			target = null;
		}

		// Hover & combat strafe motion
		updateHoverAndMovement(level, target);

		// Process active attack state machine
		tickAttackState(level, target);

		// Process any active Phase 2 mini-meteor ground telegraphs & impacts
		tickPendingMeteors(level);

		// Boss bar sync
		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void updateBossBar(ServerLevel level) {
		Set<ServerPlayer> near = new HashSet<>();
		if (isAlive()) {
			near.addAll(level.getPlayers(p -> p.isAlive() && p.distanceToSqr(this) <= BOSS_BAR_RANGE * BOSS_BAR_RANGE));
		}
		for (ServerPlayer player : List.copyOf(bossEvent.getPlayers())) {
			if (!near.contains(player)) {
				bossEvent.removePlayer(player);
			}
		}
		near.forEach(bossEvent::addPlayer);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	@Override
	public void remove(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	protected void tickDeath() {
		super.tickDeath();
		bossEvent.setProgress(0.0f);
		if (level() instanceof ServerLevel level) {
			Vec3 c = coreCenter();
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.9, 0.9, 0.9, 0.14);
			level.sendParticles(VIOLET_DUST, c.x, c.y, c.z, 5, 0.8, 0.8, 0.8, 0.05);
			if (deathTime == 1) {
				level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.5f, 0.65f);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.2f, 0.7f);
			}
		}
	}

	// --- Hovering & steering ----------------------------------------------------------------------------------

	private void updateHoverAndMovement(ServerLevel level, @Nullable LivingEntity target) {
		byte state = bossState();
		double groundY = findGroundBelow(level, getX(), getZ());
		double desiredClearance = switch (state) {
			case STATE_BEAM_CHARGE, STATE_GRAVITY_PULSE -> 3.45;
			case STATE_EXPOSED -> 2.05; // dips down slightly so melee players can punish the exposed core!
			default -> 2.8 + 0.35 * Mth.sin(tickCount * 0.075f);
		};
		desiredClearance = Mth.clamp(desiredClearance, 2.0, 4.0);
		double targetY = groundY + desiredClearance;
		double dy = Mth.clamp((targetY - getY()) * 0.14, -0.22, 0.26);

		double vx = getDeltaMovement().x * 0.84;
		double vz = getDeltaMovement().z * 0.84;

		if (target != null) {
			// Face the target smoothly (except locked sweep during beam firing)
			double dx = target.getX() - getX();
			double dz = target.getZ() - getZ();
			double horizDist = Math.sqrt(dx * dx + dz * dz);
			if (state != STATE_BEAM_FIRE) {
				float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
				float turned = Mth.approachDegrees(getYRot(), desiredYaw, state == STATE_BEAM_CHARGE ? 4.0f : 9.0f);
				setYRot(turned);
				yBodyRot = turned;
				yHeadRot = turned;
			}

			if (--strafeFlipTimer <= 0) {
				strafeFlipTimer = 80 + random.nextInt(70);
				strafeSign = -strafeSign;
			}

			if (horizDist > 0.01) {
				double nx = dx / horizDist;
				double nz = dz / horizDist;
				double sx = -nz * strafeSign;
				double sz = nx * strafeSign;

				double moveAccel = switch (state) {
					case STATE_BEAM_CHARGE, STATE_BEAM_FIRE -> 0.012;
					case STATE_EXPOSED -> 0.028;
					default -> isPhase2() ? 0.055 : 0.044;
				};
				double idealMin = state == STATE_EXPOSED ? 5.0 : 8.5;
				double idealMax = state == STATE_EXPOSED ? 7.5 : 13.5;

				if (horizDist > idealMax) {
					vx += nx * moveAccel;
					vz += nz * moveAccel;
				} else if (horizDist < idealMin) {
					vx -= nx * moveAccel * 0.85;
					vz -= nz * moveAccel * 0.85;
				}
				// Orbiting strafe
				double strafeScale = state == STATE_BEAM_FIRE ? 0.15 : (state == STATE_EXPOSED ? 0.35 : 0.72);
				vx += sx * moveAccel * strafeScale;
				vz += sz * moveAccel * strafeScale;
			}
		}

		// Cap horizontal speed cleanly
		double maxSpeed = isPhase2() ? 0.32 : 0.25;
		double speedSq = vx * vx + vz * vz;
		if (speedSq > maxSpeed * maxSpeed) {
			double scale = maxSpeed / Math.sqrt(speedSq);
			vx *= scale;
			vz *= scale;
		}

		setDeltaMovement(vx, dy, vz);
		resetFallDistance();
	}

	private double findGroundBelow(ServerLevel level, double x, double z) {
		BlockPos.MutableBlockPos cursor = BlockPos.containing(x, getY() + 1.0, z).mutable();
		for (int i = 0; i <= GROUND_SCAN_DEPTH; i++) {
			BlockState state = level.getBlockState(cursor);
			if (!state.getFluidState().isEmpty()) {
				return cursor.getY() + 0.9;
			}
			VoxelShape shape = state.getCollisionShape(level, cursor);
			if (!shape.isEmpty()) {
				return cursor.getY() + shape.max(Direction.Axis.Y);
			}
			cursor.move(Direction.DOWN);
		}
		return getY() - 3.0;
	}

	// --- Attack state machine ---------------------------------------------------------------------------------

	private void tickAttackState(ServerLevel level, @Nullable LivingEntity target) {
		byte state = bossState();
		int timer = animTimer() + 1;
		entityData.set(DATA_ANIM_TIMER, timer);

		switch (state) {
			case STATE_IDLE -> {
				if (attackCooldown > 0) {
					attackCooldown--;
				}
				if (target != null && attackCooldown <= 0 && distanceToSqr(target) <= 36.0 * 36.0) {
					chooseNextAttack(level, target);
				}
			}
			case STATE_SHARD_VOLLEY -> tickShardVolley(level, target, timer);
			case STATE_BEAM_CHARGE -> tickBeamCharge(level, target, timer);
			case STATE_BEAM_FIRE -> tickBeamFire(level, timer);
			case STATE_EXPOSED -> tickExposed(level, timer);
			case STATE_GRAVITY_PULSE -> tickGravityPulse(level, target, timer);
			default -> setBossState(STATE_IDLE);
		}
	}

	private void chooseNextAttack(ServerLevel level, LivingEntity target) {
		// Readable rotating cadence: Volley -> Sweep Beam (+ Exposed!) -> (Phase 2: Gravity Pulse & Mini-Meteors)
		int mod = isPhase2() ? 3 : 2;
		int slot = attackCycle++ % mod;
		if (slot == 0) {
			setBossState(STATE_SHARD_VOLLEY);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
					SoundSource.HOSTILE, 1.8f, 1.0f);
		} else if (slot == 1) {
			startBeamCharge(level, target);
		} else {
			setBossState(STATE_GRAVITY_PULSE);
			Vec3 c = coreCenter();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.2f, 0.7f);
		}
	}

	// --- Attack 1: Meteorite Shard Volley ---------------------------------------------------------------------

	private void tickShardVolley(ServerLevel level, @Nullable LivingEntity target, int timer) {
		// Staggered 4-shot launch at ticks 10, 18, 26, 34
		if (timer == 10 || timer == 18 || timer == 26 || timer == 34) {
			int shardIndex = (timer - 10) / 8;
			if (target != null && fairTarget(target)) {
				fireStarShard(level, target, shardIndex);
			}
		}
		if (timer >= VOLLEY_TICKS) {
			setBossState(STATE_IDLE);
			attackCooldown = isPhase2() ? 34 : 46;
		}
	}

	private void fireStarShard(ServerLevel level, LivingEntity target, int shardIndex) {
		double angle = shardIndex * (Math.PI * 0.5) + tickCount * 0.12;
		double yOff = (shardIndex % 2 == 0) ? 0.55 : -0.45;
		Vec3 origin = coreCenter().add(Math.cos(angle) * 2.2, yOff, Math.sin(angle) * 2.2);

		// Subtle lead on target velocity
		Vec3 aimPos = target.getEyePosition().add(0.0, -0.25, 0.0).add(target.getDeltaMovement().scale(4.5));
		Vec3 dir = aimPos.subtract(origin);
		if (dir.lengthSqr() < 1.0e-4) {
			dir = getLookAngle();
		}
		float speed = isPhase2() ? 1.45f : 1.25f;
		float dmg = isPhase2() ? 10.5f : 9.0f;
		StarShardProjectile shard = new StarShardProjectile(level, this, origin, dir, speed, dmg);
		level.addFreshEntity(shard);

		level.sendParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, 8, 0.25, 0.25, 0.25, 0.06);
		level.sendParticles(VIOLET_DUST, origin.x, origin.y, origin.z, 10, 0.25, 0.25, 0.25, 0.03);
		level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.SHULKER_SHOOT,
				SoundSource.HOSTILE, 1.5f, 1.15f + shardIndex * 0.14f);
		level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.AMETHYST_BLOCK_CHIME,
				SoundSource.HOSTILE, 1.4f, 1.2f + shardIndex * 0.15f);
	}

	// --- Attack 2: Starlight Sweep Beam -> EXPOSED window -----------------------------------------------------

	private void startBeamCharge(ServerLevel level, LivingEntity target) {
		setBossState(STATE_BEAM_CHARGE);
		beamSweepDir = random.nextBoolean() ? 1.0f : -1.0f;
		beamHitCooldowns.clear();
		lockBeamAim(target);
		Vec3 c = coreCenter();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.2f, 1.45f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 1.35f);
	}

	private void lockBeamAim(LivingEntity target) {
		Vec3 from = coreCenter();
		Vec3 to = target.getEyePosition().add(0.0, -0.35, 0.0);
		Vec3 diff = to.subtract(from);
		double flat = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
		beamBaseYaw = (float) Math.atan2(diff.z, diff.x);
		beamPitch = (float) Math.atan2(diff.y, Math.max(0.01, flat));
	}

	private void tickBeamCharge(ServerLevel level, @Nullable LivingEntity target, int timer) {
		// Track target during the first half of windup, then lock aim so the player can read and dodge the sweep!
		if (timer <= 14 && target != null && fairTarget(target)) {
			lockBeamAim(target);
		}
		Vec3 from = coreCenter();
		// Draw bright violet telegraph sightline along sweep start angle
		if (timer % 2 == 0) {
			float startYaw = beamBaseYaw - beamSweepDir * (24.0f * Mth.DEG_TO_RAD);
			Vec3 dir = directionFromAngles(startYaw, beamPitch);
			double len = rayLength(level, from, dir, BEAM_RANGE);
			for (double d = 1.6; d <= len; d += 1.0) {
				Vec3 p = from.add(dir.scale(d));
				level.sendParticles(TELEGRAPH_DUST, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
			}
			// Energy drawn inward into the core
			for (int i = 0; i < 4; i++) {
				Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(2.6);
				Vec3 spawn = from.add(off);
				level.sendParticles(ParticleTypes.END_ROD, spawn.x, spawn.y, spawn.z, 0, -off.x, -off.y, -off.z, 0.14);
			}
		}
		if (timer >= BEAM_CHARGE_TICKS) {
			setBossState(STATE_BEAM_FIRE);
			beamHitCooldowns.clear();
			level.playSound(null, from.x, from.y, from.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.4f, 1.28f);
			level.playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.2f, 0.75f);
		}
	}

	private void tickBeamFire(ServerLevel level, int timer) {
		// Tick down per-entity hit cooldowns
		beamHitCooldowns.replaceAll((id, cd) -> cd - 1);
		beamHitCooldowns.values().removeIf(cd -> cd <= 0);

		float progress = Mth.clamp((timer - 1) / (float) Math.max(1, BEAM_FIRE_TICKS - 1), 0.0f, 1.0f);
		float sweepOffset = Mth.lerp(progress, -26.0f, 26.0f) * beamSweepDir * Mth.DEG_TO_RAD;
		float currentYaw = beamBaseYaw + sweepOffset;
		Vec3 from = coreCenter();
		Vec3 dir = directionFromAngles(currentYaw, beamPitch);
		double len = rayLength(level, from, dir, BEAM_RANGE);

		// Rotate body to visually follow the sweeping ray
		float degYaw = currentYaw * Mth.RAD_TO_DEG - 90.0f;
		setYRot(degYaw);
		yBodyRot = degYaw;
		yHeadRot = degYaw;

		// Dense searing cosmic beam particles
		for (double d = 1.4; d <= len; d += 0.65) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(BEAM_DUST, p.x, p.y, p.z, 1, 0.06, 0.06, 0.06, 0.0);
			if (((int) (d * 2.0)) % 2 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.01);
			}
			if (((int) (d * 2.0)) % 4 == 0) {
				level.sendParticles(DRAGON_BREATH, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
			}
		}

		// Hit entities along the beam ray
		Vec3 end = from.add(dir.scale(len));
		AABB queryBox = new AABB(from, end).inflate(1.8);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, queryBox,
				e -> e != this && !(e instanceof StarboundCore) && fairTarget(e))) {
			if (beamHitCooldowns.containsKey(victim.getUUID())) {
				continue;
			}
			Vec3 vCenter = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
			double dist = distancePointToSegment(vCenter, from, end);
			if (dist <= 1.25 + victim.getBbWidth() * 0.35) {
				beamHitCooldowns.put(victim.getUUID(), 12);
				DamageSource source = damageSources().indirectMagic(this, this);
				if (victim.hurtServer(level, source, BEAM_DAMAGE)) {
					victim.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 35, 0), this);
					level.sendParticles(ParticleTypes.END_ROD, vCenter.x, vCenter.y, vCenter.z, 12, 0.3, 0.4, 0.3, 0.09);
					level.playSound(null, vCenter.x, vCenter.y, vCenter.z, SoundEvents.AMETHYST_CLUSTER_BREAK,
							SoundSource.HOSTILE, 1.1f, 1.4f);
				}
			}
		}

		if (timer >= BEAM_FIRE_TICKS) {
			// Immediately flare outer shell open for the 3.5-second EXPOSED window!
			setBossState(STATE_EXPOSED);
			level.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.0f, 1.25f);
			level.playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.2f, 0.85f);
			level.sendParticles(WHITE_CORE_DUST, from.x, from.y, from.z, 24, 0.9, 0.9, 0.9, 0.06);
		}
	}

	private void tickExposed(ServerLevel level, int timer) {
		if (timer % 4 == 0) {
			Vec3 c = coreCenter();
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 4, 0.7, 0.7, 0.7, 0.04);
			level.sendParticles(WHITE_CORE_DUST, c.x, c.y, c.z, 3, 0.5, 0.5, 0.5, 0.02);
		}
		if (timer >= EXPOSED_TICKS) {
			setBossState(STATE_IDLE);
			attackCooldown = isPhase2() ? 38 : 52;
			Vec3 c = coreCenter();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.HOSTILE, 1.6f, 0.7f);
		}
	}

	// --- Attack 3: Gravity Pulse & Mini-Meteors (Phase 2 <50% HP) ---------------------------------------------

	private void tickGravityPulse(ServerLevel level, @Nullable LivingEntity target, int timer) {
		Vec3 c = coreCenter();

		// Expanding purple gravity wave ring (ticks 1..20)
		if (timer <= 20 && timer % 2 == 0) {
			double radius = 1.5 + (timer / 20.0) * (GRAVITY_PULL_RADIUS - 1.5);
			int pts = 28;
			for (int i = 0; i < pts; i++) {
				double a = i * (Math.PI * 2.0 / pts);
				level.sendParticles(VIOLET_DUST, c.x + Math.cos(a) * radius, c.y - 0.6, c.z + Math.sin(a) * radius,
						1, 0.05, 0.1, 0.05, 0.0);
			}
		}

		// Gravity pull pulse at tick 8
		if (timer == 8) {
			level.playSound(null, c.x, c.y, c.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2.2f, 0.6f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0f, 0.7f);
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GRAVITY_PULL_RADIUS),
					e -> e != this && !(e instanceof StarboundCore) && fairTarget(e))) {
				Vec3 toCore = c.subtract(victim.position());
				double dist = toCore.length();
				if (dist > 1.5 && dist <= GRAVITY_PULL_RADIUS) {
					Vec3 pull = new Vec3(toCore.x, 0.0, toCore.z).normalize().scale(0.68);
					victim.setDeltaMovement(victim.getDeltaMovement().add(pull.x, 0.42, pull.z));
					victim.needsSync = true;
					level.sendParticles(ParticleTypes.PORTAL, victim.getX(), victim.getY(0.5), victim.getZ(),
							16, 0.4, 0.6, 0.4, 0.25);
				}
			}
		}

		// Mark 3 targeted mini falling stars at ticks 14, 20, 26 (each gives 1.4s = 28 ticks ground ring warning!)
		if ((timer == 14 || timer == 20 || timer == 26) && target != null && fairTarget(target)) {
			int idx = (timer - 14) / 6;
			double angle = idx * (Math.PI * 2.0 / 3.0) + random.nextDouble() * 0.8;
			double spread = idx == 0 ? 0.5 : (2.6 + random.nextDouble() * 2.4);
			double mx = target.getX() + Math.cos(angle) * spread;
			double mz = target.getZ() + Math.sin(angle) * spread;
			double my = findGroundNear(level, mx, target.getY() + 3.0, mz);
			pendingMeteors.add(new PendingMeteor(new Vec3(mx, my, mz), METEOR_WARNING_TICKS));
			level.playSound(null, mx, my, mz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5f, 1.45f + idx * 0.12f);
		}

		if (timer >= GRAVITY_PULSE_TICKS) {
			setBossState(STATE_IDLE);
			attackCooldown = 48;
		}
	}

	private void tickPendingMeteors(ServerLevel level) {
		if (pendingMeteors.isEmpty()) {
			return;
		}
		Iterator<PendingMeteor> it = pendingMeteors.iterator();
		while (it.hasNext()) {
			PendingMeteor m = it.next();
			m.ticksLeft--;
			if (m.ticksLeft > 0) {
				if (m.ticksLeft % 2 == 0) {
					drawMeteorWarningRing(level, m.pos, m.ticksLeft);
				}
				if (m.ticksLeft == 10) {
					level.playSound(null, m.pos.x, m.pos.y, m.pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH,
							SoundSource.HOSTILE, 1.2f, 0.7f);
				}
			} else {
				impactMiniMeteor(level, m.pos);
				it.remove();
			}
		}
	}

	private void drawMeteorWarningRing(ServerLevel level, Vec3 pos, int ticksLeft) {
		float progress = 1.0f - (ticksLeft / (float) METEOR_WARNING_TICKS);
		double outerR = 2.6;
		double innerR = Math.max(0.35, outerR * (1.0 - progress));
		int pts = 18;
		for (int i = 0; i < pts; i++) {
			double a = i * (Math.PI * 2.0 / pts) + progress * 1.4;
			level.sendParticles(VIOLET_DUST, pos.x + Math.cos(a) * outerR, pos.y + 0.12, pos.z + Math.sin(a) * outerR,
					1, 0.0, 0.02, 0.0, 0.0);
			if (i % 3 == 0) {
				level.sendParticles(GOLD_RING_DUST, pos.x + Math.cos(a) * innerR, pos.y + 0.18, pos.z + Math.sin(a) * innerR,
						1, 0.0, 0.02, 0.0, 0.0);
			}
		}
		// Subtle vertical star-beacon warning shaft
		level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.5 + progress * 5.0, pos.z,
				2, 0.1, 0.8, 0.1, 0.01);
	}

	private void impactMiniMeteor(ServerLevel level, Vec3 pos) {
		// Blazing starfall streak descending from the sky onto the target ring
		for (double h = 16.0; h >= 0.0; h -= 0.8) {
			level.sendParticles(BEAM_DUST, pos.x, pos.y + h, pos.z, 1, 0.15, 0.15, 0.15, 0.0);
			if (((int) h) % 2 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + h, pos.z, 1, 0.1, 0.1, 0.1, 0.02);
			}
		}
		// Strictly non-griefing explosion (ExplosionInteraction.NONE protects player bases!)
		level.explode(this, pos.x, pos.y + 0.35, pos.z, 2.4f, false, Level.ExplosionInteraction.NONE);
		level.sendParticles(DRAGON_BREATH, pos.x, pos.y + 0.4, pos.z, 24, 1.2, 0.4, 1.2, 0.08);
		level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.6, pos.z, 18, 1.0, 0.7, 1.0, 0.12);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.8f, 0.75f);

		// Controlled cosmic shockwave damage within the ring radius
		double radius = 3.1;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius, 2.5, radius),
				e -> e != this && !(e instanceof StarboundCore) && fairTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(pos.x, victim.getY(), pos.z));
			if (dist <= radius) {
				float falloff = (float) Math.max(0.45, 1.0 - dist / (radius + 0.8));
				victim.hurtServer(level, damageSources().indirectMagic(this, this), 9.5f * falloff);
			}
		}
	}

	private void triggerPhase2Burst(ServerLevel level) {
		Vec3 c = coreCenter();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.5f, 0.85f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.6f, 1.55f);
		for (int i = 0; i < 36; i++) {
			double a = i * (Math.PI * 2.0 / 36.0);
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 0, Math.cos(a), 0.1, Math.sin(a), 0.45);
			level.sendParticles(VIOLET_DUST, c.x + Math.cos(a) * 2.2, c.y, c.z + Math.sin(a) * 2.2,
					2, 0.2, 0.3, 0.2, 0.04);
		}
	}

	// --- Helpers ----------------------------------------------------------------------------------------------

	public Vec3 coreCenter() {
		return position().add(0.0, getBbHeight() * 0.5, 0.0);
	}

	private boolean fairTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	private static Vec3 directionFromAngles(float yawRad, float pitchRad) {
		float cosPitch = Mth.cos(pitchRad);
		return new Vec3(Mth.cos(yawRad) * cosPitch, Mth.sin(pitchRad), Mth.sin(yawRad) * cosPitch).normalize();
	}

	private double rayLength(ServerLevel level, Vec3 from, Vec3 dir, double maxLen) {
		Vec3 end = from.add(dir.scale(maxLen));
		BlockHitResult hit = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getLocation().distanceTo(from);
		}
		return maxLen;
	}

	private static double distancePointToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double lenSq = ab.lengthSqr();
		if (lenSq < 1.0e-6) {
			return p.distanceTo(a);
		}
		double t = Mth.clamp(p.subtract(a).dot(ab) / lenSq, 0.0, 1.0);
		Vec3 proj = a.add(ab.scale(t));
		return p.distanceTo(proj);
	}

	private double findGroundNear(ServerLevel level, double x, double startY, double z) {
		BlockPos.MutableBlockPos cursor = BlockPos.containing(x, startY, z).mutable();
		for (int i = 0; i <= 14; i++) {
			BlockState s = level.getBlockState(cursor);
			VoxelShape shape = s.getCollisionShape(level, cursor);
			if (!shape.isEmpty()) {
				return cursor.getY() + shape.max(Direction.Axis.Y);
			}
			cursor.move(Direction.DOWN);
		}
		return startY - 3.0;
	}

	// --- Client animation & ambient particles -----------------------------------------------------------------

	private void clientTick() {
		byte state = bossState();
		boolean p2 = isPhase2();

		exposedAnimO = exposedAnim;
		chargeAnimO = chargeAnim;
		volleyAnimO = volleyAnim;
		gravityAnimO = gravityAnim;
		gyroAngleInnerO = gyroAngleInner;
		gyroAngleOuterO = gyroAngleOuter;

		exposedAnim = Mth.approach(exposedAnim, state == STATE_EXPOSED ? 1.0f : 0.0f,
				state == STATE_EXPOSED ? 0.16f : 0.10f);
		chargeAnim = Mth.approach(chargeAnim, (state == STATE_BEAM_CHARGE || state == STATE_BEAM_FIRE) ? 1.0f : 0.0f,
				0.14f);
		volleyAnim = Mth.approach(volleyAnim, state == STATE_SHARD_VOLLEY ? 1.0f : 0.0f, 0.14f);
		gravityAnim = Mth.approach(gravityAnim, state == STATE_GRAVITY_PULSE ? 1.0f : 0.0f, 0.14f);

		// Smoothly accumulate gyro ring angles so speeding up during charge/fire never jumps backwards!
		float baseSpeed = p2 ? 0.085f : 0.055f;
		float spinBoost = 1.0f + chargeAnim * 4.2f + gravityAnim * 2.8f + volleyAnim * 1.2f - exposedAnim * 0.55f;
		gyroAngleInner += baseSpeed * spinBoost;
		gyroAngleOuter -= baseSpeed * 0.82f * spinBoost;

		// Subtle ambient cosmic starlight motes
		if (isAlive() && random.nextInt(3) == 0) {
			Vec3 c = coreCenter();
			level().addParticle(ParticleTypes.END_ROD,
					c.x + (random.nextDouble() - 0.5) * 2.8,
					c.y + (random.nextDouble() - 0.5) * 2.4,
					c.z + (random.nextDouble() - 0.5) * 2.8,
					0.0, 0.015, 0.0);
		}
		if (isAlive() && (state == STATE_EXPOSED || p2) && random.nextInt(2) == 0) {
			Vec3 c = coreCenter();
			level().addParticle(state == STATE_EXPOSED ? WHITE_CORE_DUST : VIOLET_DUST,
					c.x + (random.nextDouble() - 0.5) * 2.0,
					c.y + (random.nextDouble() - 0.5) * 2.0,
					c.z + (random.nextDouble() - 0.5) * 2.0,
					0.0, 0.02, 0.0);
		}
	}

	public float exposedAmount(float partialTicks) {
		return Mth.lerp(partialTicks, exposedAnimO, exposedAnim);
	}

	public float chargeAmount(float partialTicks) {
		return Mth.lerp(partialTicks, chargeAnimO, chargeAnim);
	}

	public float volleyAmount(float partialTicks) {
		return Mth.lerp(partialTicks, volleyAnimO, volleyAnim);
	}

	public float gravityAmount(float partialTicks) {
		return Mth.lerp(partialTicks, gravityAnimO, gravityAnim);
	}

	public float gyroAngleInner(float partialTicks) {
		return Mth.lerp(partialTicks, gyroAngleInnerO, gyroAngleInner);
	}

	public float gyroAngleOuter(float partialTicks) {
		return Mth.lerp(partialTicks, gyroAngleOuterO, gyroAngleOuter);
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BEACON_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return bossState() == STATE_EXPOSED ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.NETHERITE_BLOCK_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BEACON_DEACTIVATE;
	}

	@Override
	protected float getSoundVolume() {
		return 1.6f;
	}
}
