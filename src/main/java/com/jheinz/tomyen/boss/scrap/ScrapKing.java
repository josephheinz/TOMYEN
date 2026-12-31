package com.jheinz.tomyen.boss.scrap;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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

/**
 * Tier 1 Early-Game Boss: <b>The Scrap King</b> ({@code tomyen:scrap_king}).
 *
 * <p>A hulking ~2.6-block-tall junkyard automaton monarch patched together from oxidized copper and rusted iron plates,
 * wearing a jagged gear-and-wrench crown and wielding a giant riveted scrap mallet. Balanced for early-game iron and
 * bloom-steel players (~140 HP, slow readable telegraphs, yellow 6-notch boss bar):
 * <ul>
 * <li><b>Mallet Smash</b>: 16-tick overhead windup + furnace flare, slams down for heavy melee + 3.5-block knockback
 * dust shockwave.</li>
 * <li><b>Furnace Cinder Lob</b>: 18-tick chest furnace flare, spits 3 arcing fiery scrap-slag bolts
 * ({@link ScrapCinderProjectile}, non-griefing).</li>
 * <li><b>Scrap Spin (Phase 2 &lt;50% HP)</b>: 18-tick whirring windup, 24-tick 360° spinning mallet sweep, followed by
 * a 36-tick dizzy overheat punish window.</li>
 * </ul>
 */
public class ScrapKing extends Monster {
	public static final byte STATE_IDLE = 0;
	public static final byte STATE_MALLET_SMASH = 1;
	public static final byte STATE_CINDER_LOB = 2;
	public static final byte STATE_SCRAP_SPIN_WINDUP = 3;
	public static final byte STATE_SCRAP_SPIN = 4;
	public static final byte STATE_DIZZY = 5;

	public static final int SMASH_WINDUP_TICKS = 16;
	public static final int SMASH_TOTAL_TICKS = 28;
	public static final int CINDER_WINDUP_TICKS = 18;
	public static final int CINDER_TOTAL_TICKS = 28;
	public static final int SPIN_WINDUP_TICKS = 18;
	public static final int SPIN_ACTIVE_TICKS = 24;
	public static final int DIZZY_TICKS = 36;

	public static final double SMASH_SHOCKWAVE_RADIUS = 3.5;
	public static final double SPIN_RADIUS = 3.4;
	private static final double BOSS_BAR_RANGE = 36.0;

	private static final EntityDataAccessor<Byte> DATA_ATTACK_STATE =
			SynchedEntityData.defineId(ScrapKing.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(ScrapKing.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASE_TWO =
			SynchedEntityData.defineId(ScrapKing.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.tomyen.scrap_king"),
			BossEvent.BossBarColor.YELLOW,
			BossEvent.BossBarOverlay.NOTCHED_6);

	private boolean phaseTwoAnnounced;

	// Client-side animation smoothing
	private byte lastClientState = STATE_IDLE;
	private int clientAnimTimer;
	private float furnaceFlare;
	private float furnaceFlareO;

	public ScrapKing(EntityType<? extends ScrapKing> type, Level level) {
		super(type, level);
		xpReward = 90;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 140.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.ARMOR_TOUGHNESS, 1.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
				.add(Attributes.MOVEMENT_SPEED, 0.23)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.2)
				.add(Attributes.FOLLOW_RANGE, 32.0)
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
		goalSelector.addGoal(1, new ScrapKingAttackGoal(this));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	// --- Synced State ------------------------------------------------------------------------------------------

	public byte getAttackState() {
		return entityData.get(DATA_ATTACK_STATE);
	}

	public int getAnimTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isPhaseTwo() {
		return entityData.get(DATA_PHASE_TWO);
	}

	void setAttackState(byte state) {
		entityData.set(DATA_ATTACK_STATE, state);
		entityData.set(DATA_ANIM_TIMER, 0);
	}

	void setAnimTimer(int ticks) {
		entityData.set(DATA_ANIM_TIMER, ticks);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("PhaseTwo", isPhaseTwo());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		boolean p2 = input.getBooleanOr("PhaseTwo", false);
		entityData.set(DATA_PHASE_TWO, p2);
		phaseTwoAnnounced = p2;
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	// --- Ticking & Boss Bar ------------------------------------------------------------------------------------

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
		if (!phaseTwoAnnounced && getHealth() <= getMaxHealth() * 0.5f && isAlive()) {
			triggerPhaseTwo(level);
		}
		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void triggerPhaseTwo(ServerLevel level) {
		phaseTwoAnnounced = true;
		entityData.set(DATA_PHASE_TWO, true);
		playSound(SoundEvents.ANVIL_USE, 1.8f, 0.7f);
		playSound(SoundEvents.BLAZE_AMBIENT, 1.5f, 0.75f);
		Vec3 chest = furnaceOrigin();
		level.sendParticles(ParticleTypes.FLAME, chest.x, chest.y, chest.z, 24, 0.45, 0.45, 0.45, 0.12);
		level.sendParticles(ParticleTypes.LAVA, chest.x, chest.y, chest.z, 10, 0.35, 0.35, 0.35, 0.1);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 2.4, getZ(), 12, 0.4, 0.3, 0.4, 0.05);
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
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			playSound(SoundEvents.ANVIL_PLACE, 0.45f, 1.25f + random.nextFloat() * 0.25f);
			if (random.nextInt(2) == 0) {
				level.sendParticles(ParticleTypes.CRIT, getX(), getY(0.55), getZ(), 5, 0.45, 0.45, 0.45, 0.12);
			}
		}
		return hurt;
	}

	boolean validTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	// --- World Anchor Points -----------------------------------------------------------------------------------

	/** World position of the glowing chest furnace grate. */
	Vec3 furnaceOrigin() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		return position().add(-Mth.sin(yaw) * 0.55, 1.35, Mth.cos(yaw) * 0.55);
	}

