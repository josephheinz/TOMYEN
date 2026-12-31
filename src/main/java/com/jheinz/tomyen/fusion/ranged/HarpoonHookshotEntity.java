package com.jheinz.tomyen.fusion.ranged;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModDamageTypes;
import com.jheinz.tomyen.skullcrane.Skullcranes;

/**
 * Tethered barbed harpoon-claw projectile fired by {@link HarpoonHookshotItem}.
 * <ul>
 * <li>Block anchor: reels the shooter rapidly to the latched surface and gives a smooth fall-damage cushion on arrival/release.</li>
 * <li>Mob hit: pierces for heavy damage (bonus underwater!), yanks light/medium foes straight to the shooter, OR reels
 * the shooter into heavy bosses/fliers with a momentum slam strike!</li>
 * </ul>
 */
public class HarpoonHookshotEntity extends ThrowableItemProjectile {
	public static final double SPEED = 2.85;
	public static final double WATER_SPEED = 3.25;
	public static final double RANGE = 32.0;
	public static final double WATER_RANGE = 42.0;

	private static final float BASE_DAMAGE = 11.0f;
	private static final float WATER_DAMAGE = 16.0f;
	private static final float SLAM_DAMAGE = 6.0f;
	private static final int MAX_REEL_TICKS = 90;
	private static final int HANG_TICKS = 35;
	private static final double ARRIVED = 1.8;
	private static final double MAX_REEL_SPEED = 1.45;

	private static final EntityDataAccessor<Boolean> DATA_LATCHED = SynchedEntityData.defineId(
			HarpoonHookshotEntity.class, EntityDataSerializers.BOOLEAN);

	private boolean launchedUnderwater;
	private @Nullable UUID latchedMobId;
	private int reelTicks;
	private int hangTicks;

	public HarpoonHookshotEntity(EntityType<? extends HarpoonHookshotEntity> type, Level level) {
		super(type, level);
	}

