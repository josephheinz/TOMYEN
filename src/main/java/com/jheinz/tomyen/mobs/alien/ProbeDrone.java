package com.jheinz.tomyen.mobs.alien;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ColorParticleOption;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.alien.Ufo;
import com.jheinz.tomyen.alien.UfoSightings;

/**
 * Probe Drone (~24 HP, 0.85 x 0.9): floating retro-scifi chrome-and-obsidian stepped octagonal scanner orb
 * with 3 rotating antenna fins and a glowing emerald-cyan lens eye projecting a downward scanning beam.
 *
 * <p>Hovers 2.5-5 blocks above the ground, drifts over nearby players, and locks its emerald scanning beam onto them
 * with a live actionbar percentage warning and rising sonar pings. Staying inside the beam for 100 ticks (~5 seconds)
 * triggers an alien transmission chime and summons a {@link Ufo} via {@link UfoSightings#visit} (or
 * {@link UfoSightings#land} 35% of the time) before warping away!
 */
public class ProbeDrone extends Monster {
	public static final int SCAN_COMPLETE_TICKS = 100;
	private static final double MIN_HOVER = 2.6;
	private static final double MAX_HOVER = 4.8;
	private static final double DETECT_RANGE = 24.0;
	private static final double BEAM_RADIUS = 3.4;
	private static final double BEAM_MAX_HEIGHT = 7.2;
	private static final double CROWD_RADIUS = 48.0;
	private static final double HOVER_SPEED = 0.24;
	private static final double CHASE_SPEED = 0.27;
	private static final int EMERALD_DUST = 0x2AF5A8;
	private static final int CYAN_DUST = 0x62FFE8;

