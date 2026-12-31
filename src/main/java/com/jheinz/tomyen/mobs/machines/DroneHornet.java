package com.jheinz.tomyen.mobs.machines;

import java.util.EnumSet;
import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.jheinz.tomyen.ModItems;
import com.jheinz.tomyen.gunsmith.FlareGunItem;
import com.jheinz.tomyen.gunsmith.Gunsmith;
import com.jheinz.tomyen.shoddy.ShoddyGuns;

/**
 * Drone Hornet: hovering yellow-and-black hazard-striped quadcopter wasp drone with 4 animated spinning propellers,
 * glowing red camera lens, and an underslung brass BB blaster. Strafes players at 6-12 blocks firing rapid bursts of
 * {@link HornetBbProjectile} BBs, and takes 2x bonus damage from shotguns, flare launchers, and flak-style attacks.
 */
public class DroneHornet extends Monster {
	private static final double MIN_HOVER = 2.5;
	private static final double MAX_HOVER = 5.0;
	private static final double STRAFE_MIN = 6.0;
	private static final double STRAFE_MAX = 12.0;
	private static final double CROWD_RADIUS = 64.0;
	private static final int CROWD_LIMIT = 6;
	private static final int GROUND_SEARCH = 16;

	private static final EntityDataAccessor<Integer> DATA_FIRE_RECOIL = SynchedEntityData.defineId(DroneHornet.class,
			EntityDataSerializers.INT);

	private final double hoverHeight;