	public HarpoonHookshotEntity(Level level, Player player, boolean underwater) {
		super(RangedFusions.HARPOON_HOOKSHOT_ENTITY, player, level, new ItemStack(RangedFusions.HARPOON_HOOKSHOT));
		this.launchedUnderwater = underwater;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_LATCHED, false);
	}

	public boolean isLatched() {
		return entityData.get(DATA_LATCHED);
	}

	@Override
	protected Item getDefaultItem() {
		return RangedFusions.HARPOON_HOOKSHOT;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.008;
	}

	@Override
	protected float getAirDrag() {
		return 1.0f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
	}

	public @Nullable Player player() {
		return getOwner() instanceof Player player && player.isAlive() && player.level() == level() ? player : null;
	}

	@Override
	public void tick() {
		if (isLatched()) {
			baseTick();
			if (level() instanceof ServerLevel serverLevel) {
				reel(serverLevel);
			}
			return;
		}
		super.tick();
		if (level().isClientSide()) {
			if (isInWater() || launchedUnderwater) {
				level().addParticle(ParticleTypes.BUBBLE, getX(), getY(), getZ(), 0.0, 0.02, 0.0);
			}
			return;
		}
		Player player = player();
		double maxRange = (launchedUnderwater || isInWater()) ? WATER_RANGE : RANGE;
		if (!isRemoved() && (player == null || distanceTo(player) > maxRange)) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity != getOwner() && !(entity instanceof HarpoonHookshotEntity) && super.canHitEntity(entity);
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level() instanceof ServerLevel serverLevel && player() != null) {
			Vec3 at = hit.getLocation();
			setPos(at.x, at.y, at.z);
			setDeltaMovement(Vec3.ZERO);
			setNoGravity(true);
			entityData.set(DATA_LATCHED, true);
			serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.12);
			serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.9f, 1.25f);
			serverLevel.playSound(null, at.x, at.y, at.z, Skullcranes.CLAMP, SoundSource.PLAYERS, 1.0f, 1.35f);
		} else {
			discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		Player player = player();
		if (!(level() instanceof ServerLevel serverLevel) || player == null) {
			discard();
			return;
		}
		Entity target = hit.getEntity();
		if (target instanceof LivingEntity living && !RangedFusions.canDamage(player, living)) {
			discard();
			return;
		}
		boolean underwater = launchedUnderwater || player.isInWater() || target.isInWater();
		float damage = underwater ? WATER_DAMAGE : BASE_DAMAGE;
		DamageSource src = new DamageSource(
				serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.BULLET),
				this, player);
		AABB body = target.getBoundingBox();
		target.hurtServer(serverLevel, src, damage);

		Vec3 at = hit.getLocation();
		serverLevel.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.18, 0.18, 0.18, 0.22);
		serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 1.05f);
		serverLevel.playSound(null, at.x, at.y, at.z, Skullcranes.CLAMP, SoundSource.PLAYERS, 0.95f, 1.1f);

		if (target instanceof AbstractFish && !target.isAlive()) {
			reelInFish(serverLevel, player, body);
			discard();
			return;
		}

		if (target instanceof LivingEntity mob && mob.isAlive()) {
			double size = mob.getBbWidth() * mob.getBbHeight();
			double kbResist = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			boolean heavyOrFlier = size > 2.4 || kbResist >= 0.65 || (!mob.onGround() && mob.getY() > player.getY() + 2.2);

			if (heavyOrFlier) {
				// Latch onto heavy boss/flier and reel the player right into them for a momentum strike!
				latchedMobId = mob.getUUID();
				setPos(mob.getX(), mob.getY(0.5), mob.getZ());
				setDeltaMovement(Vec3.ZERO);
				setNoGravity(true);
				entityData.set(DATA_LATCHED, true);
				return;
			} else {
				// Light/medium mob: yank straight toward the player!
				Vec3 toPlayer = player.position().add(0.0, 0.5, 0.0).subtract(mob.position());
				double dist = toPlayer.length();
				double resist = Math.max(0.25, 1.0 - Math.min(0.85, kbResist));
				double pullSpeed = Math.min(2.1, 0.75 + dist * 0.13) * resist * (underwater ? 1.25 : 1.0);
				Vec3 flat = toPlayer.horizontal();
				flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
				double lift = 0.42 * resist + Math.max(0.0, toPlayer.y) * 0.11;
				mob.setDeltaMovement(flat.scale(pullSpeed).add(0.0, Math.min(0.95, lift), 0.0));
				mob.needsSync = true;
			}
		}
		discard();
	}

	private void reel(ServerLevel level) {
		Player player = player();
		double maxRange = WATER_RANGE + 10.0;
		if (player == null || player.isShiftKeyDown() || player.isPassenger() || distanceTo(player) > maxRange) {
			releaseWithCushion();
			return;
		}

		LivingEntity latchedMob = null;
		if (latchedMobId != null) {
			Entity e = level.getEntity(latchedMobId);
			if (!(e instanceof LivingEntity living) || !living.isAlive()) {
				releaseWithCushion();
				return;
			}
			latchedMob = living;
			setPos(latchedMob.getX(), latchedMob.getY(0.5), latchedMob.getZ());
		}

		Vec3 targetPos = position();
		Vec3 playerMid = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
		Vec3 to = targetPos.subtract(playerMid);
		double distance = to.length();

		if (latchedMob != null && distance <= 2.4) {
			// Momentum strike on arrival into a heavy boss/flier!
			DamageSource src = level.damageSources().playerAttack(player);
			latchedMob.setInvulnerableTime(0);
			latchedMob.hurtServer(level, src, SLAM_DAMAGE);
			level.sendParticles(ParticleTypes.CRIT, targetPos.x, targetPos.y, targetPos.z, 14, 0.35, 0.35, 0.35, 0.25);
			level.playSound(null, targetPos.x, targetPos.y, targetPos.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK,
					SoundSource.PLAYERS, 1.1f, 0.9f);
			// Rebound upward slightly with fall cushion
			player.setDeltaMovement(player.getDeltaMovement().scale(0.35).add(0.0, 0.42, 0.0));
			player.needsSync = true;
			releaseWithCushion();
			return;
		}

		Vec3 motion;
		if (distance > ARRIVED) {
			if (++reelTicks > MAX_REEL_TICKS) {
				releaseWithCushion();
				return;
			}
			double speed = Math.min(MAX_REEL_SPEED, 0.65 + distance * 0.075);
			motion = player.getDeltaMovement().lerp(to.scale(speed / distance), 0.58).add(0.0, 0.085, 0.0);
			if (reelTicks % 4 == 0) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						Skullcranes.AMBIENT, SoundSource.PLAYERS, 0.45f, 1.7f);
			}
		} else {
			if (++hangTicks > HANG_TICKS) {
				releaseWithCushion();
				return;
			}
			motion = to.scale(0.22).add(0.0, 0.08, 0.0);
		}
		player.setDeltaMovement(motion);
		player.needsSync = true;
		player.resetFallDistance();
	}

	/** Releases the tether and grants a smooth brief fall-damage cushion to the player. */
	public void releaseWithCushion() {
		Player player = player();
		if (player != null && isLatched()) {
			player.resetFallDistance();
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 32, 0, false, false, true));
		}
		discard();
	}

	private static void reelInFish(ServerLevel level, Player player, AABB body) {
		for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, body.inflate(1.8), d -> d.getAge() <= 2)) {
			player.getInventory().placeItemBackInInventory(drop.getItem().copy(), Prediction.SERVER_ONLY);
			drop.discard();
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0f, 1.1f);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel serverLevel && isLatched() && reason.shouldDestroy()) {
			serverLevel.playSound(null, getX(), getY(), getZ(), Skullcranes.RELEASE, SoundSource.PLAYERS, 0.65f, 1.5f);
		}
		super.remove(reason);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
