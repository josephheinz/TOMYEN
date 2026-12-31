package com.jheinz.tomyen.mobs.machines;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rust Crawler: dog-sized oxidized copper and rusted iron mechanical scrap spider with exposed brass gears on its
 * abdomen, 6 jointed legs, and a glowing amber optic eye. Hunts nearby dropped items, snatches one into its front
 * mandibles, and scuttles away from players. Drops its carried item plus guaranteed Tech Scrap and nuggets on death.
 */
public class RustCrawler extends Monster {
	private static final double ITEM_SEARCH_RANGE = 14.0;
	private static final double FLEE_RANGE = 14.0;
	private static final double CROWD_RADIUS = 48.0;
	private static final int CROWD_LIMIT = 8;

	private static final EntityDataAccessor<ItemStack> DATA_CARRIED = SynchedEntityData.defineId(RustCrawler.class,
			EntityDataSerializers.ITEM_STACK);

	public RustCrawler(EntityType<? extends RustCrawler> type, Level level) {
		super(type, level);
		xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.ARMOR, 3.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.ATTACK_DAMAGE, 3.5)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CARRIED, ItemStack.EMPTY);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new ScavengeAndFleeGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.85));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));

		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				(target, level) -> carried().isEmpty()));
	}

	public static boolean checkRustCrawlerSpawnRules(EntityType<RustCrawler> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (!checkMonsterSpawnRules(type, level, reason, pos, random)) {
			return false;
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return true;
		}
		return level.getEntitiesOfClass(RustCrawler.class, new AABB(pos).inflate(CROWD_RADIUS)).size() < CROWD_LIMIT;
	}

	public ItemStack carried() {
		return entityData.get(DATA_CARRIED);
	}

	public void setCarried(ItemStack stack) {
		entityData.set(DATA_CARRIED, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		// Never despawn while carrying a stolen item!
		return carried().isEmpty() && super.removeWhenFarAway(distanceSq);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		ItemStack stack = carried();
		if (!stack.isEmpty()) {
			output.store("Carried", ItemStack.CODEC, stack);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		Optional<ItemStack> stack = input.read("Carried", ItemStack.CODEC);
		setCarried(stack.orElse(ItemStack.EMPTY));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && isAlive() && random.nextInt(32) == 0) {
			level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getY() + 0.3, getRandomZ(0.5), 0.0, 0.02, 0.0);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		ItemStack stolen = carried();
		if (!stolen.isEmpty()) {
			spawnAtLocation(level, stolen.copy());
			setCarried(ItemStack.EMPTY);
		}
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.COPPER_GRATE_STEP;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 130;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.COPPER_BREAK;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.COPPER_STEP, 0.35f, 1.45f + random.nextFloat() * 0.2f);
	}

	@Override
	public float getVoicePitch() {
		return 1.55f + random.nextFloat() * 0.25f;
	}

	/**
	 * Hunts nearby dropped items, snatches one in its mandibles, and scuttles away from players while holding it.
	 */
	private static final class ScavengeAndFleeGoal extends Goal {
		private final RustCrawler crawler;
		private @Nullable ItemEntity targetItem;
		private @Nullable Player fleeFrom;
		private int repathCooldown;

		ScavengeAndFleeGoal(RustCrawler crawler) {
			this.crawler = crawler;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (!crawler.carried().isEmpty()) {
				fleeFrom = crawler.level().getNearestPlayer(crawler, FLEE_RANGE);
				return fleeFrom != null && !fleeFrom.isCreative() && !fleeFrom.isSpectator();
			}
			targetItem = findNearestItem();
			return targetItem != null;
		}

		@Override
		public boolean canContinueToUse() {
			if (!crawler.carried().isEmpty()) {
				return fleeFrom != null && fleeFrom.isAlive() && !fleeFrom.isCreative() && !fleeFrom.isSpectator()
						&& crawler.distanceToSqr(fleeFrom) < (FLEE_RANGE + 4.0) * (FLEE_RANGE + 4.0);
			}
			return targetItem != null && targetItem.isAlive() && !targetItem.getItem().isEmpty()
					&& crawler.distanceToSqr(targetItem) < (ITEM_SEARCH_RANGE + 3.0) * (ITEM_SEARCH_RANGE + 3.0);
		}

		@Override
		public void start() {
			repathCooldown = 0;
			if (!crawler.carried().isEmpty()) {
				crawler.setTarget(null);
			}
		}

		@Override
		public void stop() {
			targetItem = null;
			fleeFrom = null;
		}

		@Override
		public void tick() {
			if (!crawler.carried().isEmpty()) {
				if (fleeFrom == null) {
					return;
				}
				crawler.setTarget(null);
				if (--repathCooldown <= 0 || crawler.getNavigation().isDone()) {
					Vec3 away = DefaultRandomPos.getPosAway(crawler, 14, 5, fleeFrom.position());
					if (away != null) {
						crawler.getNavigation().moveTo(away.x, away.y, away.z, 1.45);
					}
					repathCooldown = 14;
				}
				return;
			}

			if (targetItem == null || !targetItem.isAlive() || targetItem.getItem().isEmpty()) {
				return;
			}
			crawler.getLookControl().setLookAt(targetItem, 30.0f, 30.0f);
			if (--repathCooldown <= 0) {
				crawler.getNavigation().moveTo(targetItem, 1.35);
				repathCooldown = 6;
			}
			if (crawler.distanceToSqr(targetItem) <= 1.8 * 1.8) {
				ItemStack stack = targetItem.getItem();
				ItemStack grabbed = stack.split(1);
				if (!grabbed.isEmpty()) {
					crawler.setCarried(grabbed);
					crawler.playSound(SoundEvents.COPPER_BULB_TURN_ON, 0.8f, 1.5f);
					if (crawler.level() instanceof ServerLevel serverLevel) {
						serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, targetItem.getX(), targetItem.getY() + 0.15,
								targetItem.getZ(), 6, 0.15, 0.15, 0.15, 0.04);
					}
					if (stack.isEmpty()) {
						targetItem.discard();
					} else {
						targetItem.setItem(stack);
					}
				}
				targetItem = null;
				fleeFrom = crawler.level().getNearestPlayer(crawler, FLEE_RANGE);
			}
		}

		private @Nullable ItemEntity findNearestItem() {
			List<ItemEntity> items = crawler.level().getEntitiesOfClass(ItemEntity.class,
					crawler.getBoundingBox().inflate(ITEM_SEARCH_RANGE, 4.0, ITEM_SEARCH_RANGE),
					e -> e.isAlive() && !e.getItem().isEmpty() && e.getAge() >= 10);
			return items.stream().min(Comparator.comparingDouble(crawler::distanceToSqr)).orElse(null);
		}
	}
}
