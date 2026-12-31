package com.jheinz.tomyen.boss.matriarch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.equipment.Equipment;
import com.jheinz.tomyen.fishing.catfish.GiantCatfishes;
import com.jheinz.tomyen.fishing.fish.Fishes;

/**
 * Tier 2 Aquatic/Fishing Boss: the Dread Catfish Matriarch (~3.8 blocks long, 220 HP).
 *
 * <p>An armored, mossy slate-green river leviathan with a glowing cyan angler lantern dangling
 * above its fanged jaws. Fully amphibious: swims rapidly in deep water AND lunges/slithers
 * ashore onto riverbanks to hunt down players who try to cheese from land (never suffocates
 * or dries out on land).
 *
 * <p>Features 3 readable, synched attack states:
 * <ul>
 *   <li><b>Abyssal Jaw Lunge</b>: 14-tick jaw-open lantern-flare windup followed by a forward snapping lunge.</li>
 *   <li><b>Lure Pulse &amp; Brine Spray</b>: 18-tick bright cyan lantern flash that briefly tugs/dazes nearby prey,
 *       then unleashes a 3-bolt fan of pressurized {@link AbyssalBrineProjectile} orbs.</li>
 *   <li><b>Maelstrom Surge (Phase 2 &lt;50% HP)</b>: 24-tick spinning vortex that detonates a 6-block bubble/splash
 *       shockwave launching enemies upward.</li>
 * </ul>
 */
public class DreadCatfishMatriarch extends Monster {
	public static final byte STATE_IDLE = 0;
	public static final byte STATE_JAW_WINDUP = 1;
	public static final byte STATE_JAW_LUNGE = 2;
	public static final byte STATE_LURE_PULSE = 3;
	public static final byte STATE_LURE_RECOVER = 4;
	public static final byte STATE_MAELSTROM = 5;

	public static final int JAW_WINDUP_TICKS = 14;
	public static final int JAW_LUNGE_TICKS = 14;
	public static final int LURE_PULSE_TICKS = 18;
	public static final int LURE_RECOVER_TICKS = 8;
	public static final int MAELSTROM_TICKS = 24;
	public static final int MAELSTROM_BURST_TICK = 18;

	private static final double BOSS_BAR_RANGE = 48.0;
	private static final double MAELSTROM_RADIUS = 6.0;
	private static final float MAELSTROM_DAMAGE = 11.0f;
	private static final DustParticleOptions CYAN_FLARE = new DustParticleOptions(0x46F8FF, 1.55f);
	private static final DustParticleOptions DEEP_CYAN = new DustParticleOptions(0x18B8CE, 1.2f);

