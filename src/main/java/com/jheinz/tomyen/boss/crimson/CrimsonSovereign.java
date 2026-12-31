package com.jheinz.tomyen.boss.crimson;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.jheinz.tomyen.ModDamageTypes;
import com.jheinz.tomyen.ModEffects;
import com.jheinz.tomyen.herbalism.HerbalCoating;
import com.jheinz.tomyen.silver.EvilBane;

/**
 * Tier 3 Boss — The Crimson Sovereign ({@code tomyen:crimson_sovereign}).
 *
 * <p>A levitating ~2.15-block-tall pale vampire monarch wearing a gilded spiked crown and wide
 * leathery bat wings. Maintains hovering flight 1.0–2.4 blocks above ground, immune to fall damage,
 * takes +35% bonus damage from Silver weapons and Garlic/Wolfsbane-coated weapons, and commands
 * three telegraphed attacks: Blood Sigil Barrage, Bat-Swarm Blink + Claw Slash, and (Phase 2
 * below 50% HP) Sanguine Nova with Crimson Bat summons.
 */
public class CrimsonSovereign extends Monster implements EvilBane.Wary {
	public static final byte ACTION_IDLE = 0;
	public static final byte ACTION_BARRAGE_CHARGE = 1;
	public static final byte ACTION_BARRAGE_FIRE = 2;
	public static final byte ACTION_BLINK_WINDUP = 3;
	public static final byte ACTION_CLAW_SLASH = 4;
	public static final byte ACTION_NOVA_CHARGE = 5;
	public static final byte ACTION_NOVA_RELEASE = 6;

	public static final int BARRAGE_CHARGE_TICKS = 16;
	public static final int BARRAGE_FIRE_TICKS = 8;
	public static final int BLINK_WINDUP_TICKS = 10;
	public static final int CLAW_SLASH_TICKS = 14;
	public static final int CLAW_HIT_TICK = 5;
	public static final int NOVA_CHARGE_TICKS = 28;
	public static final int NOVA_RELEASE_TICKS = 16;

	public static final double NOVA_RADIUS = 6.0;
	public static final int MAX_NEARBY_BATS = 4;
	public static final float WEAKNESS_MULTIPLIER = 1.35f;

	private static final double BOSS_BAR_RANGE = 42.0;
	private static final double HOVER_MIN = 1.0;
	private static final double HOVER_DEFAULT = 1.65;
	private static final double HOVER_MAX = 2.4;
	private static final double HOVER_NOVA = 2.85;
	private static final int GROUND_SEARCH = 10;

	private static final DustParticleOptions CRIMSON_RUNE = new DustParticleOptions(0xFF2840, 1.05f);
	private static final DustParticleOptions DEEP_CRIMSON = new DustParticleOptions(0x8E0D24, 1.25f);
	private static final DustParticleOptions SILVER_SPARK = new DustParticleOptions(0xDCE8FF, 1.15f);
	private static final DustParticleOptions HERBAL_SPARK = new DustParticleOptions(0x4EE87A, 1.15f);