	public DroneHornet(EntityType<? extends DroneHornet> type, Level level) {
		super(type, level);
		xpReward = 7;
		hoverHeight = MIN_HOVER + random.nextDouble() * (MAX_HOVER - MIN_HOVER);
		moveControl = new FlyingMoveControl<>(this, 30, true);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 18.0)
				.add(Attributes.ARMOR, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.FLYING_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_FIRE_RECOIL, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new HornetStrafeGoal(this));
		goalSelector.addGoal(5, new HornetPatrolGoal(this));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));

		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
		nav.setCanOpenDoors(false);
		nav.setCanFloat(true);
		return nav;
	}

	public static boolean checkDroneHornetSpawnRules(EntityType<DroneHornet> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) {
			return checkMobSpawnRules(type, level, reason, pos, random);
		}
		return checkSurfaceMonstersSpawnRules(type, level, reason, pos, random)
				&& level.getLevel().isDarkOutside()
				&& level.getEntitiesOfClass(DroneHornet.class, new AABB(pos).inflate(CROWD_RADIUS)).size() < CROWD_LIMIT;
	}

	public int fireRecoil() {
		return entityData.get(DATA_FIRE_RECOIL);
	}

	// --- Flying -----------------------------------------------------------------------------------------------

	@Override
	public void travel(Vec3 input) {
		if (!isAlive()) {
			super.travel(input);
		} else {
			travelFlying(input, getSpeed());
		}
	}

	@Override
	protected void checkFallDamage(double fallY, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	public double groundBelow(double x, double fromY, double z) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, fromY, z).mutable();
		for (int i = 0; i <= GROUND_SEARCH; i++) {
			VoxelShape shape = level().getBlockState(pos).getCollisionShape(level(), pos);
			if (!shape.isEmpty()) {
				return pos.getY() + shape.max(Direction.Axis.Y);
			}
			pos.move(Direction.DOWN);
		}
		return fromY - GROUND_SEARCH;
	}

	public double cruiseY(double x, double z) {
		return groundBelow(x, getY() + 2.0, z) + hoverHeight;
	}

	// --- Ticking & Weakness -----------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (isAlive() && random.nextInt(18) == 0) {
				level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.35, getZ(), 0.0, -0.02, 0.0);
			}
			return;
		}
		int recoil = fireRecoil();
		if (recoil > 0) {
			entityData.set(DATA_FIRE_RECOIL, recoil - 1);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel) || !isAlive()) {
			return;
		}
		// Subtle quadcopter hover stabilization & bobbing
		if (getTarget() == null && getNavigation().isDone()) {
			double wanted = cruiseY(getX(), getZ()) + 0.25 * Mth.sin(tickCount * 0.12f + getId());
			Vec3 motion = getDeltaMovement();
			setDeltaMovement(motion.x * 0.94, motion.y + Mth.clamp((wanted - getY()) * 0.025, -0.035, 0.035), motion.z * 0.94);
		}
	}

	/**
	 * Takes 2x bonus damage from shotguns, flare launchers, and flak-style attacks (firework rockets, airburst
	 * explosions, scatterguns, blunderbusses).
	 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean flakBonus = isAntiAirFlak(source);
		if (flakBonus) {
			damage *= 2.0f;
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && flakBonus) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.5), getZ(), 14, 0.35, 0.3, 0.35, 0.15);
			level.sendParticles(ParticleTypes.CRIT, getX(), getY(0.5), getZ(), 10, 0.3, 0.3, 0.3, 0.12);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 0.45f, 1.75f);
		}
		return hurt;
	}

	private static boolean isAntiAirFlak(DamageSource source) {
		if (source.getDirectEntity() instanceof FireworkRocketEntity || source.is(DamageTypeTags.IS_EXPLOSION)) {
			return true;
		}
		if (source.getEntity() instanceof LivingEntity attacker) {
			if (isFlakWeapon(attacker.getMainHandItem()) || isFlakWeapon(attacker.getOffhandItem())) {
				return true;
			}
		}
		return false;
	}

	private static boolean isFlakWeapon(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		Item item = stack.getItem();
		if (item == ModItems.REMINGTON_870 || item == ModItems.SPAS12 || item == Gunsmith.SAWED_OFF
				|| item == ShoddyGuns.BLUNDERBUSS || item instanceof FlareGunItem) {
			return true;
		}
		String name = item.getClass().getSimpleName().toLowerCase(Locale.ROOT);
		return name.contains("shotgun") || name.contains("flak") || name.contains("flare") || name.contains("blunderbuss");
	}

	void fireBb(ServerLevel level, LivingEntity target) {
		HornetBbProjectile bb = new HornetBbProjectile(level, this);
		Vec3 aimFrom = position().add(0.0, 0.15, 0.0);
		Vec3 aimTo = target.getEyePosition().add(0.0, -0.25, 0.0);
		Vec3 dir = aimTo.subtract(aimFrom);
		bb.setPos(aimFrom.x, aimFrom.y, aimFrom.z);
		bb.shoot(dir.x, dir.y, dir.z, 1.35f, 4.5f);
		level.addFreshEntity(bb);
		entityData.set(DATA_FIRE_RECOIL, 5);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 0.65f,
				1.75f + random.nextFloat() * 0.2f);
		level.sendParticles(ParticleTypes.SMOKE, aimFrom.x, aimFrom.y, aimFrom.z, 2, 0.05, 0.05, 0.05, 0.01);
	}

	@Override
	protected void tickDeath() {
		if (deathTime == 0) {
			setNoGravity(false);
		}
		if (level() instanceof ServerLevel level && deathTime % 3 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.4), getZ(), 5, 0.2, 0.2, 0.2, 0.1);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY(0.5), getZ(), 2, 0.15, 0.15, 0.15, 0.01);
		}
		super.tickDeath();
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BEE_LOOP;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 80;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.COPPER_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.COPPER_BREAK;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
	}

	@Override
	public float getVoicePitch() {
		return 1.35f + random.nextFloat() * 0.2f;
	}

	/** Circles the target at 6-12 blocks while hovering and firing rapid 3-round BB bursts. */
	private static final class HornetStrafeGoal extends Goal {
		private final DroneHornet drone;
		private int strafeDir = 1;
		private int dirTimer;
		private int burstCooldown = 20;
		private int burstShotsLeft;
		private int shotGap;
		private int repathTicks;

		HornetStrafeGoal(DroneHornet drone) {
			this.drone = drone;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = drone.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean canContinueToUse() {
			LivingEntity target = drone.getTarget();
			return target != null && target.isAlive() && drone.distanceToSqr(target) < 32.0 * 32.0;
		}

		@Override
		public void start() {
			strafeDir = drone.random.nextBoolean() ? 1 : -1;
			dirTimer = 40 + drone.random.nextInt(40);
			burstCooldown = 16;
			burstShotsLeft = 0;
			repathTicks = 0;
		}

		@Override
		public void tick() {
			LivingEntity target = drone.getTarget();
			if (target == null || !(drone.level() instanceof ServerLevel level)) {
				return;
			}
			drone.getLookControl().setLookAt(target, 30.0f, 30.0f);

			if (--dirTimer <= 0) {
				strafeDir = -strafeDir;
				dirTimer = 45 + drone.random.nextInt(45);
			}

			Vec3 offset = drone.position().subtract(target.position());
			double horizDist = Math.sqrt(offset.x * offset.x + offset.z * offset.z);
			if (--repathTicks <= 0) {
				Vec3 radial = horizDist > 0.01 ? new Vec3(offset.x / horizDist, 0.0, offset.z / horizDist)
						: new Vec3(1.0, 0.0, 0.0);
				Vec3 tangent = new Vec3(-radial.z * strafeDir, 0.0, radial.x * strafeDir);
				double desiredDist = (STRAFE_MIN + STRAFE_MAX) * 0.5;
				double radialPush = 0.0;
				if (horizDist < STRAFE_MIN) {
					radialPush = 3.5;
				} else if (horizDist > STRAFE_MAX) {
					radialPush = -4.0;
				} else {
					radialPush = (desiredDist - horizDist) * 0.4;
				}
				Vec3 dest = drone.position().add(tangent.scale(4.5)).add(radial.scale(radialPush));
				double desiredY = Math.max(target.getY() + 2.6, drone.groundBelow(dest.x, drone.getY() + 3.0, dest.z) + 2.5);
				desiredY = Math.min(desiredY, target.getY() + 5.2);
				drone.getNavigation().moveTo(dest.x, desiredY, dest.z, 1.35);
				repathTicks = 8;
			}

			// Rapid 3-BB bursts when within firing envelope and with line of sight.
			boolean canSee = drone.getSensing().hasLineOfSight(target);
			if (burstShotsLeft > 0) {
				if (--shotGap <= 0) {
					if (canSee) {
						drone.fireBb(level, target);
					}
					burstShotsLeft--;
					shotGap = 5;
				}
			} else if (canSee && horizDist <= STRAFE_MAX + 6.0) {
				if (--burstCooldown <= 0) {
					burstShotsLeft = 3;
					shotGap = 0;
					burstCooldown = 34 + drone.random.nextInt(14);
				}
			}
		}
	}

	/** Gentle idle hovering patrol when no target is present. */
	private static final class HornetPatrolGoal extends Goal {
		private final DroneHornet drone;
		private int waitTicks;

		HornetPatrolGoal(DroneHornet drone) {
			this.drone = drone;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (drone.getTarget() != null) {
				return false;
			}
			if (waitTicks > 0) {
				waitTicks--;
				return false;
			}
			return drone.getNavigation().isDone();
		}

		@Override
		public void start() {
			double angle = drone.random.nextDouble() * Mth.TWO_PI;
			double dist = 5.0 + drone.random.nextDouble() * 8.0;
			double x = drone.getX() + Math.cos(angle) * dist;
			double z = drone.getZ() + Math.sin(angle) * dist;
			double y = drone.cruiseY(x, z);
			drone.getNavigation().moveTo(x, y, z, 0.9);
			waitTicks = 40 + drone.random.nextInt(50);
		}
	}
}
