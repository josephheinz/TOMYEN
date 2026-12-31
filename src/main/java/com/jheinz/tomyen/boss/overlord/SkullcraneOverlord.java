package com.jheinz.tomyen.boss.overlord;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.arsenal.techa.TeslaArcWelderItem;
import com.jheinz.tomyen.skullcrane.Skullcrane;
import com.jheinz.tomyen.skullcrane.Skullcranes;

/**
 * Tier 2.5 Industrial Tech Mini-Boss: the <b>Skullcrane Overlord</b> ({@code tomyen:skullcrane_overlord}).
 *
 * <p>A symmetrical ~2.6-block-tall tracked cyber-mech warlord riding on twin caterpillar treads, with a riveted grey
 * steel chassis, huge sculpted metal skull faceplate with a glowing crimson cybernetic right optic eye and dark hollow
 * left socket, rotating amber roof warning beacon flanked by twin smoking iron exhaust stacks, and heavy yellow-and-steel
 * articulated industrial servo-claw arms ending in twin pincers.
 *
 * <p>Features +35% electric/Tesla weakness (extra sparks from {@link TeslaArcWelderItem} or lightning) and 3 readable
 * attacks synced via {@link SynchedEntityData}:
 * <ol>
 *   <li><b>Twin Servo Claw Slam</b>: sweeps both pincer claws wide then clamps/slams forward with heavy damage, brief
 *       immobilize, and inward clamp pull.</li>
 *   <li><b>Optic Red-Laser Sweep</b>: 20-tick targeting beam charge + siren whine, followed by a 3-shot high-velocity
 *       {@link OverlordLaserBolt} burst.</li>
 *   <li><b>Overdrive Siren Barrage (Phase 2 &lt;50% HP)</b>: top amber beacon flashes rapidly with loud alarm, vents
 *       steam from both exhaust stacks, calls down up to 2 {@link Skullcranes#SKULLCRANE} drone reinforcements (capped
 *       at 3 nearby), and charges forward on its treads.</li>
 * </ol>
 */
public class SkullcraneOverlord extends Monster {
	// Synced attack states
	public static final byte STATE_IDLE = 0;
	public static final byte STATE_CLAW_SLAM = 1;
	public static final byte STATE_LASER_CHARGE = 2;
	public static final byte STATE_LASER_FIRE = 3;
	public static final byte STATE_OVERDRIVE_BARRAGE = 4;

	// Attack durations (ticks)
	public static final int CLAW_SLAM_TICKS = 30;
	public static final int CLAW_SLAM_HIT_TICK = 18;
	public static final int LASER_CHARGE_TICKS = 20;
	public static final int LASER_FIRE_TICKS = 18;
	public static final int OVERDRIVE_TICKS = 64;
	public static final int OVERDRIVE_SUMMON_TICK = 16;
	public static final int OVERDRIVE_CHARGE_START = 20;
	public static final int OVERDRIVE_CHARGE_END = 56;

	public static final double CLAW_SLAM_REACH = 4.2;
	public static final double LASER_MIN_RANGE = 4.5;
	public static final double LASER_MAX_RANGE = 26.0;
	public static final int MAX_NEARBY_DRONES = 3;
	private static final double DRONE_CHECK_RADIUS = 28.0;
	private static final double BOSS_BAR_RANGE = 42.0;
	private static final float ELECTRIC_WEAKNESS_MULTIPLIER = 1.35f;

	private static final DustParticleOptions LASER_RED = new DustParticleOptions(0xFF1A28, 0.95f);
	private static final DustParticleOptions SPARK_CYAN = new DustParticleOptions(0x5CEEFF, 1.1f);
	private static final DustParticleOptions SPARK_GOLD = new DustParticleOptions(0xFFE066, 1.0f);
	private static final DustParticleOptions SIREN_AMBER = new DustParticleOptions(0xFF9C1A, 1.1f);

