package com.jheinz.tomyen.boss.drake;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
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
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.arsenal.heavy.GlacierPikeItem;
import com.jheinz.tomyen.arsenal.techa.CryoFoamCannonItem;
import com.jheinz.tomyen.arsenal.techa.CryoFoamEntity;
import com.jheinz.tomyen.arsenal.techa.TechWeaponsA;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.dragonscale.Dragonscales;
import com.jheinz.tomyen.equipment.Equipment;
import com.jheinz.tomyen.froststeel.FroststeelWeaponItem;
import com.jheinz.tomyen.snowwarden.FrostBoulder;

/**
 * Tier 4 Overworld Dragon Miniboss: the <b>Ancient Cinder Drake</b> ({@code tomyen:ancient_cinder_drake}).
 *
 * <p>A fierce territorial quadruped wyvern/drake with charred obsidian scales, molten-orange magma fissures, pale
 * fossilized bone horns and dorsal spines, and fiery amber-veined wings.
 * <ul>
 * <li><b>Stats:</b> 400 HP, 14 armor, 6 toughness, 0.85 knockback resistance, fire &amp; lava immune.</li>
 * <li><b>Frost Weakness:</b> Takes +40% bonus damage from Froststeel/Glacial weapons, Snowballs/Powder Snow/freezing,
 * or Cryo-Foam ({@code tomyen:cryo_frozen}), venting hissing steam clouds on hit.</li>
 * <li><b>3 Readable Attacks:</b>
 *   <ol>
 *     <li><i>Molten Jaw Snap &amp; Tail Sweep:</i> Heavy front bite with wide-open jaw telegraph, or 360° knockback tail
 *         sweep when flanked or crowded.</li>
 *     <li><i>Cinder Breath Cone:</i> 20-tick neck rear-back roar telegraph, then sweeps 5 non-griefing blazing
 *         {@link CinderFireballProjectile} bolts plus a scorching flame cone.</li>
 *     <li><i>Wing-Gust Dive Slam (Phase 2, &lt;50% HP):</i> Flaps violently into a ~4-block hover pushing foes back with
 *         a scorching gust, pauses 16 ticks locking onto the player, then dives into a fiery non-griefing molten crater
 *         shockwave ({@link Level.ExplosionInteraction#NONE}).</li>
 *   </ol>
 * </li>
 * </ul>
 */
public class AncientCinderDrake extends Monster {
	// --- Synced action states ---------------------------------------------------------------------------------
	public static final byte ACTION_IDLE = 0;
	public static final byte ACTION_JAW_SNAP = 1;
	public static final byte ACTION_TAIL_SWEEP = 2;
	public static final byte ACTION_BREATH_CHARGE = 3;
	public static final byte ACTION_BREATH_FIRE = 4;
	public static final byte ACTION_DIVE_HOVER = 5;
	public static final byte ACTION_DIVE_SLAM = 6;

	// --- Action timings (ticks) -------------------------------------------------------------------------------
	public static final int JAW_SNAP_TICKS = 22;
	public static final int JAW_SNAP_HIT_TICK = 12;
	public static final int TAIL_SWEEP_TICKS = 24;
	public static final int TAIL_SWEEP_HIT_TICK = 12;
	public static final int BREATH_CHARGE_TICKS = 20;
	public static final int BREATH_FIRE_TICKS = 25;
	public static final int DIVE_ASCENT_TICKS = 14;
	public static final int DIVE_PAUSE_TICKS = 16;
	public static final int DIVE_HOVER_TICKS = DIVE_ASCENT_TICKS + DIVE_PAUSE_TICKS;
	public static final int DIVE_SLAM_MAX_TICKS = 26;