	private static final EntityDataAccessor<Integer> DATA_SCAN_PROGRESS =
			SynchedEntityData.defineId(ProbeDrone.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_SCANNING =
			SynchedEntityData.defineId(ProbeDrone.class, EntityDataSerializers.BOOLEAN);

	private Vec3 home = Vec3.ZERO;
	private @Nullable Vec3 patrolTarget;
	private @Nullable UUID scannedPlayerId;
	private int patrolTimer;
	private int scanProgress;
	private boolean warnedEscaped;

	public ProbeDrone(EntityType<? extends ProbeDrone> type, Level level) {
		super(type, level);
		xpReward = 9;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.FLYING_SPEED, 0.32)
				.add(Attributes.ARMOR, 3.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.35)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	public static boolean checkProbeDroneSpawnRules(EntityType<ProbeDrone> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason == EntitySpawnReason.NATURAL) {
			if (!level.canSeeSky(pos) || random.nextInt(4) != 0) {
				return false;
			}
			AABB area = new AABB(pos).inflate(CROWD_RADIUS);
			if (!level.getEntitiesOfClass(ProbeDrone.class, area).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SCAN_PROGRESS, 0);
		builder.define(DATA_SCANNING, false);
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
		// Lift up to floating altitude (2.8-4.5 blocks above ground) when spawned on ground
		int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
		double liftY = Math.max(getY(), ground + 3.2 + random.nextDouble() * 1.2);
		if (level.isEmptyBlock(BlockPos.containing(getX(), liftY, getZ()))) {
			setPos(getX(), liftY, getZ());
		}
		home = position();
		return super.finalizeSpawn(level, difficulty, reason, groupData);
	}

	public int scanProgress() {
		return entityData.get(DATA_SCAN_PROGRESS);
	}

	public float scanFraction() {
		return Mth.clamp(scanProgress() / (float) SCAN_COMPLETE_TICKS, 0.0f, 1.0f);
	}

	public boolean isScanning() {
		return entityData.get(DATA_SCANNING);
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public void travel(Vec3 input) {
		if (isAlive()) {
			move(MoverType.SELF, getDeltaMovement());
		} else {
			super.travel(input);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			spawnClientBeamParticles();
			return;
		}
		if (!(level() instanceof ServerLevel serverLevel) || !isAlive()) {
			return;
		}
		if (home.equals(Vec3.ZERO)) {
			home = position();
		}

		ServerPlayer target = findScanTarget(serverLevel);
		if (target != null) {
			steerTowardPlayer(target);
			facePosition(target.position());
			if (isPlayerInsideBeam(target)) {
				tickScanning(serverLevel, target);
			} else {
				decayScan(serverLevel);
			}
		} else {
			decayScan(serverLevel);
			patrolAroundHome(serverLevel);
		}
	}

	private @Nullable ServerPlayer findScanTarget(ServerLevel level) {
		if (scannedPlayerId != null) {
			Player current = level.getPlayerByUUID(scannedPlayerId);
			if (current instanceof ServerPlayer sp && isValidTarget(sp) && distanceToSqr(sp) <= (DETECT_RANGE + 6.0) * (DETECT_RANGE + 6.0)) {
				return sp;
			}
		}
		ServerPlayer best = null;
		double bestDistSq = DETECT_RANGE * DETECT_RANGE;
		for (ServerPlayer player : level.players()) {
			if (!isValidTarget(player)) {
				continue;
			}
			double dSq = distanceToSqr(player);
			if (dSq < bestDistSq && hasLineOfSight(player)) {
				bestDistSq = dSq;
				best = player;
			}
		}
		return best;
	}

	private boolean isValidTarget(ServerPlayer player) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private boolean isPlayerInsideBeam(ServerPlayer player) {
		double dx = player.getX() - getX();
		double dz = player.getZ() - getZ();
		double dy = getY() - player.getY();
		return (dx * dx + dz * dz) <= BEAM_RADIUS * BEAM_RADIUS
				&& dy >= 0.4 && dy <= BEAM_MAX_HEIGHT
				&& hasLineOfSight(player);
	}

	private void steerTowardPlayer(ServerPlayer target) {
		double bob = Math.sin(tickCount * 0.1) * 0.25;
		int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, target.getBlockX(), target.getBlockZ());
		double wantedY = Math.max(target.getY() + 3.2, ground + MIN_HOVER) + bob;
		wantedY = Math.min(wantedY, target.getY() + 4.4);
		Vec3 goal = new Vec3(target.getX(), wantedY, target.getZ());
		steer(goal, isScanning() ? HOVER_SPEED * 0.72 : CHASE_SPEED);
	}

	private void patrolAroundHome(ServerLevel level) {
		if (patrolTarget == null || --patrolTimer <= 0 || position().distanceToSqr(patrolTarget) < 2.25) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			double dist = 4.0 + random.nextDouble() * 10.0;
			double px = home.x + Math.cos(angle) * dist;
			double pz = home.z + Math.sin(angle) * dist;
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(px), Mth.floor(pz));
			double py = ground + MIN_HOVER + random.nextDouble() * (MAX_HOVER - MIN_HOVER);
			patrolTarget = new Vec3(px, py, pz);
			patrolTimer = 80 + random.nextInt(80);
		}
		double bob = Math.sin(tickCount * 0.08) * 0.22;
		Vec3 targetPos = patrolTarget.add(0.0, bob, 0.0);
		steer(targetPos, HOVER_SPEED * 0.55);
		facePosition(targetPos);
	}

	private void steer(Vec3 goal, double maxSpeed) {
		Vec3 to = goal.subtract(position());
		double dist = to.length();
		Vec3 wanted = dist < 0.05 ? Vec3.ZERO : to.scale(Math.min(maxSpeed, dist * 0.14) / dist);
		setDeltaMovement(getDeltaMovement().lerp(wanted, 0.14));
	}

	private void facePosition(Vec3 target) {
		double dx = target.x - getX();
		double dz = target.z - getZ();
		if (dx * dx + dz * dz > 1.0E-4) {
			float wantedYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
			float yaw = Mth.approachDegrees(getYRot(), wantedYaw, 8.0f);
			setYRot(yaw);
			setYHeadRot(yaw);
			yBodyRot = yaw;
		}
	}

	private void tickScanning(ServerLevel level, ServerPlayer player) {
		scannedPlayerId = player.getUUID();
		warnedEscaped = false;
		entityData.set(DATA_SCANNING, true);
		scanProgress = Math.min(SCAN_COMPLETE_TICKS, scanProgress + 1);
		entityData.set(DATA_SCAN_PROGRESS, scanProgress);

		// Downward scanning beam particles on server so all players see the intense lock-on cone
		if (tickCount % 2 == 0) {
			double beamHeight = Math.max(1.0, getY() - player.getY());
			for (int i = 0; i < 4; i++) {
				double t = random.nextDouble();
				double radius = 0.22 + t * 1.45;
				double angle = random.nextDouble() * Mth.TWO_PI;
				double px = getX() + Math.cos(angle) * radius;
				double py = getY() - t * beamHeight;
				double pz = getZ() + Math.sin(angle) * radius;
				int color = (i % 2 == 0) ? EMERALD_DUST : CYAN_DUST;
				level.sendParticles(new DustParticleOptions(color, 0.9f), px, py, pz, 1, 0.03, 0.03, 0.03, 0.0);
			}
		}

		// Live actionbar warning
		if (scanProgress == 1 || scanProgress % 5 == 0) {
			int pct = Math.min(100, scanProgress * 100 / SCAN_COMPLETE_TICKS);
			ChatFormatting color = pct >= 80 ? ChatFormatting.RED : pct >= 50 ? ChatFormatting.YELLOW : ChatFormatting.AQUA;
			player.sendOverlayMessage(Component.translatable("message.tomyen.probe_drone.scanning", pct).withStyle(color));
		}

		// Rising sonar pings
		int pingInterval = scanProgress >= 70 ? 8 : 15;
		if (scanProgress % pingInterval == 0) {
			float pitch = 0.75f + 1.15f * (scanProgress / (float) SCAN_COMPLETE_TICKS);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.HOSTILE, 1.1f, pitch);
		}

		if (scanProgress >= SCAN_COMPLETE_TICKS) {
			completeScanAndSummonUfo(level, player);
		}
	}

	private void decayScan(ServerLevel level) {
		entityData.set(DATA_SCANNING, false);
		if (scanProgress > 0) {
			scanProgress = Math.max(0, scanProgress - 2);
			entityData.set(DATA_SCAN_PROGRESS, scanProgress);
			if (scanProgress == 0 && !warnedEscaped && scannedPlayerId != null) {
				warnedEscaped = true;
				Player prev = level.getPlayerByUUID(scannedPlayerId);
				if (prev instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.probe_drone.escaped").withStyle(ChatFormatting.GREEN));
				}
				scannedPlayerId = null;
			}
		}
	}

	private void completeScanAndSummonUfo(ServerLevel level, ServerPlayer player) {
		// Bright green transmission flash & alien chime
		level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFF38FFA8), getX(), getY() + 0.45, getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(new DustParticleOptions(EMERALD_DUST, 1.4f), getX(), getY() + 0.45, getZ(), 28, 0.5, 0.5, 0.5, 0.08);
		level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.45, getZ(), 18, 0.35, 0.35, 0.35, 0.14);
		level.playSound(null, getX(), getY(), getZ(), Aliens.UFO_TAKE, SoundSource.HOSTILE, 1.6f, 1.25f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4f, 1.45f);

		// 35% chance to land a UFO (falling back to visit if terrain isn't flat), 65% chance to visit
		Ufo ufo = null;
		if (random.nextFloat() < 0.35f) {
			ufo = UfoSightings.land(level, player);
		}
		if (ufo == null) {
			UfoSightings.visit(level, player);
		}
		player.sendOverlayMessage(Component.translatable("message.tomyen.probe_drone.summoned").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		discard();
	}

	private void spawnClientBeamParticles() {
		boolean scanning = isScanning();
		if (!scanning && random.nextInt(4) != 0) {
			return;
		}
		double drop = 0.3 + random.nextDouble() * (scanning ? 3.2 : 2.2);
		double radius = 0.15 + (drop / 3.5) * (scanning ? 0.95 : 0.55);
		double angle = random.nextDouble() * Mth.TWO_PI;
		double px = getX() + Math.cos(angle) * radius;
		double py = getY() - drop * 0.85;
		double pz = getZ() + Math.sin(angle) * radius;
		level().addParticle(new DustParticleOptions(random.nextBoolean() ? EMERALD_DUST : CYAN_DUST, scanning ? 0.85f : 0.55f),
				px, py, pz, 0.0, -0.04, 0.0);
		if (scanning && random.nextInt(3) == 0) {
			level().addParticle(ParticleTypes.GLOW, px, py, pz, 0.0, -0.02, 0.0);
		}
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level) {
			if (scannedPlayerId != null && scanProgress > 0) {
				Player prev = level.getPlayerByUUID(scannedPlayerId);
				if (prev instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.probe_drone.interrupted").withStyle(ChatFormatting.AQUA));
				}
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.45, getZ(), 18, 0.3, 0.3, 0.3, 0.15);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.45, getZ(), 12, 0.25, 0.25, 0.25, 0.04);
		}
		super.die(source);
	}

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
		return Aliens.UFO_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Aliens.UFO_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.35f + random.nextFloat() * 0.15f;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("Home", Vec3.CODEC, home);
		output.putInt("ScanProgress", scanProgress);
		output.storeNullable("ScannedPlayer", UUIDUtil.CODEC, scannedPlayerId);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("Home", Vec3.CODEC).orElse(position());
		scanProgress = input.getIntOr("ScanProgress", 0);
		scannedPlayerId = input.read("ScannedPlayer", UUIDUtil.CODEC).orElse(null);
		entityData.set(DATA_SCAN_PROGRESS, scanProgress);
	}
}