	private static final EntityDataAccessor<Byte> DATA_ATTACK_STATE =
			SynchedEntityData.defineId(SkullcraneOverlord.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(SkullcraneOverlord.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASE_TWO =
			SynchedEntityData.defineId(SkullcraneOverlord.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.tomyen.skullcrane_overlord"),
			BossEvent.BossBarColor.WHITE,
			BossEvent.BossBarOverlay.NOTCHED_10);

	// Server-side phase tracking
	private boolean phaseTwoTriggered;

	// Client-side animation smoothing
	private byte prevClientState = STATE_IDLE;
	private int clientStateTicks;
	private float treadScroll;
	private float treadScrollO;

	public SkullcraneOverlord(EntityType<? extends SkullcraneOverlord> type, Level level) {
		super(type, level);
		xpReward = 170;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 240.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ARMOR_TOUGHNESS, 3.0)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.2)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ATTACK_STATE, STATE_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_PHASE_TWO, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new OverlordAttackGoal(this));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.65));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Synced State Accessors -------------------------------------------------------------------------------

	public byte attackState() {
		return entityData.get(DATA_ATTACK_STATE);
	}

	public int animTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isPhaseTwo() {
		return entityData.get(DATA_PHASE_TWO);
	}

	void setAttackState(byte state, int timer) {
		entityData.set(DATA_ATTACK_STATE, state);
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	void setAnimTimer(int timer) {
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	boolean consumePhaseTwoBurstTrigger() {
		if (isPhaseTwo() && !phaseTwoTriggered) {
			phaseTwoTriggered = true;
			return true;
		}
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("PhaseTwoTriggered", phaseTwoTriggered);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		phaseTwoTriggered = input.getBooleanOr("PhaseTwoTriggered", false);
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	// --- Ticking & Boss Bar -----------------------------------------------------------------------------------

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
		float ratio = getHealth() / getMaxHealth();
		bossEvent.setProgress(Mth.clamp(ratio, 0.0f, 1.0f));
		if (ratio <= 0.5f && !isPhaseTwo()) {
			entityData.set(DATA_PHASE_TWO, true);
		}
		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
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
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (isAlive() && player.distanceToSqr(this) <= BOSS_BAR_RANGE * BOSS_BAR_RANGE) {
			bossEvent.addPlayer(player);
		}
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
		if (level() instanceof ServerLevel level && deathTime == 1) {
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.4, getZ(), 4, 0.7, 0.6, 0.7, 0.05);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.4, getZ(), 36, 0.9, 0.9, 0.9, 0.25);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.8, getZ(), 20, 0.7, 0.6, 0.7, 0.06);
		}
	}

	// --- Electric / Tesla Weakness (+35%) ---------------------------------------------------------------------

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean electric = isElectricDamage(source);
		if (electric) {
			amount *= ELECTRIC_WEAKNESS_MULTIPLIER;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && electric) {
			Vec3 center = getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 18, 0.6, 0.7, 0.6, 0.18);
			level.sendParticles(SPARK_CYAN, center.x, center.y, center.z, 10, 0.55, 0.6, 0.55, 0.04);
			level.sendParticles(SPARK_GOLD, center.x, center.y, center.z, 6, 0.45, 0.5, 0.45, 0.03);
			level.playSound(null, center.x, center.y, center.z,
					SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.45f, 1.75f + random.nextFloat() * 0.25f);
		}
		return hurt;
	}

	private static boolean isElectricDamage(DamageSource source) {
		if (source.is(DamageTypeTags.IS_LIGHTNING)) {
			return true;
		}
		String msgId = source.getMsgId().toLowerCase(Locale.ROOT);
		if (msgId.contains("lightning") || msgId.contains("electric") || msgId.contains("tesla") || msgId.contains("shock")) {
			return true;
		}
		if (source.getEntity() instanceof LivingEntity attacker) {
			if (attacker.getMainHandItem().getItem() instanceof TeslaArcWelderItem
					|| attacker.getOffhandItem().getItem() instanceof TeslaArcWelderItem
					|| attacker.getUseItem().getItem() instanceof TeslaArcWelderItem) {
				return true;
			}
		}
		return false;
	}

	boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	// --- Model-Aligned World Anchor Points --------------------------------------------------------------------

	/** Right-side crimson cybernetic optic eye world position (viewer's right, front of skull faceplate). */
	Vec3 opticEyePos() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		// Model +X is mob's left / viewer's right when facing front (-Z -> forward in world):
		// Right vector = (-cos(yaw), 0, -sin(yaw)), Left vector = (cos(yaw), 0, sin(yaw))
		double leftX = Mth.cos(yaw);
		double leftZ = Mth.sin(yaw);
		return position().add(fwdX * 0.72 + leftX * 0.19, 1.75, fwdZ * 0.72 + leftZ * 0.19);
	}

	/** Left and right twin exhaust stack tip positions (rear-top corners of chassis). */
	Vec3 exhaustPos(boolean leftSide) {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		double sideSign = leftSide ? 1.0 : -1.0;
		double sideX = Mth.cos(yaw) * sideSign;
		double sideZ = Mth.sin(yaw) * sideSign;
		return position().add(fwdX * -0.32 + sideX * 0.50, 2.58, fwdZ * -0.32 + sideZ * 0.50);
	}

	Vec3 beaconTopPos() {
		return position().add(0.0, 2.52, 0.0);
	}

	// --- 3 Readable Boss Attacks ------------------------------------------------------------------------------

	/** Attack 1: Twin Servo Claw Slam — heavy frontal clamp/slam + brief immobilize & inward pull! */
	void performClawSlam(ServerLevel level) {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		Vec3 impact = position().add(forward.scale(2.1)).add(0.0, 0.35, 0.0);

		playSound(Skullcranes.CLAMP, 1.8f, 0.65f + random.nextFloat() * 0.1f);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.9f, 0.75f);

		BlockState ground = level.getBlockState(BlockPos.containing(impact).below());
		if (ground.isAir()) {
			ground = Blocks.IRON_BLOCK.defaultBlockState();
		}
		int ring = 26;
		for (int i = 0; i < ring; i++) {
			float a = i * Mth.TWO_PI / ring;
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
					impact.x, impact.y, impact.z, 0, Mth.cos(a), 0.25, Mth.sin(a), 0.45);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, impact.x, impact.y + 0.5, impact.z, 18, 0.7, 0.4, 0.7, 0.16);
		level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y + 0.6, impact.z, 14, 0.6, 0.4, 0.6, 0.12);

		float slamDamage = isPhaseTwo() ? 16.5f : 14.0f;
		DamageSource source = damageSources().mobAttack(this);
		AABB hitArea = new AABB(impact, impact).inflate(2.4, 1.8, 2.4);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, hitArea,
				e -> e != this && !(e instanceof SkullcraneOverlord) && !(e instanceof Skullcrane) && isValidTarget(e))) {
			Vec3 toVictim = victim.position().subtract(position());
			double dist = toVictim.horizontalDistance();
			if (dist > CLAW_SLAM_REACH + 0.6) {
				continue;
			}
			// Check frontal arc (or very close around the claws)
			if (dist > 1.3 && toVictim.horizontal().normalize().dot(forward) < 0.15) {
				continue;
			}
			if (victim.hurtServer(level, source, slamDamage)) {
				// Clamp pull slightly inward toward the impact zone & briefly immobilize (Slowness V for 1.4s)
				Vec3 pull = impact.subtract(victim.position());
				Vec3 pullHoriz = new Vec3(pull.x, 0.0, pull.z);
				if (pullHoriz.lengthSqr() > 0.04) {
					pullHoriz = pullHoriz.normalize().scale(0.55);
					victim.push(pullHoriz.x, 0.18, pullHoriz.z);
					victim.needsSync = true;
				}
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 28, 4), this);
			}
		}
	}

	/** Attack 2 (Windup): 20-tick crimson targeting laser beam + escalating siren whine from right optic eye. */
	void emitLaserChargeBeam(ServerLevel level, @Nullable LivingEntity target, int elapsed) {
		Vec3 eye = opticEyePos();
		Vec3 dir;
		double length = 14.0;
		if (isValidTarget(target)) {
			Vec3 aim = target.getEyePosition().subtract(0.0, 0.25, 0.0);
			Vec3 diff = aim.subtract(eye);
			length = Mth.clamp(diff.length(), 2.0, LASER_MAX_RANGE);
			dir = diff.normalize();
		} else {
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			dir = new Vec3(-Mth.sin(yaw), -0.05, Mth.cos(yaw)).normalize();
		}

		// Visible targeting sight-line particles
		double step = elapsed > 12 ? 0.65 : 1.0;
		for (double d = 0.4; d < length; d += step) {
			Vec3 p = eye.add(dir.scale(d));
			level.sendParticles(LASER_RED, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		// Converging charge sparks on the crimson lens
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, eye.x, eye.y, eye.z, 2, 0.14, 0.14, 0.14, 0.03);

		// Escalating siren whine during charge
		if (elapsed == 0) {
			level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.3f, 1.45f);
		} else if (elapsed % 5 == 0) {
			float pitch = 1.15f + (elapsed / (float) LASER_CHARGE_TICKS) * 0.75f;
			level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 1.1f, pitch);
		}
	}

	/** Attack 2 (Fire): fires one high-velocity crimson {@link OverlordLaserBolt} with optional sweeping yaw spread. */
	void fireLaserShot(ServerLevel level, @Nullable LivingEntity target, float yawSpreadDeg) {
		Vec3 eye = opticEyePos();
		Vec3 dir;
		if (isValidTarget(target)) {
			Vec3 aim = target.getEyePosition().subtract(0.0, 0.25, 0.0);
			dir = aim.subtract(eye).normalize();
		} else {
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			dir = new Vec3(-Mth.sin(yaw), -0.05, Mth.cos(yaw)).normalize();
		}
		if (Math.abs(yawSpreadDeg) > 0.01f) {
			dir = dir.yRot(yawSpreadDeg * Mth.DEG_TO_RAD);
		}

		float boltDamage = isPhaseTwo() ? 10.0f : 8.5f;
		OverlordLaserBolt bolt = new OverlordLaserBolt(level, this, eye, boltDamage);
		bolt.shoot(dir.x, dir.y, dir.z, OverlordLaserBolt.SPEED, 0.8f);
		level.addFreshEntity(bolt);

		level.sendParticles(LASER_RED, eye.x, eye.y, eye.z, 8, 0.12, 0.12, 0.12, 0.05);
		level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.15f, 1.65f + random.nextFloat() * 0.15f);
	}

	/** Attack 3 (Windup): flashing amber roof beacon alarm + pressurized steam venting from both exhaust stacks! */
	void emitOverdriveSirenPulse(ServerLevel level, int elapsed) {
		Vec3 leftStack = exhaustPos(true);
		Vec3 rightStack = exhaustPos(false);
		level.sendParticles(ParticleTypes.CLOUD, leftStack.x, leftStack.y, leftStack.z, 4, 0.12, 0.18, 0.12, 0.08);
		level.sendParticles(ParticleTypes.CLOUD, rightStack.x, rightStack.y, rightStack.z, 4, 0.12, 0.18, 0.12, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, leftStack.x, leftStack.y, leftStack.z, 2, 0.1, 0.12, 0.1, 0.05);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, rightStack.x, rightStack.y, rightStack.z, 2, 0.1, 0.12, 0.1, 0.05);

		Vec3 beacon = beaconTopPos();
		if (elapsed % 2 == 0) {
			level.sendParticles(SIREN_AMBER, beacon.x, beacon.y, beacon.z, 6, 0.25, 0.18, 0.25, 0.04);
		}
		if (elapsed == 0) {
			level.playSound(null, beacon.x, beacon.y, beacon.z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.6f, 1.35f);
			level.playSound(null, beacon.x, beacon.y, beacon.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.2f, 0.7f);
		} else if (elapsed % 6 == 0) {
			float sirenPitch = ((elapsed / 6) % 2 == 0) ? 1.55f : 1.15f;
			level.playSound(null, beacon.x, beacon.y, beacon.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 1.4f, sirenPitch);
		}
	}

	/** Attack 3 (Summon): calls down up to 2 {@link Skullcranes#SKULLCRANE} drones, capped at {@value #MAX_NEARBY_DRONES} nearby! */
	void summonDroneReinforcements(ServerLevel level, @Nullable LivingEntity target) {
		int existing = level.getEntitiesOfClass(Skullcrane.class, getBoundingBox().inflate(DRONE_CHECK_RADIUS), LivingEntity::isAlive).size();
		int toSpawn = Math.min(2, Math.max(0, MAX_NEARBY_DRONES - existing));
		if (toSpawn <= 0) {
			return;
		}
		level.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.35f, 1.25f);
		for (int i = 0; i < toSpawn; i++) {
			Skullcrane drone = Skullcranes.SKULLCRANE.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (drone == null) {
				continue;
			}
			float side = (i == 0 ? -1.0f : 1.0f);
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			double sx = getX() + Mth.cos(yaw) * side * 2.4;
			double sy = getY() + 3.2 + random.nextDouble() * 0.6;
			double sz = getZ() + Mth.sin(yaw) * side * 2.4;
			drone.snapTo(sx, sy, sz, getYRot(), 0.0f);
			drone.finalizeSpawn(level, level.getCurrentDifficultyAt(drone.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
			if (isValidTarget(target)) {
				drone.setTarget(target);
			}
			level.addFreshEntity(drone);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, sx, sy, sz, 14, 0.35, 0.35, 0.35, 0.1);
			level.sendParticles(ParticleTypes.CLOUD, sx, sy, sz, 8, 0.3, 0.3, 0.3, 0.04);
		}
	}

	/** Attack 3 (Charge): charges forward on its caterpillar treads, ramming enemies along its path! */
	void performOverdriveChargeStep(ServerLevel level, @Nullable LivingEntity target, Set<UUID> rammedThisCharge) {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		Vec3 current = getDeltaMovement();
		double chargeSpeed = 0.56;
		setDeltaMovement(forward.x * chargeSpeed, current.y, forward.z * chargeSpeed);

		// Tread sparks, exhaust steam & clanking audio
		if (tickCount % 2 == 0) {
			Vec3 leftStack = exhaustPos(true);
			Vec3 rightStack = exhaustPos(false);
			level.sendParticles(ParticleTypes.CLOUD, leftStack.x, leftStack.y, leftStack.z, 2, 0.08, 0.12, 0.08, 0.06);
			level.sendParticles(ParticleTypes.CLOUD, rightStack.x, rightStack.y, rightStack.z, 2, 0.08, 0.12, 0.08, 0.06);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.25, getZ(), 5, 0.75, 0.1, 0.75, 0.08);
		}
		if (tickCount % 5 == 0) {
			playSound(SoundEvents.IRON_GOLEM_STEP, 1.35f, 0.85f);
			playSound(SoundEvents.PISTON_EXTEND, 0.65f, 1.1f);
		}

		// Ram nearby enemies once per charge
		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.85, 0.3, 0.85),
				e -> e != this && !(e instanceof SkullcraneOverlord) && !(e instanceof Skullcrane)
						&& !rammedThisCharge.contains(e.getUUID()) && isValidTarget(e))) {
			rammedThisCharge.add(victim.getUUID());
			if (victim.hurtServer(level, source, 11.5f)) {
				Vec3 push = victim.position().subtract(position());
				Vec3 horiz = new Vec3(push.x, 0.0, push.z);
				horiz = horiz.lengthSqr() < 1.0E-4 ? forward : horiz.normalize();
				victim.push(horiz.x * 1.15, 0.42, horiz.z * 1.15);
				victim.needsSync = true;
				level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
				level.playSound(null, victim.getX(), victim.getY(), victim.getZ(),
						SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.1f, 0.8f);
			}
		}
	}

	// --- Client-Side Particles & Animation Helpers ------------------------------------------------------------

	private void clientTick() {
		byte state = attackState();
		if (state != prevClientState) {
			prevClientState = state;
			clientStateTicks = 0;
		} else {
			clientStateTicks++;
		}

		treadScrollO = treadScroll;
		double dx = getX() - xo;
		double dz = getZ() - zo;
		treadScroll += (float) Math.sqrt(dx * dx + dz * dz) * 3.2f;

		// Continuous exhaust smoke puffs from both iron smokestacks
		int smokePeriod = isPhaseTwo() ? 3 : 6;
		if (tickCount % smokePeriod == 0) {
			Vec3 left = exhaustPos(true);
			Vec3 right = exhaustPos(false);
			level().addParticle(ParticleTypes.SMOKE, left.x, left.y, left.z, 0.0, 0.06, 0.0);
			level().addParticle(ParticleTypes.SMOKE, right.x, right.y, right.z, 0.0, 0.06, 0.0);
			if (isPhaseTwo() && random.nextInt(2) == 0) {
				level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, left.x, left.y + 0.05, left.z, 0.0, 0.04, 0.0);
				level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, right.x, right.y + 0.05, right.z, 0.0, 0.04, 0.0);
			}
		}
		if (state == STATE_OVERDRIVE_BARRAGE && tickCount % 2 == 0) {
			Vec3 beacon = beaconTopPos();
			level().addParticle(SIREN_AMBER, beacon.x, beacon.y, beacon.z, 0.0, 0.03, 0.0);
		}
	}

	public float animProgress(float partialTicks) {
		int duration = switch (attackState()) {
			case STATE_CLAW_SLAM -> CLAW_SLAM_TICKS;
			case STATE_LASER_CHARGE -> LASER_CHARGE_TICKS;
			case STATE_LASER_FIRE -> LASER_FIRE_TICKS;
			case STATE_OVERDRIVE_BARRAGE -> OVERDRIVE_TICKS;
			default -> 1;
		};
		if (attackState() == STATE_IDLE) {
			return 0.0f;
		}
		return Mth.clamp((animTimer() + partialTicks) / (float) duration, 0.0f, 1.0f);
	}

	public float treadScroll(float partialTicks) {
		return Mth.lerp(partialTicks, treadScrollO, treadScroll);
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 35;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Skullcranes.AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Skullcranes.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Skullcranes.DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		// Heavy metallic caterpillar tread clanking
		playSound(SoundEvents.IRON_GOLEM_STEP, 1.0f, 0.72f + random.nextFloat() * 0.1f);
		if (random.nextInt(2) == 0) {
			playSound(SoundEvents.PISTON_CONTRACT, 0.35f, 0.65f + random.nextFloat() * 0.15f);
		}
	}

	@Override
	public float getVoicePitch() {
		return 0.58f + random.nextFloat() * 0.08f;
	}

	@Override
	protected float getSoundVolume() {
		return 1.35f;
	}
}