	// --- Combat & spawning constants --------------------------------------------------------------------------
	public static final double TAIL_SWEEP_RADIUS = 5.4;
	public static final double WING_GUST_RADIUS = 7.0;
	public static final double DIVE_CRATER_RADIUS = 6.5;
	public static final double BREATH_CONE_RANGE = 9.5;
	public static final float FROST_WEAKNESS_MULTIPLIER = 1.4f;
	private static final double BOSS_BAR_RANGE = 48.0;
	static final double LONER_RADIUS = 160.0;
	static final int NATURAL_SPAWN_CHANCE = 14;

	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(
			AncientCinderDrake.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER = SynchedEntityData.defineId(
			AncientCinderDrake.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(
			AncientCinderDrake.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			java.util.UUID.randomUUID(),
			Component.translatable("entity.tomyen.ancient_cinder_drake"),
			BossEvent.BossBarColor.YELLOW,
			BossEvent.BossBarOverlay.NOTCHED_20);

	// Server state
	private boolean engaged;
	private boolean announcedPhase2;

	// Client animation smoothing
	private byte clientLastAction = ACTION_IDLE;
	private float clientAnimTicks;
	private float clientPrevAnimTicks;
	private float clientHoverBlend;
	private float clientPrevHoverBlend;

	public AncientCinderDrake(EntityType<? extends AncientCinderDrake> type, Level level) {
		super(type, level);
		xpReward = 320;
		setPathfindingMalus(PathType.LAVA, 0.0f);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 400.0)
				.add(Attributes.ARMOR, 14.0)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.ATTACK_DAMAGE, 16.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.6)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.25);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_ENRAGED, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new CinderDrakeAttackGoal(this));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.75));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Spawning ---------------------------------------------------------------------------------------------

	/**
	 * Rare territorial loner spawns under the open sky in badlands, deserts, and rocky peaks: never within
	 * {@value #LONER_RADIUS} blocks of another Ancient Cinder Drake, and only 1 in {@value #NATURAL_SPAWN_CHANCE}
	 * eligible rolls succeeds. Effigy summons, commands, and spawn eggs always bypass the loner rarity roll.
	 */
	public static boolean checkDrakeSpawnRules(EntityType<AncientCinderDrake> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		if (random.nextInt(NATURAL_SPAWN_CHANCE) != 0 || !level.canSeeSky(pos)) {
			return false;
		}
		BlockState ground = level.getBlockState(pos.below());
		boolean naturalDryGround = ground.is(BlockTags.TERRACOTTA)
				|| ground.is(BlockTags.SAND)
				|| ground.is(BlockTags.BASE_STONE_OVERWORLD)
				|| ground.is(BlockTags.DIRT)
				|| ground.is(BlockTags.SNOW)
				|| ground.is(Blocks.SANDSTONE)
				|| ground.is(Blocks.RED_SANDSTONE)
				|| ground.is(Blocks.GRAVEL)
				|| ground.is(Blocks.CALCITE);
		return naturalDryGround
				&& level.getEntitiesOfClass(AncientCinderDrake.class, new AABB(pos).inflate(LONER_RADIUS)).isEmpty();
	}

	@Override
	public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
		return true;
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
		if (reason != EntitySpawnReason.NATURAL) {
			engaged = true;
		}
		return super.finalizeSpawn(level, difficulty, reason, groupData);
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return !engaged && super.removeWhenFarAway(distanceSq);
	}

	// --- Synced State & Persistence ---------------------------------------------------------------------------

	public byte getAction() {
		return entityData.get(DATA_ACTION);
	}

	public int getAnimTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isEnraged() {
		return entityData.get(DATA_ENRAGED);
	}

	void setAction(byte action, int timer) {
		entityData.set(DATA_ACTION, action);
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	void setAnimTimer(int timer) {
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Engaged", engaged);
		output.putBoolean("AnnouncedPhase2", announcedPhase2);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		engaged = input.getBooleanOr("Engaged", false);
		announcedPhase2 = input.getBooleanOr("AnnouncedPhase2", false);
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

		if (getTarget() instanceof Player) {
			engaged = true;
		}

		// Phase 2 transition at < 50% HP
		boolean belowHalf = getHealth() <= getMaxHealth() * 0.5f;
		if (belowHalf && !isEnraged()) {
			entityData.set(DATA_ENRAGED, true);
			if (!announcedPhase2) {
				announcedPhase2 = true;
				triggerPhase2Roar(level);
			}
		}

		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void triggerPhase2Roar(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.6f, 0.72f);
		level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.5, getZ(), 32, 1.4, 0.9, 1.4, 0.2);
		level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.4, getZ(), 48, 1.6, 1.0, 1.6, 0.14);
	}

	private void updateBossBar(ServerLevel level) {
		boolean active = isAlive() && (getTarget() != null || getAction() != ACTION_IDLE || engaged);
		Set<ServerPlayer> near = new HashSet<>();
		if (active) {
			near.addAll(level.getPlayers(p -> p.isAlive() && p.distanceToSqr(this) < BOSS_BAR_RANGE * BOSS_BAR_RANGE));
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
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bossEvent.removeAllPlayers();
		setNoGravity(false);
	}

	// --- Damage, Immunities & Frost Weakness ------------------------------------------------------------------

	@Override
	public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource source) {
		// Winged drake absorbs dive impacts and cliff drops cleanly.
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.IS_FIRE)) {
			return false;
		}

		// Snowballs normally deal 0 damage; give them a small frost hit against the blazing Cinder Drake!
		boolean snowballHit = source.getDirectEntity() instanceof Snowball;
		if (snowballHit && damage <= 0.0f) {
			damage = 3.0f;
		}

		boolean frostWeakness = isFrostAttack(source) || isFreezing() || getTicksFrozen() > 0
				|| hasEffect(TechWeaponsA.CRYO_FROZEN);
		if (frostWeakness) {
			damage *= FROST_WEAKNESS_MULTIPLIER;
		}

		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof Player) {
			engaged = true;
		}
		if (hurt && frostWeakness) {
			// Vent hissing steam clouds when struck by frost/ice/cryo!
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.65), getZ(), 14, 0.9, 0.7, 0.9, 0.06);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(0.75), getZ(), 6, 0.7, 0.5, 0.7, 0.04);
			level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(0.6), getZ(), 8, 0.8, 0.6, 0.8, 0.03);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.3f,
					1.15f + random.nextFloat() * 0.2f);
		}
		return hurt;
	}

	private boolean isFrostAttack(DamageSource source) {
		if (source.is(DamageTypeTags.IS_FREEZING)) {
			return true;
		}
		Entity direct = source.getDirectEntity();
		if (direct instanceof Snowball || direct instanceof CryoFoamEntity || direct instanceof FrostBoulder) {
			return true;
		}
		ItemStack weapon = source.getWeaponItem();
		if (weapon == null || weapon.isEmpty()) {
			if (source.getEntity() instanceof LivingEntity attacker) {
				weapon = attacker.getMainHandItem();
			}
		}
		if (weapon != null && !weapon.isEmpty()) {
			if (weapon.getItem() instanceof FroststeelWeaponItem
					|| weapon.getItem() instanceof GlacierPikeItem
					|| weapon.getItem() instanceof CryoFoamCannonItem) {
				return true;
			}
			Identifier id = BuiltInRegistries.ITEM.getKey(weapon.getItem());
			String path = id.getPath();
			if (path.contains("froststeel") || path.contains("glacial") || path.contains("glacier") || path.contains("cryo")) {
				return true;
			}
		}
		return false;
	}

	/** Valid combat target check. */
	boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	// --- Guaranteed Tier 4 Boss Loot --------------------------------------------------------------------------

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean causedByPlayer) {
		super.dropCustomDeathLoot(level, source, causedByPlayer);

		// Guaranteed 4-8 Ancient Dragon Scales (direct combat path to Dragonscale gear!)
		int scaleCount = 4 + random.nextInt(5);
		spawnAtLocation(level, new ItemStack(Dragonscales.ANCIENT_DRAGON_SCALE, scaleCount));

		// Guaranteed 2-4 Fossilized Dragon Bone blocks
		int boneCount = 2 + random.nextInt(3);
		spawnAtLocation(level, new ItemStack(Dragonscales.FOSSILIZED_DRAGON_BONE.asItem(), boneCount));

		// Guaranteed Epic Cinder Drake Horned Trophy
		spawnAtLocation(level, new ItemStack(CinderDrakeBoss.CINDER_DRAKE_SKULL_TROPHY, 1));

		// 25% bonus chance at Forgeheart Pendant
		if (random.nextFloat() < 0.25f) {
			spawnAtLocation(level, new ItemStack(Equipment.FORGEHEART_PENDANT, 1));
		}

		// Guaranteed 1 Encrypted Data Drive
		spawnAtLocation(level, new ItemStack(DataCenters.ENCRYPTED_DATA_DRIVE, 1));
	}

	// --- Attack Implementations (driven by CinderDrakeAttackGoal) ---------------------------------------------

	/** World-space position of the drake's blazing maw for breath/fireball origins. */
	Vec3 mouthPosition() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		return position().add(fwdX * 2.05, 1.85, fwdZ * 2.05);
	}

	/** Attack 1A: Heavy close-range molten jaw snap with fiery spark burst. */
	void performJawSnap(ServerLevel level, @Nullable LivingEntity target) {
		Vec3 maw = mouthPosition();
		level.playSound(null, maw.x, maw.y, maw.z, SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.8f, 0.78f);
		level.playSound(null, maw.x, maw.y, maw.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2f, 0.75f);
		level.sendParticles(ParticleTypes.FLAME, maw.x, maw.y, maw.z, 22, 0.55, 0.35, 0.55, 0.08);
		level.sendParticles(ParticleTypes.LAVA, maw.x, maw.y, maw.z, 10, 0.45, 0.3, 0.45, 0.1);

		float biteDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(maw, maw).inflate(2.3, 1.8, 2.3),
				e -> e != this && !(e instanceof AncientCinderDrake) && isValidTarget(e))) {
			if (victim.hurtServer(level, src, biteDamage)) {
				victim.igniteForSeconds(3);
				Vec3 push = victim.position().subtract(position());
				push = new Vec3(push.x, 0.0, push.z);
				push = push.lengthSqr() < 1.0E-4 ? getLookAngle() : push.normalize();
				victim.knockback(1.15, -push.x, -push.z, src, biteDamage);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.25, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/** Attack 1B: Wide 360-degree armored tail sweep knocking back flanking or surrounding foes. */
	void performTailSweep(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 1.8f, 0.65f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0f, 0.55f);

		int ringCount = 36;
		for (int i = 0; i < ringCount; i++) {
			float angle = i * Mth.TWO_PI / ringCount;
			double rx = getX() + Mth.cos(angle) * 3.6;
			double rz = getZ() + Mth.sin(angle) * 3.6;
			level.sendParticles(ParticleTypes.FLAME, rx, getY() + 0.7, rz, 1, 0.1, 0.1, 0.1, 0.05);
			if (i % 3 == 0) {
				level.sendParticles(ParticleTypes.LAVA, rx, getY() + 0.8, rz, 1, 0.1, 0.1, 0.1, 0.06);
			}
		}

		float sweepDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.85f;
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(TAIL_SWEEP_RADIUS, 1.8, TAIL_SWEEP_RADIUS),
				e -> e != this && !(e instanceof AncientCinderDrake) && isValidTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(getX(), victim.getY(), getZ()));
			if (dist > TAIL_SWEEP_RADIUS) {
				continue;
			}
			if (victim.hurtServer(level, src, sweepDamage)) {
				victim.igniteForSeconds(2);
				Vec3 away = victim.position().subtract(position());
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.85, -away.x, -away.z, src, sweepDamage);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.42, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/** Telegraph particles during the 20-tick Cinder Breath neck rear-back charge. */
	void spawnBreathChargeParticles(ServerLevel level) {
		Vec3 maw = mouthPosition().add(0.0, 0.55, 0.0);
		for (int i = 0; i < 4; i++) {
			Vec3 from = maw.add(random.nextGaussian() * 1.1, random.nextGaussian() * 0.8, random.nextGaussian() * 1.1);
			Vec3 toward = maw.subtract(from).scale(0.18);
			level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 0, toward.x, toward.y, toward.z, 1.0);
		}
		if (random.nextInt(2) == 0) {
			level.sendParticles(ParticleTypes.LAVA, maw.x, maw.y, maw.z, 2, 0.25, 0.2, 0.25, 0.04);
		}
	}

	/**
	 * Attack 2: Fires one swept Cinder Fireball bolt + dense non-griefing flame cone.
	 * Called 5 times across the 25-tick breath sweep (sweepIndex 0..4).
	 */
	void fireBreathBolt(ServerLevel level, @Nullable LivingEntity target, int sweepIndex) {
		Vec3 maw = mouthPosition();
		Vec3 aimDir;
		if (target != null && target.isAlive()) {
			aimDir = target.getEyePosition().add(0.0, -0.35, 0.0).subtract(maw);
			if (aimDir.lengthSqr() < 1.0E-4) {
				aimDir = getLookAngle();
			} else {
				aimDir = aimDir.normalize();
			}
		} else {
			aimDir = Vec3.directionFromRotation(0.0f, yBodyRot);
		}

		// Sweep fan angle from -18 deg to +18 deg across the 5 bolts
		float fanAngle = (sweepIndex - 2) * (9.0f * Mth.DEG_TO_RAD);
		Vec3 sweptDir = aimDir.yRot(fanAngle).normalize();

		CinderFireballProjectile bolt = new CinderFireballProjectile(level, this, maw);
		bolt.shoot(sweptDir.x, sweptDir.y, sweptDir.z, 1.45f, 1.5f);
		level.addFreshEntity(bolt);

		level.playSound(null, maw.x, maw.y, maw.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 1.5f,
				0.85f + sweepIndex * 0.05f);

		// Non-griefing blazing flame cone particles along the sweep ray
		for (int step = 1; step <= 14; step++) {
			double d = step * 0.65;
			Vec3 p = maw.add(sweptDir.scale(d));
			double spread = 0.12 + step * 0.06;
			level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 3, spread, spread * 0.7, spread, 0.03);
			if (step % 3 == 0) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y + 0.15, p.z, 1, spread, 0.1, spread, 0.01);
			}
		}

		// Direct close-cone scorch damage to entities caught in the breath jet (strictly non-griefing)
		DamageSource fireSrc = damageSources().inFire();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(maw, maw).inflate(BREATH_CONE_RANGE),
				e -> e != this && !(e instanceof AncientCinderDrake) && isValidTarget(e))) {
			Vec3 toVictim = victim.getEyePosition().subtract(maw);
			double dist = toVictim.length();
			if (dist > BREATH_CONE_RANGE || dist < 0.1) {
				continue;
			}
			double alignment = toVictim.normalize().dot(sweptDir);
			if (alignment > 0.80) {
				if (victim.hurtServer(level, fireSrc, 6.0f)) {
					victim.igniteForSeconds(4);
				}
			}
		}
	}

	/** Attack 3A: Scorching wing-gust blast on takeoff pushing nearby foes away. */
	void performWingGust(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 2.5f, 0.72f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 1.8f, 0.65f);

		int count = 32;
		for (int i = 0; i < count; i++) {
			float angle = i * Mth.TWO_PI / count;
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.8, getZ(), 0, Mth.cos(angle), 0.08, Mth.sin(angle), 0.55);
			level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.8, getZ(), 0, Mth.cos(angle), 0.12, Mth.sin(angle), 0.45);
		}

		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(WING_GUST_RADIUS, 3.0, WING_GUST_RADIUS),
				e -> e != this && !(e instanceof AncientCinderDrake) && isValidTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(getX(), victim.getY(), getZ()));
			if (dist > WING_GUST_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.4, 1.0 - dist / (WING_GUST_RADIUS + 1.0));
			victim.hurtServer(level, src, 5.0f * falloff);
			Vec3 away = victim.position().subtract(position());
			away = new Vec3(away.x, 0.0, away.z);
			away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
			victim.knockback(1.9 * falloff, -away.x, -away.z, src, 5.0f);
			victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.35 * falloff, 0.0));
			victim.needsSync = true;
		}
	}

	/** Telegraph ring under the locked target position during the 16-tick hover pause before Dive Slam. */
	void spawnDiveTargetRing(ServerLevel level, Vec3 targetPos) {
		int pts = 18;
		for (int i = 0; i < pts; i++) {
			float angle = i * Mth.TWO_PI / pts + tickCount * 0.15f;
			double rx = targetPos.x + Mth.cos(angle) * 2.8;
			double rz = targetPos.z + Mth.sin(angle) * 2.8;
			level.sendParticles(ParticleTypes.FLAME, rx, targetPos.y + 0.15, rz, 1, 0.04, 0.02, 0.04, 0.01);
		}
		level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.6, getZ(), 3, 1.2, 0.3, 1.2, 0.05);
	}

	/**
	 * Attack 3B: Fiery molten crater shockwave on Dive Slam landing.
	 * Uses {@link Level.ExplosionInteraction#NONE} so it NEVER breaks blocks or sets player builds on fire!
	 */
	void performDiveCraterSlam(ServerLevel level) {
		Vec3 at = position();
		level.explode(this, at.x, at.y + 0.5, at.z, 3.2f, false, Level.ExplosionInteraction.NONE);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.4f, 0.62f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0f, 0.78f);

		BlockState ground = level.getBlockState(blockPosition().below());
		if (ground.isAir()) {
			ground = Blocks.MAGMA_BLOCK.defaultBlockState();
		}

		// Dramatic molten crater shockwave ring (blocks + embers + lava + magma smoke)
		int ring = 44;
		for (int i = 0; i < ring; i++) {
			float angle = i * Mth.TWO_PI / ring;
			double cx = Mth.cos(angle);
			double cz = Mth.sin(angle);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, 0, cx, 0.35, cz, 0.75);
			level.sendParticles(ParticleTypes.FLAME, at.x + cx * 1.4, at.y + 0.35, at.z + cz * 1.4, 0, cx, 0.12, cz, 0.55);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.LAVA, at.x + cx * 1.2, at.y + 0.4, at.z + cz * 1.2, 2, 0.25, 0.25, 0.25, 0.18);
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 2, 0.8, 0.2, 0.8, 0.0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.6, at.z, 18, 2.2, 0.4, 2.2, 0.05);

		float craterDamage = 18.0f;
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(DIVE_CRATER_RADIUS, 3.0, DIVE_CRATER_RADIUS),
				e -> e != this && !(e instanceof AncientCinderDrake) && isValidTarget(e))) {
			double dist = Math.sqrt(victim.distanceToSqr(at.x, victim.getY(), at.z));
			if (dist > DIVE_CRATER_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.42, 1.0 - dist / (DIVE_CRATER_RADIUS + 1.0));
			if (victim.hurtServer(level, src, craterDamage * falloff)) {
				victim.igniteForSeconds(4);
				Vec3 away = victim.position().subtract(at);
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(2.0 * falloff, -away.x, -away.z, src, craterDamage * falloff);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.55 * falloff, 0.0));
				victim.needsSync = true;
			}
		}
	}

	// --- Client Animation & Ambient Embers --------------------------------------------------------------------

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

		clientPrevHoverBlend = clientHoverBlend;
		boolean airborne = (action == ACTION_DIVE_HOVER || action == ACTION_DIVE_SLAM);
		clientHoverBlend = Mth.approach(clientHoverBlend, airborne ? 1.0f : 0.0f, 0.14f);

		// Ambient molten embers drifting off the Cinder Drake
		int rate = isEnraged() ? 1 : 2;
		if (random.nextInt(rate) == 0) {
			level().addParticle(ParticleTypes.FLAME,
					getRandomX(0.9), getY() + 0.5 + random.nextDouble() * 1.4, getRandomZ(0.9),
					0.0, 0.03, 0.0);
		}
		if (random.nextInt(isEnraged() ? 2 : 5) == 0) {
			level().addParticle(ParticleTypes.LAVA,
					getRandomX(0.7), getY() + 0.9 + random.nextDouble() * 0.9, getRandomZ(0.7),
					0.0, 0.04, 0.0);
		}
		if (action == ACTION_BREATH_CHARGE || action == ACTION_BREATH_FIRE) {
			Vec3 maw = mouthPosition();
			level().addParticle(ParticleTypes.FLAME, maw.x, maw.y, maw.z,
					(random.nextDouble() - 0.5) * 0.15, 0.05, (random.nextDouble() - 0.5) * 0.15);
		}
	}

	public float getSmoothAnimTicks(float partialTicks) {
		return Mth.lerp(partialTicks, clientPrevAnimTicks, clientAnimTicks);
	}

	public float getHoverBlend(float partialTicks) {
		return Mth.lerp(partialTicks, clientPrevHoverBlend, clientHoverBlend);
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 45;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENDER_DRAGON_GROWL;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 180;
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
		playSound(SoundEvents.RAVAGER_STEP, 1.15f, 0.72f);
	}

	@Override
	protected float getSoundVolume() {
		return 1.6f;
	}

	@Override
	public float getVoicePitch() {
		return 0.82f + (random.nextFloat() - random.nextFloat()) * 0.1f;
	}
}
