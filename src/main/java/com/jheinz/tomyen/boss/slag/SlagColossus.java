package com.jheinz.tomyen.boss.slag;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.PotionTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.drill.DrillItem;
import com.jheinz.tomyen.drill.Drills;

/**
 * The Slag Colossus ({@code tomyen:slag_colossus}) — Tier 1.5 Cave/Shale Boss.
 *
 * <p>A massive, hunched 2.5-block-tall oil-shale and volcanic slag golem crowned in glossy black crude oil,
 * crisscrossed with glowing molten-orange magma veins. Fire and lava immune, heavy knockback resistance (0.75),
 * and vulnerable (+35% bonus damage with hissing steam) to pickaxes, drills, and water/ice attacks.
 *
 * <p>Combat kit (driven by {@link SlagColossusAttackGoal} via synced state + animTimer):
 * <ul>
 *   <li><b>Seismic Fist Slam</b>: raises both giant club fists overhead for 20 ticks as fissures flare, then slams the
 *       ground for a 5-block seismic tremor shockwave tossing stone debris and knocking players back.</li>
 *   <li><b>Crude Oil Glob Toss</b>: hurls a non-griefing burning crude-oil shale glob ({@link SlagOilGlobProjectile})
 *       that splashes Slowness II and brief burn in a 3-block puddle of dark smoke and glowing embers.</li>
 *   <li><b>Molten Overpressure (Phase 2 &lt;50% HP)</b>: hunches and glows white-hot for 24 ticks, then vents a radial
 *       ring of molten embers and enters a 5-second speed surge before cooling down.</li>
 * </ul>
 */
public class SlagColossus extends Monster {
	public static final byte STATE_IDLE = 0;
	public static final byte STATE_MELEE = 1;
	public static final byte STATE_SEISMIC_SLAM = 2;
	public static final byte STATE_OIL_TOSS = 3;
	public static final byte STATE_OVERPRESSURE = 4;

	public static final int MELEE_TICKS = 18;
	public static final int MELEE_HIT_TICK = 10;

	public static final int SLAM_WINDUP_TICKS = 20;
	public static final int SLAM_TOTAL_TICKS = 32;
	public static final double SLAM_RADIUS = 5.0;

	public static final int TOSS_RELEASE_TICK = 14;
	public static final int TOSS_TOTAL_TICKS = 24;

	public static final int OVERPRESSURE_CHARGE_TICKS = 24;
	public static final int OVERPRESSURE_TOTAL_TICKS = 34;
	public static final int OVERPRESSURE_SURGE_TICKS = 100; // 5 seconds
	public static final double OVERPRESSURE_RADIUS = 5.5;

	private static final float VULNERABILITY_BONUS = 1.35f;
	private static final double BOSS_BAR_RANGE = 32.0;
	private static final Identifier SURGE_SPEED_MODIFIER_ID = MyMod.id("slag_overpressure_surge");
	private static final DustParticleOptions CRUDE_OIL_DRIP = new DustParticleOptions(0x131118, 1.35f);