	/** World position of the back exhaust chimney tip. */
	Vec3 exhaustOrigin() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		// Slightly behind (+local Z) and to the left (+local X)
		return position().add(Mth.sin(yaw) * 0.45 + Mth.cos(yaw) * 0.25, 2.35, -Mth.cos(yaw) * 0.45 + Mth.sin(yaw) * 0.25);
	}

	/** Ground impact point ahead of the boss for Mallet Smash. */
	Vec3 smashImpactPoint() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		return position().add(-Mth.sin(yaw) * 1.55, 0.1, Mth.cos(yaw) * 1.55);
	}

	// --- Boss Attacks ------------------------------------------------------------------------------------------

	/** Attack 1: Mallet Smash impact — heavy clang + 3.5-block knockback dust shockwave. */
	void performMalletSmash(ServerLevel level) {
		Vec3 at = smashImpactPoint();
		playSound(SoundEvents.ANVIL_LAND, 1.8f, 0.72f + random.nextFloat() * 0.12f);
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.5f, 0.75f);

		BlockState ground = level.getBlockState(BlockPos.containing(at).below());
		if (ground.isAir()) {
			ground = Blocks.COBBLESTONE.defaultBlockState();
		}
		int ring = 28;
		for (int i = 0; i < ring; i++) {
			float angle = i * Mth.TWO_PI / ring;
			double dx = Mth.cos(angle);
			double dz = Mth.sin(angle);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.12, at.z, 0, dx, 0.25, dz, 0.55);
			level.sendParticles(ParticleTypes.POOF, at.x + dx * 0.6, at.y + 0.15, at.z + dz * 0.6, 0, dx, 0.08, dz, 0.28);
			if (i % 3 == 0) {
				level.sendParticles(ParticleTypes.FLAME, at.x + dx * 0.4, at.y + 0.2, at.z + dz * 0.4, 0, dx, 0.18, dz, 0.22);
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.25, at.z, 1, 0.0, 0.0, 0.0, 0.0);

		float baseDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) + 1.5f;
		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(at, at).inflate(SMASH_SHOCKWAVE_RADIUS, 2.2, SMASH_SHOCKWAVE_RADIUS),
				e -> !(e instanceof ScrapKing) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double dist = Math.sqrt(victim.distanceToSqr(at.x, victim.getY(), at.z));
			if (dist > SMASH_SHOCKWAVE_RADIUS) {
				continue;
			}
			float falloff = (float) Mth.clamp(1.0 - dist / (SMASH_SHOCKWAVE_RADIUS + 1.5), 0.45, 1.0);
			float dmg = baseDamage * falloff;
			if (victim.hurtServer(level, source, dmg)) {
				Vec3 away = victim.position().subtract(at);
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.35 * falloff, -away.x, -away.z, source, dmg);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.38 * falloff, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/** Attack 2: Furnace Cinder Lob — spits 3 arcing fiery scrap-slag bolts in a readable fan. */
	void performCinderLob(ServerLevel level, @Nullable LivingEntity target) {
		Vec3 origin = furnaceOrigin();
		playSound(SoundEvents.BLAZE_SHOOT, 1.5f, 0.78f + random.nextFloat() * 0.12f);
		playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.3f, 0.7f);
		level.sendParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 18, 0.25, 0.25, 0.25, 0.12);
		level.sendParticles(ParticleTypes.LAVA, origin.x, origin.y, origin.z, 6, 0.2, 0.2, 0.2, 0.08);

		Vec3 aim;
		double horizDist;
		if (validTarget(target)) {
			Vec3 diff = target.position().add(0.0, target.getBbHeight() * 0.4, 0.0).subtract(origin);
			horizDist = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
			aim = diff;
		} else {
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			aim = new Vec3(-Mth.sin(yaw) * 10.0, 0.5, Mth.cos(yaw) * 10.0);
			horizDist = 10.0;
		}

		float[] spreadDegs = {-14.0f, 0.0f, 14.0f};
		for (float deg : spreadDegs) {
			ScrapCinderProjectile bolt = new ScrapCinderProjectile(level, this);
			bolt.setPos(origin.x, origin.y, origin.z);
			Vec3 rotated = aim.yRot(deg * Mth.DEG_TO_RAD);
			double arcLift = Math.max(1.6, horizDist * 0.26);
			bolt.shoot(rotated.x, rotated.y + arcLift, rotated.z, 1.05f, 2.5f);
			level.addFreshEntity(bolt);
		}
	}

	/** Attack 3 (Phase 2): Scrap Spin sweep — damages & knocks back everything within 3.4 blocks during spin. */
	void performSpinSweep(ServerLevel level) {
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.65f + random.nextFloat() * 0.15f);
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0f, 1.05f);
		for (int i = 0; i < 14; i++) {
			float angle = i * Mth.TWO_PI / 14.0f + tickCount * 0.4f;
			double px = getX() + Mth.cos(angle) * 2.1;
			double pz = getZ() + Mth.sin(angle) * 2.1;
			level.sendParticles(ParticleTypes.FLAME, px, getY() + 1.1, pz, 1, 0.08, 0.08, 0.08, 0.04);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.CRIT, px, getY() + 1.1, pz, 1, 0.1, 0.1, 0.1, 0.08);
			}
		}

		float dmg = 7.0f;
		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(SPIN_RADIUS, 0.8, SPIN_RADIUS),
				e -> !(e instanceof ScrapKing) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			if (distanceToSqr(victim) > SPIN_RADIUS * SPIN_RADIUS) {
				continue;
			}
			if (victim.hurtServer(level, source, dmg)) {
				Vec3 away = victim.position().subtract(position());
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.1, -away.x, -away.z, source, dmg);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.25, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/** Telegraph embers flaring out of the chest furnace grate during windups. */
	void furnaceTelegraphParticles(ServerLevel level) {
		Vec3 chest = furnaceOrigin();
		level.sendParticles(ParticleTypes.FLAME, chest.x, chest.y, chest.z, 3, 0.22, 0.22, 0.22, 0.05);
		if (random.nextInt(3) == 0) {
			level.sendParticles(ParticleTypes.LAVA, chest.x, chest.y, chest.z, 1, 0.15, 0.15, 0.15, 0.04);
		}
	}

	/** Overheat steam puffs from the exhaust stack during the dizzy punish window. */
	void dizzySteamParticles(ServerLevel level) {
		Vec3 exhaust = exhaustOrigin();
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, exhaust.x, exhaust.y, exhaust.z, 2, 0.12, 0.12, 0.12, 0.05);
		level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.55, getZ(), 1, 0.3, 0.1, 0.3, 0.02);
	}

	// --- Client Animation & Ambient Particles ------------------------------------------------------------------

	private void clientTick() {
		byte state = getAttackState();
		if (state != lastClientState) {
			lastClientState = state;
			clientAnimTimer = 0;
		} else {
			clientAnimTimer++;
		}
		furnaceFlareO = furnaceFlare;
		boolean flaring = (state == STATE_MALLET_SMASH && clientAnimTimer <= SMASH_WINDUP_TICKS)
				|| (state == STATE_CINDER_LOB && clientAnimTimer <= CINDER_WINDUP_TICKS)
				|| state == STATE_SCRAP_SPIN_WINDUP
				|| state == STATE_SCRAP_SPIN;
		float targetFlare = flaring ? 1.0f : (isPhaseTwo() ? 0.45f : 0.0f);
		furnaceFlare = Mth.approach(furnaceFlare, targetFlare, 0.14f);

		// Ambient exhaust smoke & furnace embers
		if (random.nextInt(isPhaseTwo() ? 3 : 6) == 0) {
			Vec3 ex = exhaustOrigin();
			level().addParticle(ParticleTypes.SMOKE, ex.x, ex.y, ex.z, 0.0, 0.05, 0.0);
		}
		if (random.nextInt(flaring ? 2 : 8) == 0) {
			Vec3 f = furnaceOrigin();
			level().addParticle(ParticleTypes.FLAME,
					f.x + (random.nextDouble() - 0.5) * 0.35,
					f.y + (random.nextDouble() - 0.5) * 0.25,
					f.z + (random.nextDouble() - 0.5) * 0.35,
					0.0, 0.02, 0.0);
		}
		if (state == STATE_DIZZY && tickCount % 4 == 0) {
			double a = tickCount * 0.45;
			level().addParticle(ParticleTypes.CRIT, getX() + Math.cos(a) * 0.55, getY() + 2.65, getZ() + Math.sin(a) * 0.55,
					0.0, 0.02, 0.0);
		}
	}

	public float getInterpolatedAnimTicks(float partialTicks) {
		return clientAnimTimer + partialTicks;
	}

	public float getFurnaceFlare(float partialTicks) {
		return Mth.lerp(partialTicks, furnaceFlareO, furnaceFlare);
	}

	// --- Metallic Sounds ---------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 35;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.FURNACE_FIRE_CRACKLE;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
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
		playSound(SoundEvents.IRON_GOLEM_STEP, 1.2f, 0.78f + random.nextFloat() * 0.14f);
		playSound(SoundEvents.COPPER_STEP, 0.55f, 0.68f + random.nextFloat() * 0.12f);
	}

	@Override
	protected float getSoundVolume() {
		return 1.35f;
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide()) {
			playSound(SoundEvents.ANVIL_DESTROY, 1.6f, 0.75f);
		}
		super.die(source);
	}
}