	private static final EntityDataAccessor<Byte> DATA_ACTION =
			SynchedEntityData.defineId(CrimsonSovereign.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ANIM_TIMER =
			SynchedEntityData.defineId(CrimsonSovereign.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PHASE2 =
			SynchedEntityData.defineId(CrimsonSovereign.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.tomyen.crimson_sovereign"),
			BossEvent.BossBarColor.RED,
			BossEvent.BossBarOverlay.NOTCHED_10);

	private boolean silverBulletIncoming;
	private boolean phase2Announced;
	private double desiredHoverOffset = HOVER_DEFAULT;

	// Client-side smoothed animation values
	private float wingFlare;
	private float wingFlareO;
	private float blinkFade = 1.0f;
	private float blinkFadeO = 1.0f;

	public CrimsonSovereign(EntityType<? extends CrimsonSovereign> type, Level level) {
		super(type, level);
		xpReward = 180;
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 260.0)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.ARMOR_TOUGHNESS, 3.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 11.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.2)
				.add(Attributes.FOLLOW_RANGE, 40.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, ACTION_IDLE);
		builder.define(DATA_ANIM_TIMER, 0);
		builder.define(DATA_PHASE2, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new CrimsonSovereignAttackGoal(this));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// --- Synched State Accessors -------------------------------------------------------------------------------

	public byte getAction() {
		return entityData.get(DATA_ACTION);
	}

	public int getAnimTimer() {
		return entityData.get(DATA_ANIM_TIMER);
	}

	public boolean isPhase2() {
		return entityData.get(DATA_PHASE2);
	}

	void setActionState(byte action, int timer) {
		entityData.set(DATA_ACTION, action);
		entityData.set(DATA_ANIM_TIMER, timer);
	}

	void setDesiredHoverHeight(double height) {
		this.desiredHoverOffset = height;
	}

	public float getWingFlare(float partialTicks) {
		return Mth.lerp(partialTicks, wingFlareO, wingFlare);
	}

	public float getBlinkFade(float partialTicks) {
		return Mth.lerp(partialTicks, blinkFadeO, blinkFade);
	}

	// --- Persistence -------------------------------------------------------------------------------------------

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Phase2", isPhase2());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		boolean p2 = input.getBooleanOr("Phase2", false);
		entityData.set(DATA_PHASE2, p2);
		phase2Announced = p2;
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	// --- Silver & Herbalism Synergy (+35% damage + sparkling hit particles) ------------------------------------

	@Override
	public void struckBySilver() {
		silverBulletIncoming = true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		if (source.getEntity() instanceof CrimsonBat) {
			return false;
		}

		boolean silver = isSilverSource(source, silverBulletIncoming);
		boolean herbal = isHerbalSource(source);
		silverBulletIncoming = false;

		if (silver || herbal) {
			damage *= WEAKNESS_MULTIPLIER;
		}

		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			if (silver) {
				level.sendParticles(ParticleTypes.WAX_OFF, getX(), getY(0.55), getZ(), 10, 0.35, 0.55, 0.35, 0.35);
				level.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.6), getZ(), 7, 0.3, 0.45, 0.3, 0.08);
				level.sendParticles(SILVER_SPARK, getX(), getY(0.55), getZ(), 12, 0.4, 0.5, 0.4, 0.03);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
						SoundSource.HOSTILE, 0.9f, 1.55f);
			}
			if (herbal) {
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.55), getZ(), 12, 0.4, 0.55, 0.4, 0.05);
				level.sendParticles(HERBAL_SPARK, getX(), getY(0.55), getZ(), 14, 0.4, 0.5, 0.4, 0.04);
				level.sendParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY(0.6), getZ(), 8, 0.35, 0.45, 0.35, 0.12);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH,
						SoundSource.HOSTILE, 0.7f, 1.4f);
			}
		}
		return hurt;
	}

	static boolean isSilverSource(DamageSource source, boolean incomingBullet) {
		if (incomingBullet || source.is(ModDamageTypes.HOLY_LIGHT)) {
			return true;
		}
		ItemStack weapon = resolveWeapon(source);
		if (!weapon.isEmpty()) {
			if (EvilBane.of(weapon) != null) {
				return true;
			}
			Identifier id = BuiltInRegistries.ITEM.getKey(weapon.getItem());
			if (id.getPath().contains("silver")) {
				return true;
			}
		}
		Entity direct = source.getDirectEntity();
		if (direct != null) {
			Identifier eid = BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType());
			if (eid.getPath().contains("silver")) {
				return true;
			}
		}
		return false;
	}

	static boolean isHerbalSource(DamageSource source) {
		ItemStack weapon = resolveWeapon(source);
		if (!weapon.isEmpty()) {
			HerbalCoating coating = HerbalCoating.of(weapon);
			if (coating != null && (coating.kind() == HerbalCoating.Kind.GARLIC
					|| coating.kind() == HerbalCoating.Kind.WOLFSBANE)) {
				return true;
			}
			Identifier id = BuiltInRegistries.ITEM.getKey(weapon.getItem());
			String path = id.getPath();
			if (path.contains("garlic") || path.contains("wolfsbane")) {
				return true;
			}
		}
		Entity direct = source.getDirectEntity();
		if (direct != null) {
			Identifier eid = BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType());
			String path = eid.getPath();
			if (path.contains("wolfsbane") || path.contains("garlic")) {
				return true;
			}
		}
		return false;
	}

	private static ItemStack resolveWeapon(DamageSource source) {
		ItemStack weapon = source.getWeaponItem();
		if (weapon != null && !weapon.isEmpty()) {
			return weapon;
		}
		if (source.getEntity() instanceof LivingEntity attacker) {
			return attacker.getMainHandItem();
		}
		return ItemStack.EMPTY;
	}

	// --- Ticking, Hovering Flight & Boss Bar -------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		resetFallDistance();
		if (level().isClientSide()) {
			clientTick();
		}
	}

	@Override
	public void aiStep() {
		if (!level().isClientSide()) {
			updateHoverFlight();
		}
		super.aiStep();
	}

	@Override
	protected float getFlyingSpeed() {
		return getSpeed() * 0.28f;
	}

	private void updateHoverFlight() {
		if (!isAlive()) {
			if (isNoGravity()) {
				setNoGravity(false);
			}
			return;
		}
		if (!isNoGravity()) {
			setNoGravity(true);
		}
		double ground = groundBelow();
		double targetOffset = getAction() == ACTION_NOVA_CHARGE
				? HOVER_NOVA
				: Mth.clamp(desiredHoverOffset, HOVER_MIN, HOVER_MAX);
		double bob = 0.16 * Mth.sin(tickCount * 0.085f);
		double targetY = ground + targetOffset + bob;
		double dy = Mth.clamp((targetY - getY()) * 0.14, -0.22, 0.26);
		Vec3 vel = getDeltaMovement();
		// Gentle horizontal air damping when idle
		double damp = getTarget() == null ? 0.86 : 0.92;
		setDeltaMovement(vel.x * damp, dy, vel.z * damp);
	}

	double groundBelow() {
		return groundAt(blockPosition());
	}

	double groundAt(BlockPos start) {
		BlockPos.MutableBlockPos pos = start.mutable();
		for (int i = 0; i <= GROUND_SEARCH; i++) {
			VoxelShape shape = level().getBlockState(pos).getCollisionShape(level(), pos);
			if (!shape.isEmpty()) {
				return pos.getY() + shape.max(Direction.Axis.Y);
			}
			pos.move(Direction.DOWN);
		}
		return start.getY() - GROUND_SEARCH;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		// Phase 2 trigger below 50% HP
		if (!phase2Announced && isAlive() && getHealth() <= getMaxHealth() * 0.5f) {
			phase2Announced = true;
			entityData.set(DATA_PHASE2, true);
			triggerPhase2Transition(level);
		}

		if (tickCount % 10 == 0) {
			updateBossBar(level);
		}
		bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
	}

	private void triggerPhase2Transition(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.2f, 1.35f);
		for (int i = 0; i < 36; i++) {
			float angle = i * Mth.TWO_PI / 36.0f;
			level.sendParticles(CRIMSON_RUNE, getX() + Mth.cos(angle) * 1.4, getY(0.5), getZ() + Mth.sin(angle) * 1.4,
					2, 0.1, 0.5, 0.1, 0.08);
		}
		level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY(0.5), getZ(), 40, 1.2, 1.0, 1.2, 0.05);
	}

	private void updateBossBar(ServerLevel level) {
		Set<ServerPlayer> near = new HashSet<>();
		if (isAlive()) {
			near.addAll(level.getPlayers(p -> p.isAlive() && p.distanceToSqr(this) <= BOSS_BAR_RANGE * BOSS_BAR_RANGE));
		}
		for (ServerPlayer p : List.copyOf(bossEvent.getPlayers())) {
			if (!near.contains(p)) {
				bossEvent.removePlayer(p);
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
	}

	// --- Attack Helpers (invoked by CrimsonSovereignAttackGoal) ------------------------------------------------

	boolean isValidTarget(@Nullable LivingEntity target) {
		return target != null && target.isAlive() && canAttack(target)
				&& !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	/** Swirls glowing crimson runes around the Sovereign's raised hands during Barrage telegraph. */
	void emitBarrageTelegraph(ServerLevel level, int timer) {
		float progress = timer / (float) BARRAGE_CHARGE_TICKS;
		double radius = 1.6 - 0.8 * progress;
		for (int i = 0; i < 4; i++) {
			float angle = timer * 0.45f + i * Mth.HALF_PI;
			double px = getX() + Mth.cos(angle) * radius;
			double py = getY(0.65) + Mth.sin(angle * 2.0f) * 0.25;
			double pz = getZ() + Mth.sin(angle) * radius;
			level.sendParticles(CRIMSON_RUNE, px, py, pz, 1, 0.02, 0.02, 0.02, 0.01);
		}
	}

	/** Fires a 3-bolt fan of BloodSigilProjectile toward target. */
	void fireBloodSigilBarrage(ServerLevel level, LivingEntity target) {
		Vec3 origin = getEyePosition().add(0.0, -0.25, 0.0);
		Vec3 aim = target.getEyePosition().add(0.0, -0.35, 0.0).subtract(origin);
		double horiz = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
		if (horiz < 1.0E-4) {
			return;
		}
		double baseYaw = Math.atan2(aim.z, aim.x);
		double pitchSin = aim.y / Math.max(aim.length(), 1.0E-4);
		double horizCos = Math.sqrt(Math.max(0.0, 1.0 - pitchSin * pitchSin));

		float speed = isPhase2() ? 1.18f : 1.02f;
		float dmg = isPhase2() ? 9.5f : 8.5f;
		float[] spreadDeg = {-17.0f, 0.0f, 17.0f};
		for (float deg : spreadDeg) {
			double yaw = baseYaw + deg * Mth.DEG_TO_RAD;
			double dx = Math.cos(yaw) * horizCos;
			double dz = Math.sin(yaw) * horizCos;
			BloodSigilProjectile bolt = new BloodSigilProjectile(level, this, dmg);
			bolt.setPos(origin.x + dx * 0.65, origin.y - 0.15, origin.z + dz * 0.65);
			bolt.shoot(dx, pitchSin, dz, speed, 1.0f);
			level.addFreshEntity(bolt);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.4f, 0.7f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0f, 0.55f);
	}

	/** Dissolves in crimson smoke and blinks 5–8 blocks flanking or behind target. */
	void performBatSwarmBlink(ServerLevel level, LivingEntity target) {
		// Departure smoke & crimson burst
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 24, 0.45, 0.75, 0.45, 0.05);
		level.sendParticles(DEEP_CRIMSON, getX(), getY(0.5), getZ(), 28, 0.55, 0.85, 0.55, 0.08);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 1.6f, 0.55f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1.3f, 0.65f);

		Vec3 look = target.getLookAngle();
		double targetYaw = Math.atan2(look.z, look.x);
		// Pick behind (PI) or flanking (+/- 110..150 deg) at 5..8 blocks
		double chosenX = getX(), chosenY = getY(), chosenZ = getZ();
		boolean found = false;
		for (int attempt = 0; attempt < 12; attempt++) {
			double offsetAngle = Math.PI + (random.nextFloat() * 2.0 - 1.0) * 1.15;
			double dist = 5.0 + random.nextDouble() * 3.0;
			double tx = target.getX() + Math.cos(targetYaw + offsetAngle) * dist;
			double tz = target.getZ() + Math.sin(targetYaw + offsetAngle) * dist;
			BlockPos probe = BlockPos.containing(tx, target.getY() + 1.5, tz);
			double ground = groundAt(probe);
			double ty = ground + 1.35;
			BlockPos feet = BlockPos.containing(tx, ty, tz);
			if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
					&& level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
				chosenX = tx;
				chosenY = ty;
				chosenZ = tz;
				found = true;
				break;
			}
		}

		if (found) {
			teleportTo(chosenX, chosenY, chosenZ);
		}
		// Immediately face the target and surge slightly forward
		Vec3 toward = target.position().subtract(position());
		float faceYaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0f;
		setYRot(faceYaw);
		yBodyRot = faceYaw;
		yHeadRot = faceYaw;
		Vec3 flat = new Vec3(toward.x, 0.0, toward.z);
		if (flat.lengthSqr() > 1.0E-4) {
			setDeltaMovement(flat.normalize().scale(0.65));
		}

		// Arrival burst
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 20, 0.45, 0.75, 0.45, 0.04);
		level.sendParticles(CRIMSON_RUNE, getX(), getY(0.55), getZ(), 26, 0.55, 0.8, 0.55, 0.06);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.6f);
	}

	/** Executes a wide crimson claw slash across the Sovereign's front arc. */
	void executeCrimsonClawSlash(ServerLevel level) {
		float yawRad = getYRot() * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad));
		Vec3 center = position().add(0.0, 1.15, 0.0);

		// Crescent crimson claw arc visual
		for (int i = -6; i <= 6; i++) {
			float arcAngle = yawRad + i * 0.14f;
			double reach = 2.6 + (6 - Math.abs(i)) * 0.12;
			double px = center.x - Mth.sin(arcAngle) * reach;
			double py = center.y + i * 0.04;
			double pz = center.z + Mth.cos(arcAngle) * reach;
			level.sendParticles(CRIMSON_RUNE, px, py, pz, 2, 0.05, 0.05, 0.05, 0.02);
			if (Math.abs(i) % 2 == 0) {
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 0.65f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 1.2f, 0.7f);

		float slashDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (isPhase2() ? 1.15f : 1.0f);
		DamageSource src = damageSources().mobAttack(this);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.2, 2.2, 4.2),
				e -> e != this && !(e instanceof CrimsonBat) && isValidTarget(e))) {
			Vec3 toVictim = victim.position().subtract(position());
			double dist = Math.sqrt(toVictim.x * toVictim.x + toVictim.z * toVictim.z);
			if (dist > 4.0) {
				continue;
			}
			Vec3 flat = new Vec3(toVictim.x, 0.0, toVictim.z);
			double dot = flat.lengthSqr() > 1.0E-4 ? flat.normalize().dot(forward) : 1.0;
			if (dot > -0.15) {
				if (victim.hurtServer(level, src, slashDamage)) {
					victim.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100, 0), this);
					victim.knockback(1.0, -forward.x, -forward.z, src, slashDamage);
					victim.needsSync = true;
				}
			}
		}
	}

	/** Expands a glowing crimson warning ring on the ground during Sanguine Nova's 28-tick windup. */
	void emitNovaWarningRing(ServerLevel level, int timer) {
		float progress = Mth.clamp(timer / (float) NOVA_CHARGE_TICKS, 0.0f, 1.0f);
		double groundY = groundBelow() + 0.12;
		double radius = 1.0 + (NOVA_RADIUS - 1.0) * progress;
		int points = 24;
		for (int i = 0; i < points; i++) {
			float angle = i * Mth.TWO_PI / points + timer * 0.07f;
			double px = getX() + Mth.cos(angle) * radius;
			double pz = getZ() + Mth.sin(angle) * radius;
			level.sendParticles(i % 3 == 0 ? CRIMSON_RUNE : DEEP_CRIMSON, px, groundY, pz, 1, 0.02, 0.04, 0.02, 0.0);
		}
		// Outer boundary telegraph markers so players see the exact 6-block blast radius
		if (timer % 2 == 0) {
			for (int i = 0; i < 16; i++) {
				float angle = i * Mth.TWO_PI / 16.0f;
				level.sendParticles(CRIMSON_RUNE,
						getX() + Mth.cos(angle) * NOVA_RADIUS, groundY + 0.08, getZ() + Mth.sin(angle) * NOVA_RADIUS,
						1, 0.0, 0.05, 0.0, 0.0);
			}
		}
		if (timer == 1 || timer == 14) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.5f,
					0.55f + progress * 0.4f);
		}
	}

	/** Detonates the 6-block Sanguine Nova shockwave, heals for hits landed, and summons 2 capped Crimson Bats. */
	void detonateSanguineNova(ServerLevel level) {
		double groundY = groundBelow() + 0.25;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.65f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.0f, 0.65f);

		// Shockwave rings
		for (int i = 0; i < 48; i++) {
			float angle = i * Mth.TWO_PI / 48.0f;
			double cos = Mth.cos(angle), sin = Mth.sin(angle);
			level.sendParticles(CRIMSON_RUNE, getX() + cos * 1.2, groundY + 0.4, getZ() + sin * 1.2,
					0, cos, 0.12, sin, 0.85);
			level.sendParticles(DEEP_CRIMSON, getX() + cos * NOVA_RADIUS, groundY + 0.2, getZ() + sin * NOVA_RADIUS,
					2, 0.15, 0.4, 0.15, 0.04);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.4), getZ(), 1, 0.0, 0.0, 0.0, 0.0);

		float novaDamage = 13.0f;
		DamageSource src = damageSources().indirectMagic(this, this);
		int hitsLanded = 0;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(getX(), groundY, getZ(), getX(), groundY, getZ()).inflate(NOVA_RADIUS, 4.0, NOVA_RADIUS),
				e -> e != this && !(e instanceof CrimsonBat) && isValidTarget(e))) {
			double distSq = victim.distanceToSqr(getX(), victim.getY(), getZ());
			if (distSq > NOVA_RADIUS * NOVA_RADIUS) {
				continue;
			}
			double dist = Math.sqrt(distSq);
			float falloff = (float) Math.max(0.55, 1.0 - dist / (NOVA_RADIUS + 2.0));
			if (victim.hurtServer(level, src, novaDamage * falloff)) {
				hitsLanded++;
				Vec3 away = victim.position().subtract(position());
				Vec3 flat = new Vec3(away.x, 0.0, away.z);
				flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
				victim.knockback(1.35 * falloff, -flat.x, -flat.z, src, novaDamage);
				victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.35 * falloff, 0.0));
				victim.needsSync = true;
				victim.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 120, 0), this);
			}
		}

		// Sanguine drain heal for hits landed (capped at +24 HP per Nova)
		if (hitsLanded > 0) {
			float healAmount = Math.min(24.0f, hitsLanded * 8.0f);
			heal(healAmount);
			level.sendParticles(ParticleTypes.HEART, getX(), getY(0.8), getZ(), 4 + hitsLanded * 2, 0.5, 0.4, 0.5, 0.02);
		}

		// Summon up to 2 glowing crimson-eyed vampire bats (capped at MAX_NEARBY_BATS alive nearby)
		int existingBats = level.getEntitiesOfClass(CrimsonBat.class, getBoundingBox().inflate(24.0), LivingEntity::isAlive).size();
		int toSpawn = Math.min(2, Math.max(0, MAX_NEARBY_BATS - existingBats));
		for (int i = 0; i < toSpawn; i++) {
			CrimsonBat bat = CrimsonBoss.CRIMSON_BAT.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (bat != null) {
				double side = (i == 0 ? -1.4 : 1.4);
				bat.setPos(getX() + side, getY(0.75), getZ() + (random.nextDouble() - 0.5));
				bat.setOwner(this);
				if (getTarget() != null) {
					bat.setTarget(getTarget());
				}
				level.addFreshEntity(bat);
				level.sendParticles(CRIMSON_RUNE, bat.getX(), bat.getY(), bat.getZ(), 10, 0.25, 0.25, 0.25, 0.04);
			}
		}
	}

	// --- Client Effects & Smoothed Anim Tracking ---------------------------------------------------------------

	private void clientTick() {
		byte action = getAction();
		wingFlareO = wingFlare;
		float targetFlare = switch (action) {
			case ACTION_NOVA_CHARGE, ACTION_NOVA_RELEASE -> 1.0f;
			case ACTION_BARRAGE_CHARGE, ACTION_BARRAGE_FIRE -> 0.55f;
			case ACTION_CLAW_SLASH -> 0.75f;
			default -> isPhase2() ? 0.28f : 0.0f;
		};
		wingFlare = Mth.approach(wingFlare, targetFlare, 0.14f);

		blinkFadeO = blinkFade;
		float targetFade = action == ACTION_BLINK_WINDUP ? 0.18f : 1.0f;
		blinkFade = Mth.approach(blinkFade, targetFade, 0.22f);

		// Floating crimson rune/sigil particles drifting around the Sovereign
		if (isAlive()) {
			if (tickCount % 3 == 0) {
				double angle = random.nextDouble() * Mth.TWO_PI;
				double rad = 0.85 + random.nextDouble() * 0.65;
				double px = getX() + Math.cos(angle) * rad;
				double py = getY() + 0.35 + random.nextDouble() * 1.6;
				double pz = getZ() + Math.sin(angle) * rad;
				level().addParticle(CRIMSON_RUNE, px, py, pz, 0.0, 0.025, 0.0);
			}
			if (isPhase2() && tickCount % 4 == 0) {
				level().addParticle(ParticleTypes.CRIMSON_SPORE,
						getRandomX(1.1), getY() + 0.3 + random.nextDouble() * 1.7, getRandomZ(1.1),
						0.0, 0.03, 0.0);
			}
		}
	}

	// --- Sounds ------------------------------------------------------------------------------------------------

	@Override
	public int getMaxHeadYRot() {
		return 45;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.EVOKER_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 180;
	}

	@Override
	public float getVoicePitch() {
		return 0.52f + random.nextFloat() * 0.1f;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PHANTOM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 1.35f;
	}
}
