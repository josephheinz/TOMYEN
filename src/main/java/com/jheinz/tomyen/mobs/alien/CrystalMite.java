package com.jheinz.tomyen.mobs.alien;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.meteorite.Meteorites;

/**
 * Crystal Mite (~20 HP, 0.75 x 0.55): hunched dark purple-black meteorite basalt crab/mite bursting with
 * glowing violet-magenta Star Crystal spikes along its back.
 *
 * <p>Scurries rapidly, lunges at players in short crystal-sparking dashes, pops out of mined meteorite blocks,
 * and shatters dramatically on death into violet crystal particles + guaranteed 1-3 Star Crystal Shards.
 */
public class CrystalMite extends Monster {
	private static final int VIOLET_CRYSTAL = 0xB858FA;
	private static final int MAGENTA_CRYSTAL = 0xF0A0FF;
	private static final double CROWD_RADIUS = 28.0;

	private static final EntityDataAccessor<Boolean> DATA_LUNGING =
			SynchedEntityData.defineId(CrystalMite.class, EntityDataSerializers.BOOLEAN);

	private int lungeCooldown = 30;
	private boolean shattered;

	public CrystalMite(EntityType<? extends CrystalMite> type, Level level) {
		super(type, level);
		xpReward = 7;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.ATTACK_DAMAGE, 4.5)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.FOLLOW_RANGE, 22.0);
	}

	public static boolean checkCrystalMiteSpawnRules(EntityType<CrystalMite> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason == EntitySpawnReason.NATURAL) {
			AABB area = new AABB(pos).inflate(CROWD_RADIUS);
			if (!level.getEntitiesOfClass(CrystalMite.class, area).isEmpty()) {
				return false;
			}
			// Always welcomed near meteorite stone / craters; otherwise rare open-air rocky night spawns
			if (hasMeteoriteNearby(level, pos)) {
				return true;
			}
			return level.canSeeSky(pos) && random.nextInt(5) == 0;
		}
		return true;
	}

	private static boolean hasMeteoriteNearby(ServerLevelAccessor level, BlockPos center) {
		BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos();
		for (int dx = -6; dx <= 6; dx += 3) {
			for (int dy = -3; dy <= 3; dy += 2) {
				for (int dz = -6; dz <= 6; dz += 3) {
					check.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					BlockState state = level.getBlockState(check);
					if (state.is(Meteorites.METEORITE_STONE) || state.is(Meteorites.METEORIC_IRON_ORE)
							|| state.is(Meteorites.STAR_CRYSTAL_BLOCK)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_LUNGING, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new CrystalLungeGoal());
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, false));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public boolean isLunging() {
		return entityData.get(DATA_LUNGING);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (isLunging() || random.nextInt(9) == 0) {
				double px = getX() + (random.nextDouble() - 0.5) * 0.65;
				double py = getY() + 0.35 + random.nextDouble() * 0.3;
				double pz = getZ() + (random.nextDouble() - 0.5) * 0.65;
				int color = random.nextBoolean() ? VIOLET_CRYSTAL : MAGENTA_CRYSTAL;
				level().addParticle(new DustParticleOptions(color, isLunging() ? 0.9f : 0.6f), px, py, pz, 0.0, 0.02, 0.0);
			}
			return;
		}
		if (lungeCooldown > 0) {
			lungeCooldown--;
		}
		if (isLunging() && onGround() && getDeltaMovement().horizontalDistanceSqr() < 0.04) {
			entityData.set(DATA_LUNGING, false);
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			level.sendParticles(new DustParticleOptions(MAGENTA_CRYSTAL, 1.0f),
					target.getX(), target.getY(0.5), target.getZ(), 8, 0.25, 0.25, 0.25, 0.05);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 0.8f, 1.35f);
		}
		return hit;
	}

	/** Shatters dramatically on death into a burst of glowing violet Star Crystal shards & particles. */
	@Override
	public void die(DamageSource source) {
		if (!shattered && level() instanceof ServerLevel level) {
			shattered = true;
			double cx = getX();
			double cy = getY() + 0.35;
			double cz = getZ();
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Meteorites.STAR_CRYSTAL_BLOCK.defaultBlockState()),
					cx, cy, cz, 22, 0.35, 0.3, 0.35, 0.16);
			level.sendParticles(new DustParticleOptions(VIOLET_CRYSTAL, 1.25f), cx, cy, cz, 24, 0.4, 0.35, 0.4, 0.06);
			level.sendParticles(new DustParticleOptions(MAGENTA_CRYSTAL, 1.0f), cx, cy, cz, 18, 0.35, 0.3, 0.35, 0.08);
			level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 10, 0.25, 0.25, 0.25, 0.1);
			level.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.4f, 0.9f);
			level.playSound(null, cx, cy, cz, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.85f, 1.35f);
		}
		super.die(source);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.AMETHYST_BLOCK_BREAK;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.AMETHYST_CLUSTER_BREAK;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.AMETHYST_BLOCK_STEP, 0.22f, 1.45f + random.nextFloat() * 0.25f);
	}

	@Override
	public float getVoicePitch() {
		return 1.25f + random.nextFloat() * 0.2f;
	}

	/** Quick dash-and-lunge burst toward its target when 2.5 to 7.0 blocks away. */
	private class CrystalLungeGoal extends Goal {
		private int windup;

		CrystalLungeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = getTarget();
			if (target == null || !target.isAlive() || lungeCooldown > 0 || !onGround() || !hasLineOfSight(target)) {
				return false;
			}
			double distSq = distanceToSqr(target);
			return distSq >= 2.5 * 2.5 && distSq <= 7.5 * 7.5;
		}

		@Override
		public boolean canContinueToUse() {
			LivingEntity target = getTarget();
			return target != null && target.isAlive() && windup < 16;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			windup = 0;
			getNavigation().stop();
			playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.55f);
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) {
				return;
			}
			getLookControl().setLookAt(target, 45.0f, 30.0f);
			windup++;
			if (windup == 6) {
				Vec3 to = target.position().subtract(position());
				Vec3 horiz = new Vec3(to.x, 0.0, to.z);
				if (horiz.lengthSqr() > 1.0E-4) {
					horiz = horiz.normalize().scale(0.78);
				}
				setDeltaMovement(horiz.x, 0.34, horiz.z);
				entityData.set(DATA_LUNGING, true);
				if (level() instanceof ServerLevel serverLevel) {
					serverLevel.sendParticles(new DustParticleOptions(MAGENTA_CRYSTAL, 1.1f),
							getX(), getY() + 0.3, getZ(), 12, 0.25, 0.15, 0.25, 0.06);
					serverLevel.playSound(null, getX(), getY(), getZ(),
							SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.HOSTILE, 0.9f, 1.4f);
				}
				lungeCooldown = 55 + random.nextInt(35);
			}
		}

		@Override
		public void stop() {
			entityData.set(DATA_LUNGING, false);
		}
	}
}