	private static final EntityDataAccessor<Byte> DATA_STATE =
			SynchedEntityData.defineId(DreadCatfishMatriarch.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(DreadCatfishMatriarch.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASE2 =
			SynchedEntityData.defineId(DreadCatfishMatriarch.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			java.util.UUID.randomUUID(),
			Component.translatable("entity.tomyen.dread_catfish_matriarch"),
			BossEvent.BossBarColor.BLUE,
			BossEvent.BossBarOverlay.NOTCHED_10);

	private final WaterBoundPathNavigation waterNavigation;
	private final GroundPathNavigation groundNavigation;

	// Server side
	private boolean phase2Announced;
	private int shoreHopCooldown;

	// Client-side smoothed animation accumulators
	private float swim;
	private float swimO;
	private float tailPhase;
	private float tailPhaseO;
	private float mouth;
	private float mouthO;
	private float lureFlare;
	private float lureFlareO;
	private float pitch;
	private float pitchO;
	private float maelstromSpin;
	private float maelstromSpinO;

	public DreadCatfishMatriarch(EntityType<? extends DreadCatfishMatriarch> type, Level level) {
		super(type, level);
		xpReward = 150;
		moveControl = new AmphibiousMoveControl(this);
		waterNavigation = new WaterBoundPathNavigation(this, level);
		groundNavigation = new GroundPathNavigation(this, level);
		groundNavigation.setCanFloat(true);
		setPathfindingMalus(PathType.WATER, 0.0f);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 220.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.ARMOR_TOUGHNESS, 2.0)
				.add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.3)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
				.add(Attributes.MOVEMENT_SPEED, 0.36)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.2);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_PHASE2, false);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new GroundPathNavigation(this, level);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new MatriarchAttackGoal(this));
		goalSelector.addGoal(5, new RandomSwimmingGoal(this, 0.8, 40));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Amphibious physiology -----------------------------------------------------------------------------------

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	public int getMaxHeadXRot() {
		return 25;
	}

	@Override
	public int getMaxHeadYRot() {
		return 35;
	}

	@Override
	protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
		moveRelative(0.11f, input);
		move(MoverType.SELF, getDeltaMovement());
		setDeltaMovement(getDeltaMovement().scale(0.89));
		// Climbing out of water onto riverbanks to pursue land targets
		LivingEntity target = getTarget();
		if (horizontalCollision && target != null && target.getY() >= getY() - 0.25) {
			Vec3 dir = target.position().subtract(position()).multiply(1.0, 0.0, 1.0);
			if (dir.lengthSqr() > 1.0E-4) {
				dir = dir.normalize();
				setDeltaMovement(dir.x * 0.34, 0.38, dir.z * 0.34);
				needsSync = true;
			}
		} else if (getNavigation().isDone() && target == null && attackState() == STATE_IDLE) {
			setDeltaMovement(getDeltaMovement().add(0.0, -0.004, 0.0));
		}
	}

	private void updateAmphibiousNavigation() {
		LivingEntity target = getTarget();
		boolean chaseOnLand = target != null && !target.isInWater() && target.getY() > getY() + 0.3;
		if (isInWater() && !chaseOnLand) {
			if (navigation != waterNavigation) {
				navigation = waterNavigation;
			}
		} else {
			if (navigation != groundNavigation) {
				navigation = groundNavigation;
			}
		}
	}

	// --- Synched state helpers -----------------------------------------------------------------------------------

	public byte attackState() {
		return entityData.get(DATA_STATE);
	}

	public int animTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isPhase2() {
		return entityData.get(DATA_PHASE2);
	}

	void setAttackState(byte state) {
		entityData.set(DATA_STATE, state);
		entityData.set(DATA_ANIM_TIMER, 0);
	}

	void advanceAnimTimer() {
		entityData.set(DATA_ANIM_TIMER, animTimer() + 1);
	}

	/** Flat forward vector from current yaw. */
	Vec3 forward() {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
	}

	/** World position of the Matriarch's fanged jaws. */
	public Vec3 mouthPosition() {
		return position().add(forward().scale(1.55)).add(0.0, 0.55, 0.0);
	}

	/** World position of the dangling cyan angler lantern above the snout. */
	public Vec3 lanternPosition() {
		return position().add(forward().scale(1.85)).add(0.0, 1.35, 0.0);
	}

	@Nullable LivingEntity liveTarget() {
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive() || !canAttack(target)) {
			return null;
		}
		return target instanceof Player player && (player.isCreative() || player.isSpectator()) ? null : target;
	}

	// --- Attack action effects -----------------------------------------------------------------------------------

	/** Pulls and briefly dazes nearby prey during the Lure Pulse lantern flash. */
	void triggerLurePulse(ServerLevel level) {
		Vec3 lure = lanternPosition();
		playSound(SoundEvents.CONDUIT_ACTIVATE, 2.0f, 1.15f);
		for (int i = 0; i < 24; i++) {
			float angle = i * Mth.TWO_PI / 24.0f;
			level.sendParticles(CYAN_FLARE, lure.x + Mth.cos(angle) * 0.6, lure.y, lure.z + Mth.sin(angle) * 0.6,
					0, Mth.cos(angle) * 0.3, 0.02, Mth.sin(angle) * 0.3, 0.5);
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(15.0),
				e -> e != this && e.isAlive() && !(e instanceof DreadCatfishMatriarch)
						&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			Vec3 toLure = lure.subtract(victim.position());
			double dist = toLure.length();
			if (dist > 15.0 || dist < 1.5 || !hasLineOfSight(victim)) {
				continue;
			}
			Vec3 pull = new Vec3(toLure.x, 0.0, toLure.z).normalize().scale(0.32);
			victim.setDeltaMovement(victim.getDeltaMovement().add(pull.x, 0.1, pull.z));
			victim.needsSync = true;
			victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 45, 0), this);
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 0), this);
			level.sendParticles(CYAN_FLARE, victim.getX(), victim.getEyeY(), victim.getZ(), 8, 0.35, 0.25, 0.35, 0.02);
		}
	}

	/** Fires a 3-bolt fan of pressurized AbyssalBrineProjectile orbs toward the target. */
	void fireBrineFan(ServerLevel level, @Nullable LivingEntity target) {
		Vec3 origin = mouthPosition();
		Vec3 aim;
		if (target != null) {
			aim = target.position().add(0.0, target.getBbHeight() * 0.45, 0.0).subtract(origin);
		} else {
			aim = forward();
		}
		if (aim.lengthSqr() < 1.0E-4) {
			aim = forward();
		}
		double flatDist = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
		Vec3 baseDir = new Vec3(aim.x, aim.y + flatDist * 0.06, aim.z).normalize();

		float[] spreadDegrees = { -14.0f, 0.0f, 14.0f };
		for (float deg : spreadDegrees) {
			float rad = deg * Mth.DEG_TO_RAD;
			float cos = Mth.cos(rad);
			float sin = Mth.sin(rad);
			double dx = baseDir.x * cos - baseDir.z * sin;
			double dz = baseDir.x * sin + baseDir.z * cos;
			AbyssalBrineProjectile orb = new AbyssalBrineProjectile(level, this);
			orb.setPos(origin.x, origin.y, origin.z);
			orb.shoot(dx, baseDir.y, dz, 1.25f, 1.2f);
			level.addFreshEntity(orb);
		}
		playSound(GiantCatfishes.SPLASH, 2.0f, 0.9f);
		playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.6f, 0.85f);
		level.sendParticles(ParticleTypes.SPLASH, origin.x, origin.y, origin.z, 26, 0.5, 0.3, 0.5, 0.2);
	}

	/** Phase 2 Maelstrom Surge: 6-block bubble/splash shockwave launching enemies upward. */
	void detonateMaelstrom(ServerLevel level) {
		Vec3 center = position().add(0.0, 0.6, 0.0);
		playSound(GiantCatfishes.SLAP, 2.6f, 0.7f);
		playSound(SoundEvents.GENERIC_SPLASH, 2.4f, 0.65f);
		playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 2.0f, 0.8f);

		// Expanding 6-block water & cyan bubble shockwave rings
		for (int ring = 1; ring <= 3; ring++) {
			double r = MAELSTROM_RADIUS * (ring / 3.0);
			int count = 16 + ring * 10;
			for (int i = 0; i < count; i++) {
				float angle = i * Mth.TWO_PI / count;
				double px = center.x + Mth.cos(angle) * r;
				double pz = center.z + Mth.sin(angle) * r;
				level.sendParticles(ParticleTypes.SPLASH, px, center.y + 0.2, pz, 2, 0.15, 0.25, 0.15, 0.3);
				level.sendParticles(ParticleTypes.BUBBLE_POP, px, center.y + 0.4, pz, 1, 0.1, 0.15, 0.1, 0.08);
				if (i % 2 == 0) {
					level.sendParticles(CYAN_FLARE, px, center.y + 0.35, pz, 1, 0.08, 0.12, 0.08, 0.02);
				}
			}
		}

		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(MAELSTROM_RADIUS, 3.0, MAELSTROM_RADIUS),
				e -> e != this && e.isAlive() && !(e instanceof DreadCatfishMatriarch)
						&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double dist = Math.sqrt(victim.distanceToSqr(center.x, victim.getY(), center.z));
			if (dist > MAELSTROM_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.45, 1.0 - dist / (MAELSTROM_RADIUS + 1.5));
			float dmg = MAELSTROM_DAMAGE * falloff;
			if (victim.hurtServer(level, source, dmg)) {
				Vec3 away = victim.position().subtract(center).multiply(1.0, 0.0, 1.0);
				away = away.lengthSqr() < 1.0E-4 ? forward() : away.normalize();
				victim.setDeltaMovement(away.x * (0.9 * falloff), 0.72 * falloff + 0.2, away.z * (0.9 * falloff));
				victim.needsSync = true;
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0), this);
			}
		}
		capsizeBoats(MAELSTROM_RADIUS + 0.5, 1.15);
	}

	/** Overturns boats caught in a lunge or maelstrom. */
	void capsizeBoats(double radius, double strength) {
		for (AbstractBoat boat : level().getEntitiesOfClass(AbstractBoat.class, getBoundingBox().inflate(radius))) {
			List<Entity> riders = new ArrayList<>(boat.getPassengers());
			boat.ejectPassengers();
			Vec3 away = boat.position().subtract(position()).multiply(1.0, 0.0, 1.0);
			away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
			boat.push(away.x * strength, 0.4, away.z * strength);
			boat.needsSync = true;
			for (Entity rider : riders) {
				rider.push(away.x * strength * 0.65, 0.35, away.z * strength * 0.65);
				rider.needsSync = true;
			}
			level().playSound(null, boat.getX(), boat.getY(), boat.getZ(),
					SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 1.2f, 0.8f);
		}
	}

	// --- Ticking & Boss Bar --------------------------------------------------------------------------------------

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
		updateAmphibiousNavigation();

		// Phase 2 trigger at < 50% HP
		if (!isPhase2() && getHealth() <= getMaxHealth() * 0.5f) {
			entityData.set(DATA_PHASE2, true);
			if (!phase2Announced) {
				phase2Announced = true;
				playSound(GiantCatfishes.ROAR, 3.0f, 0.72f);
				playSound(SoundEvents.CONDUIT_ACTIVATE, 2.2f, 0.7f);
				level.sendParticles(CYAN_FLARE, getX(), getY() + 1.0, getZ(), 45, 1.5, 0.8, 1.5, 0.15);
				level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.8, getZ(), 50, 1.6, 0.5, 1.6, 0.3);
			}
		}

		// Amphibious riverbank surge: if chasing a target on land and stuck at a water edge, surge ashore!
		if (shoreHopCooldown > 0) {
			shoreHopCooldown--;
		}
		LivingEntity target = liveTarget();
		if (target != null && !isInWater() && onGround() && attackState() == STATE_IDLE && shoreHopCooldown <= 0) {
			double flatDistSq = distanceToSqr(target.getX(), getY(), target.getZ());
			if (flatDistSq > 9.0 && flatDistSq < 196.0) {
				shoreHopCooldown = 28;
				Vec3 dir = target.position().subtract(position()).multiply(1.0, 0.0, 1.0);
				if (dir.lengthSqr() > 1.0E-4) {
					dir = dir.normalize();
					setDeltaMovement(dir.x * 0.45, 0.28, dir.z * 0.45);
					needsSync = true;
					playSound(GiantCatfishes.FLOP, 1.4f, 0.65f);
				}
			}
		}

		// Ambient Phase 2 abyssal bubbles & cyan aura
		if (isPhase2() && tickCount % 4 == 0) {
			Vec3 lure = lanternPosition();
			level.sendParticles(DEEP_CYAN, lure.x, lure.y, lure.z, 2, 0.22, 0.22, 0.22, 0.02);
		}

		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void updateBossBar(ServerLevel level) {
		Set<ServerPlayer> near = new HashSet<>();
		if (isAlive()) {
			near.addAll(level.getPlayers(player -> player.isAlive()
					&& player.distanceToSqr(this) < BOSS_BAR_RANGE * BOSS_BAR_RANGE));
		}
		for (ServerPlayer player : List.copyOf(bossEvent.getPlayers())) {
			if (!near.contains(player)) {
				bossEvent.removePlayer(player);
			}
		}
		near.forEach(bossEvent::addPlayer);
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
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
	}

	// --- Guaranteed Boss Loot ------------------------------------------------------------------------------------

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		// Guaranteed signature Boss Trophy
		spawnAtLocation(level, new ItemStack(MatriarchBoss.MATRIARCH_LANTERN_TROPHY));
		// Generous Catfish Fillets (cooked if slain on fire)
		int fillets = 6 + random.nextInt(5);
		spawnAtLocation(level, new ItemStack(isOnFire() ? GiantCatfishes.COOKED_CATFISH_FILLET : GiantCatfishes.CATFISH_FILLET, fillets));
		// Generous Catfish Whiskers
		int whiskers = 3 + random.nextInt(4);
		spawnAtLocation(level, new ItemStack(GiantCatfishes.CATFISH_WHISKER, whiskers));
		// Fish Oil bottles
		int oil = 3 + random.nextInt(3);
		spawnAtLocation(level, new ItemStack(Fishes.FISH_OIL, oil));
		// 40% chance for Tidecaller Pearl or Angler's Lucky Band
		if (random.nextFloat() < 0.40f) {
			spawnAtLocation(level, new ItemStack(random.nextBoolean() ? Equipment.TIDECALLER_PEARL : Equipment.ANGLER_LUCKY_BAND));
		}
	}

	// --- Client Animation ----------------------------------------------------------------------------------------

	private void clientTick() {
		swimO = swim;
		tailPhaseO = tailPhase;
		mouthO = mouth;
		lureFlareO = lureFlare;
		pitchO = pitch;
		maelstromSpinO = maelstromSpin;

		byte state = attackState();
		int timer = animTimer();

		double dx = getX() - xo;
		double dy = getY() - yo;
		double dz = getZ() - zo;
		double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);

		float wantSwim = (float) Mth.clamp(speed / 0.25, 0.0, 1.0);
		if (state == STATE_JAW_LUNGE || state == STATE_MAELSTROM) {
			wantSwim = 1.0f;
		}
		swim += (wantSwim - swim) * 0.18f;
		tailPhase += (isInWater() ? 0.16f : 0.22f) + 0.42f * swim + (state == STATE_MAELSTROM ? 0.55f : 0.0f);

		float wantPitch = isInWater() && speed > 0.03
				? (float) Mth.clamp(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG, -28.0, 28.0)
				: 0.0f;
		if (state == STATE_LURE_PULSE) {
			wantPitch = 12.0f;
		}
		pitch += (wantPitch - pitch) * 0.16f;

		float wantMouth = switch (state) {
			case STATE_JAW_WINDUP -> Mth.clamp((timer + 1) / (float) JAW_WINDUP_TICKS, 0.25f, 1.0f);
			case STATE_JAW_LUNGE -> timer < 5 ? 0.95f : (timer < 9 ? 0.05f : 0.25f);
			case STATE_LURE_PULSE -> 0.55f + 0.2f * Mth.sin(timer * 0.6f);
			case STATE_LURE_RECOVER -> 0.85f * (1.0f - Mth.clamp(timer / (float) LURE_RECOVER_TICKS, 0.0f, 1.0f));
			case STATE_MAELSTROM -> 0.75f + 0.2f * Mth.sin(timer * 0.9f);
			default -> 0.12f + 0.08f * Mth.sin(tickCount * 0.1f);
		};
		mouth += (wantMouth - mouth) * (state == STATE_JAW_LUNGE ? 0.65f : 0.28f);

		float pulseBase = isPhase2() ? (0.65f + 0.25f * Mth.sin(tickCount * 0.22f)) : (0.5f + 0.15f * Mth.sin(tickCount * 0.1f));
		float wantFlare = switch (state) {
			case STATE_JAW_WINDUP -> 0.75f + 0.25f * (timer / (float) JAW_WINDUP_TICKS);
			case STATE_LURE_PULSE -> 0.85f + 0.15f * Mth.sin(timer * 1.4f);
			case STATE_MAELSTROM -> 1.0f;
			default -> pulseBase;
		};
		lureFlare += (wantFlare - lureFlare) * 0.25f;

		if (state == STATE_MAELSTROM) {
			float spinSpeed = timer < MAELSTROM_BURST_TICK ? 32.0f : 16.0f;
			maelstromSpin += spinSpeed;
		} else {
			maelstromSpin = Mth.approach(maelstromSpin, 0.0f, 22.0f);
		}

		// Client-side glowing cyan lure particles
		if (random.nextInt(state == STATE_LURE_PULSE || state == STATE_JAW_WINDUP ? 1 : 4) == 0) {
			Vec3 lure = lanternPosition();
			level().addParticle(CYAN_FLARE,
					lure.x + random.nextGaussian() * 0.18,
					lure.y + random.nextGaussian() * 0.18,
					lure.z + random.nextGaussian() * 0.18,
					0.0, 0.02, 0.0);
		}
		if (isInWater() && swim > 0.35f && random.nextInt(3) == 0) {
			Vec3 tail = position().subtract(forward().scale(2.1)).add(0.0, 0.5, 0.0);
			level().addParticle(ParticleTypes.BUBBLE,
					tail.x + random.nextGaussian() * 0.35, tail.y, tail.z + random.nextGaussian() * 0.35,
					0.0, 0.05, 0.0);
		}
	}

	public float swim(float partialTicks) {
		return Mth.lerp(partialTicks, swimO, swim);
	}

	public float tailPhase(float partialTicks) {
		return Mth.lerp(partialTicks, tailPhaseO, tailPhase);
	}

	public float mouth(float partialTicks) {
		return Mth.lerp(partialTicks, mouthO, mouth);
	}

	public float lureFlare(float partialTicks) {
		return Mth.lerp(partialTicks, lureFlareO, lureFlare);
	}

	public float pitch(float partialTicks) {
		return Mth.lerp(partialTicks, pitchO, pitch);
	}

	public float maelstromSpin(float partialTicks) {
		return Mth.lerp(partialTicks, maelstromSpinO, maelstromSpin);
	}

	// --- Sounds & Persistence ------------------------------------------------------------------------------------

	@Override
	protected SoundEvent getAmbientSound() {
		return GiantCatfishes.AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return GiantCatfishes.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return GiantCatfishes.DEATH;
	}

	@Override
	protected SoundEvent getSwimSound() {
		return GiantCatfishes.SWIM;
	}

	@Override
	protected SoundEvent getSwimSplashSound() {
		return GiantCatfishes.SPLASH;
	}

	@Override
	protected float getSoundVolume() {
		return 2.2f;
	}

	@Override
	public float getVoicePitch() {
		return 0.78f + random.nextFloat() * 0.14f;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Phase2Announced", phase2Announced);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		phase2Announced = input.getBooleanOr("Phase2Announced", false);
		if (getHealth() <= getMaxHealth() * 0.5f) {
			entityData.set(DATA_PHASE2, true);
		}
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	/**
	 * Smooth 3D swimming in water + relentless ground movement on land so players cannot cheese from the bank.
	 */
	private static final class AmphibiousMoveControl extends MoveControl<DreadCatfishMatriarch> {
		AmphibiousMoveControl(DreadCatfishMatriarch boss) {
			super(boss);
		}

		@Override
		public void tick() {
			if (!mob.isInWater()) {
				super.tick();
				return;
			}
			if (operation != Operation.MOVE_TO || mob.getNavigation().isDone()) {
				mob.setSpeed(0.0f);
				return;
			}
			operation = Operation.WAIT;
			double dx = wantedX - mob.getX();
			double dy = wantedY - mob.getY();
			double dz = wantedZ - mob.getZ();
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist < 1.0E-4) {
				mob.setSpeed(0.0f);
				return;
			}
			float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
			mob.setYRot(rotlerp(mob.getYRot(), yaw, 16.0f));
			mob.yBodyRot = mob.getYRot();
			float speed = Mth.lerp(0.16f, mob.getSpeed(), (float) (speedModifier * 0.62));
			mob.setSpeed(speed);
			mob.setDeltaMovement(mob.getDeltaMovement().add(0.0, speed * (dy / dist) * 0.14, 0.0));
		}
	}
}