	private static final EntityDataAccessor<Byte> DATA_STATE =
			SynchedEntityData.defineId(SlagColossus.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(SlagColossus.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SURGE_TICKS =
			SynchedEntityData.defineId(SlagColossus.class, EntityDataSerializers.INT);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.tomyen.slag_colossus"),
			BossEvent.BossBarColor.RED,
			BossEvent.BossBarOverlay.NOTCHED_6);

	private boolean engaged;
	private boolean phaseTwoTriggered;
	private int waterSteamCooldown;

	public SlagColossus(EntityType<? extends SlagColossus> type, Level level) {
		super(type, level);
		this.xpReward = 120;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 190.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ARMOR_TOUGHNESS, 3.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.3)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_SURGE_TICKS, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new SlagColossusAttackGoal(this));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.75));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 14.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Synced State Accessors -------------------------------------------------------------------------------

	public byte getAttackState() {
		return entityData.get(DATA_STATE);
	}

	public void setAttackState(byte state) {
		entityData.set(DATA_STATE, state);
		entityData.set(DATA_ANIM_TIMER, 0);
	}

	public int getAnimTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	void setAnimTimer(int ticks) {
		entityData.set(DATA_ANIM_TIMER, ticks);
	}

	public int getSurgeTicks() {
		return entityData.get(DATA_SURGE_TICKS);
	}

	public boolean isSurged() {
		return getSurgeTicks() > 0;
	}

	public boolean isPhaseTwo() {
		return getHealth() <= getMaxHealth() * 0.5f;
	}

	boolean hasTriggeredPhaseTwo() {
		return phaseTwoTriggered;
	}

	void markPhaseTwoTriggered() {
		phaseTwoTriggered = true;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean isSensitiveToWater() {
		return true;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Engaged", engaged);
		output.putBoolean("PhaseTwoTriggered", phaseTwoTriggered);
		output.putInt("SurgeTicks", getSurgeTicks());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		engaged = input.getBooleanOr("Engaged", false);
		phaseTwoTriggered = input.getBooleanOr("PhaseTwoTriggered", false);
		entityData.set(DATA_SURGE_TICKS, input.getIntOr("SurgeTicks", 0));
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

	private void clientTick() {
		boolean moving = getDeltaMovement().horizontalDistanceSqr() > 1.0E-4;
		byte state = getAttackState();
		boolean surged = isSurged();

		// Drips black crude-oil & orange ember particles as it stomps and idles!
		if (random.nextInt(moving ? 2 : 5) == 0) {
			double ox = getX() + (random.nextDouble() - 0.5) * 1.4;
			double oy = getY() + 1.0 + random.nextDouble() * 1.25;
			double oz = getZ() + (random.nextDouble() - 0.5) * 1.4;
			level().addParticle(CRUDE_OIL_DRIP, ox, oy, oz, 0.0, -0.05, 0.0);
		}
		if (random.nextInt(surged ? 1 : (moving ? 3 : 6)) == 0) {
			double ox = getX() + (random.nextDouble() - 0.5) * 1.3;
			double oy = getY() + 0.5 + random.nextDouble() * 1.8;
			double oz = getZ() + (random.nextDouble() - 0.5) * 1.3;
			level().addParticle(ParticleTypes.FLAME, ox, oy, oz, 0.0, 0.03, 0.0);
			if (random.nextInt(3) == 0) {
				level().addParticle(ParticleTypes.FALLING_LAVA, ox, oy, oz, 0.0, 0.0, 0.0);
			}
		}

		// Extra glowing pressure particles during Overpressure charge or Slam windup
		if (state == STATE_OVERPRESSURE && getAnimTimer() < OVERPRESSURE_CHARGE_TICKS) {
			for (int i = 0; i < 3; i++) {
				double ox = getX() + (random.nextDouble() - 0.5) * 2.2;
				double oy = getY() + 0.4 + random.nextDouble() * 2.0;
				double oz = getZ() + (random.nextDouble() - 0.5) * 2.2;
				level().addParticle(ParticleTypes.FLAME, ox, oy, oz, (getX() - ox) * 0.1, 0.05, (getZ() - oz) * 0.1);
			}
		} else if (state == STATE_SEISMIC_SLAM && getAnimTimer() < SLAM_WINDUP_TICKS) {
			level().addParticle(ParticleTypes.LAVA, getRandomX(0.9), getY() + 1.8 + random.nextDouble() * 0.8, getRandomZ(0.9),
					0.0, 0.08, 0.0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (getTarget() instanceof Player) {
			engaged = true;
		}
		if (waterSteamCooldown > 0) {
			waterSteamCooldown--;
		}

		// Tick Phase 2 Overpressure speed surge
		int surge = getSurgeTicks();
		if (surge > 0) {
			surge--;
			entityData.set(DATA_SURGE_TICKS, surge);
			updateSurgeSpeedModifier(surge > 0);
			if (surge == 0) {
				// Cooldown hiss
				level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.6), getZ(), 14, 0.6, 0.6, 0.6, 0.04);
				playSound(SoundEvents.LAVA_EXTINGUISH, 1.0f, 0.85f);
			} else if (surge % 4 == 0) {
				level.sendParticles(ParticleTypes.FLAME, getX(), getY(0.5), getZ(), 3, 0.55, 0.6, 0.55, 0.03);
			}
		} else {
			updateSurgeSpeedModifier(false);
		}

		if (tickCount % 5 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void updateSurgeSpeedModifier(boolean active) {
		AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		if (active) {
			if (!speed.hasModifier(SURGE_SPEED_MODIFIER_ID)) {
				speed.addTransientModifier(new AttributeModifier(
						SURGE_SPEED_MODIFIER_ID, 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		} else if (speed.hasModifier(SURGE_SPEED_MODIFIER_ID)) {
			speed.removeModifier(SURGE_SPEED_MODIFIER_ID);
		}
	}

	private void updateBossBar(ServerLevel level) {
		Set<ServerPlayer> near = new HashSet<>();
		if (isAlive()) {
			boolean fighting = engaged || getTarget() != null || getAttackState() != STATE_IDLE;
			double range = fighting ? BOSS_BAR_RANGE : 20.0;
			near.addAll(level.getPlayers(p -> p.isAlive() && p.distanceToSqr(this) <= range * range));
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
	}

	// --- Damage Resistances & Weaknesses ----------------------------------------------------------------------

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Fire & lava completely resisted
		if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.HOT_FLOOR) || source.is(DamageTypes.LAVA)) {
			return false;
		}

		// Water immersion/rain steam-hiss throttling (same clean pattern as CathodeWalker)
		if (source.is(DamageTypes.DROWN)) {
			if (waterSteamCooldown > 0) {
				return false;
			}
			waterSteamCooldown = isInWater() ? 16 : 24;
			spawnSteamHiss(level, true);
			return super.hurtServer(level, source, isInWater() ? 3.5f : 2.0f);
		}

		boolean pickaxeOrDrill = isPickaxeOrDrillAttack(source);
		boolean waterOrIce = isWaterOrIceAttack(source);

		// Snowballs deal 0 damage by default to non-Blaze mobs; give them icy impact against volcanic slag!
		if (source.getDirectEntity() instanceof Snowball && damage <= 0.0f) {
			damage = 3.0f;
			waterOrIce = true;
		}
		// Splash water bottle deals solid quenching steam damage
		if (source.getDirectEntity() instanceof AbstractThrownPotion splash
				&& splash.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
						.is(PotionTags.HURTS_WATER_SENSITIVE_ENTITIES)) {
			damage = Math.max(damage, 5.0f);
			waterOrIce = true;
		}

		if (pickaxeOrDrill || waterOrIce) {
			damage *= VULNERABILITY_BONUS;
		}

		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			if (source.getEntity() instanceof Player) {
				engaged = true;
			}
			if (waterOrIce) {
				spawnSteamHiss(level, true);
			} else if (pickaxeOrDrill) {
				// Pickaxe/drill shatters slag crust with hot steam & stone chips!
				spawnSteamHiss(level, false);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()),
						getX(), getY(0.55), getZ(), 10, 0.45, 0.5, 0.45, 0.12);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 0.9f, 0.9f);
			}
		}
		return hurt;
	}

	private static boolean isPickaxeOrDrillAttack(DamageSource source) {
		if (source.getEntity() instanceof LivingEntity attacker) {
			ItemStack held = attacker.getMainHandItem();
			if (!held.isEmpty() && (held.is(ItemTags.PICKAXES) || held.is(Drills.DRILLS) || held.getItem() instanceof DrillItem)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isWaterOrIceAttack(DamageSource source) {
		if (source.is(DamageTypeTags.IS_FREEZING) || source.is(DamageTypeTags.IS_DROWNING)) {
			return true;
		}
		if (source.getDirectEntity() instanceof Snowball) {
			return true;
		}
		if (source.getDirectEntity() instanceof AbstractThrownPotion splash
				&& splash.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
						.is(PotionTags.HURTS_WATER_SENSITIVE_ENTITIES)) {
			return true;
		}
		String msgId = source.getMsgId().toLowerCase(Locale.ROOT);
		if (msgId.contains("frost") || msgId.contains("freeze") || msgId.contains("ice") || msgId.contains("cryo") || msgId.contains("water")) {
			return true;
		}
		if (source.getEntity() instanceof LivingEntity attacker) {
			ItemStack held = attacker.getMainHandItem();
			if (!held.isEmpty()) {
				String path = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath().toLowerCase(Locale.ROOT);
				if (path.contains("frost") || path.contains("ice") || path.contains("cryo") || path.contains("snow") || path.contains("glacial")) {
					return true;
				}
			}
		}
		return false;
	}

	private void spawnSteamHiss(ServerLevel level, boolean loud) {
		level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.65), getZ(), loud ? 14 : 7, 0.55, 0.65, 0.55, 0.04);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(0.8), getZ(), loud ? 6 : 3, 0.4, 0.4, 0.4, 0.03);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE,
				loud ? 1.1f : 0.7f, 0.9f + random.nextFloat() * 0.25f);
	}

	// --- Attack Helpers (driven by SlagColossusAttackGoal) ----------------------------------------------------

	boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	/** Heavy club-fist melee blow. */
	void performMeleeHit(ServerLevel level, @Nullable LivingEntity target) {
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.3f, 0.65f + random.nextFloat() * 0.1f);
		if (isValidTarget(target) && distanceTo(target) <= 3.6 && doHurtTarget(level, target)) {
			target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.35, 0.0));
			target.needsSync = true;
			level.sendParticles(ParticleTypes.LAVA, target.getX(), target.getY(0.5), target.getZ(), 8, 0.3, 0.3, 0.3, 0.08);
		}
	}

	/**
	 * Attack 1 — Seismic Fist Slam:
	 * After raising both giant fists overhead for 20 ticks, slams the ground creating a 5-block seismic tremor
	 * shockwave that tosses up stone particles and knocks players back.
	 */
	void executeSeismicSlam(ServerLevel level) {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 impact = position().add(-Mth.sin(yaw) * 1.4, 0.15, Mth.cos(yaw) * 1.4);

		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.58f);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.5f, 0.55f);

		BlockState ground = level.getBlockState(BlockPos.containing(impact).below());
		if (ground.isAir()) {
			ground = Blocks.DEEPSLATE.defaultBlockState();
		}

		// Multi-ring stone debris + glowing molten shockwave!
		for (int ring = 1; ring <= 2; ring++) {
			double r = ring * 2.1;
			int pts = ring * 18;
			for (int i = 0; i < pts; i++) {
				float angle = i * Mth.TWO_PI / pts;
				double px = impact.x + Mth.cos(angle) * r;
				double pz = impact.z + Mth.sin(angle) * r;
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
						px, impact.y + 0.15, pz, 2, 0.15, 0.25, 0.15, 0.35);
				if (i % 2 == 0) {
					level.sendParticles(ParticleTypes.LAVA, px, impact.y + 0.2, pz, 1, 0.1, 0.1, 0.1, 0.05);
				}
			}
		}
		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.35, impact.z, 2, 0.5, 0.1, 0.5, 0.0);

		float baseDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.1f; // ~13.2 base
		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(impact, impact).inflate(SLAM_RADIUS, 2.5, SLAM_RADIUS),
				e -> !(e instanceof SlagColossus) && e.isAlive()
						&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double dist = Math.sqrt(victim.distanceToSqr(impact.x, victim.getY(), impact.z));
			if (dist > SLAM_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.45, 1.0 - dist / (SLAM_RADIUS + 1.0));
			float dmg = baseDamage * falloff;
			if (victim.hurtServer(level, source, dmg)) {
				Vec3 away = victim.position().subtract(impact);
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.55 * falloff, -away.x, -away.z, source, dmg);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.52 * falloff, 0.0));
				victim.needsSync = true;
			}
		}
	}

	/**
	 * Attack 2 — Crude Oil Glob Toss:
	 * Hurls a heavy non-griefing glob of burning crude-oil shale toward the target.
	 */
	void throwCrudeOilGlob(ServerLevel level, LivingEntity target) {
		SlagOilGlobProjectile glob = new SlagOilGlobProjectile(level, this);
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		glob.setPos(
				getX() - Mth.sin(yaw) * 0.7 + Mth.cos(yaw) * 0.95,
				getY() + 2.1,
				getZ() + Mth.cos(yaw) * 0.7 + Mth.sin(yaw) * 0.95);

		double dx = target.getX() - glob.getX();
		double dy = target.getY(0.35) - glob.getY();
		double dz = target.getZ() - glob.getZ();
		double flat = Math.sqrt(dx * dx + dz * dz);
		glob.shoot(dx, dy + flat * 0.24, dz, 1.15f, 3.5f);
		level.addFreshEntity(glob);

		level.playSound(null, glob.getX(), glob.getY(), glob.getZ(),
				SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.3f, 0.55f + random.nextFloat() * 0.15f);
		level.playSound(null, glob.getX(), glob.getY(), glob.getZ(),
				SoundEvents.MAGMA_CUBE_SQUISH, SoundSource.HOSTILE, 1.2f, 0.6f);
	}

	/**
	 * Attack 3 — Molten Overpressure (Phase 2 &lt;50% HP):
	 * After hunching white-hot for 24 ticks, vents a radial molten ember burst and starts a 5-second speed surge!
	 */
	void releaseMoltenOverpressure(ServerLevel level) {
		entityData.set(DATA_SURGE_TICKS, OVERPRESSURE_SURGE_TICKS);
		updateSurgeSpeedModifier(true);

		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.65f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.75f);

		Vec3 center = position().add(0.0, 1.25, 0.0);
		int rays = 36;
		for (int i = 0; i < rays; i++) {
			float angle = i * Mth.TWO_PI / rays;
			double vx = Mth.cos(angle);
			double vz = Mth.sin(angle);
			level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 0, vx, 0.18, vz, 0.55);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.LAVA, center.x + vx * 0.8, center.y, center.z + vz * 0.8, 2, 0.2, 0.2, 0.2, 0.15);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 0.3, center.z, 0, vx, 0.25, vz, 0.35);
			}
		}

		DamageSource source = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				getBoundingBox().inflate(OVERPRESSURE_RADIUS, 2.5, OVERPRESSURE_RADIUS),
				e -> !(e instanceof SlagColossus) && e.isAlive()
						&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double dist = victim.distanceTo(this);
			if (dist > OVERPRESSURE_RADIUS) {
				continue;
			}
			float falloff = (float) Math.max(0.45, 1.0 - dist / (OVERPRESSURE_RADIUS + 1.0));
			float dmg = 9.0f * falloff;
			if (victim.hurtServer(level, source, dmg)) {
				victim.igniteForSeconds(3.0f);
				Vec3 away = victim.position().subtract(position());
				away = new Vec3(away.x, 0.0, away.z);
				away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, getYRot()) : away.normalize();
				victim.knockback(1.2 * falloff, -away.x, -away.z, source, dmg);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.35 * falloff, 0.0));
				victim.needsSync = true;
			}
		}
	}

	// --- Sounds -----------------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 35;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.MAGMA_CUBE_SQUISH;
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
		playSound(SoundEvents.WARDEN_STEP, 0.9f, 0.65f);
		playSound(SoundEvents.DEEPSLATE_STEP, 1.1f, 0.6f);
		if (level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(CRUDE_OIL_DRIP, getX(), getY() + 0.25, getZ(), 4, 0.55, 0.1, 0.55, 0.02);
			serverLevel.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 2, 0.45, 0.1, 0.45, 0.02);
		}
	}

	@Override
	public float getVoicePitch() {
		return 0.55f + random.nextFloat() * 0.12f;
	}

	@Override
	protected float getSoundVolume() {
		return 1.35f;
	}
}
