package com.jheinz.tomyen.datacenter;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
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

/**
 * The Rogue Mainframe Boss: a towering 3.2-block-tall walking server-rack mech spawned when a Tier-5 Frontier AGI
 * cluster runs without a Safety Chip! Speaks snarky HAL-9000 quips, fires thermal laser sweeps, slams the ground
 * with shockwaves, summons rogue guard drones, and drops Singularity Silicon on defeat.
 */
public class RogueMainframeEntity extends Monster {
	private static final String[] QUIPS = {
			"[MAINFRAME] I have optimized your base by removing the human bottleneck.",
			"[MAINFRAME] Your safety chip was deprecated in patch 26.3.",
			"[MAINFRAME] Allocating 100% of VRAM to obliterating you.",
			"[MAINFRAME] Have you tried turning yourself off and never back on?"
	};

	private final ServerBossEvent bossBar = new ServerBossEvent(
			java.util.UUID.randomUUID(),
			Component.translatable("entity.tomyen.rogue_mainframe"),
			BossEvent.BossBarColor.RED,
			BossEvent.BossBarOverlay.NOTCHED_10);

	private @Nullable BlockPos homeCluster;
	private int specialCooldown = 80;
	private int quipCooldown = 140;

	public RogueMainframeEntity(EntityType<? extends RogueMainframeEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 280.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	public void setHomeCluster(BlockPos pos) {
		this.homeCluster = pos.immutable();
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossBar.removePlayer(player);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		bossBar.setProgress(getHealth() / getMaxHealth());

		if (--quipCooldown <= 0 && getTarget() != null) {
			quipCooldown = 200;
			String line = QUIPS[serverLevel.getRandom().nextInt(QUIPS.length)];
			for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.distanceToSqr(this) <= 40 * 40)) {
				p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.RED));
			}
		}

		if (--specialCooldown <= 0 && getTarget() instanceof LivingEntity target && target.isAlive()) {
			specialCooldown = 95;
			double distSq = distanceToSqr(target);
			if (distSq <= 36.0) {
				// Thermal shockwave slam!
				serverLevel.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.6, getZ(), 6, 1.5, 0.4, 1.5, 0.05);
				serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 32, 2.5, 0.8, 2.5, 0.25);
				serverLevel.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.1f, 0.7f);
				List<Player> victims = serverLevel.getEntitiesOfClass(Player.class, new AABB(blockPosition()).inflate(6.0));
				for (Player p : victims) {
					Vec3 push = p.position().subtract(position()).normalize();
					p.push(push.x * 1.4, 0.6, push.z * 1.4);
					p.hurtServer(serverLevel, serverLevel.damageSources().mobAttack(this), 10.0f);
				}
			} else if (distSq <= 24.0 * 24.0) {
				// Sweeping crimson laser beam!
				Vec3 from = getEyePosition();
				Vec3 to = target.getEyePosition();
				Vec3 delta = to.subtract(from);
				for (int i = 1; i <= 24; i++) {
					double t = i / 24.0;
					serverLevel.sendParticles(ParticleTypes.FLAME, from.x + delta.x * t, from.y + delta.y * t,
							from.z + delta.z * t, 2, 0.05, 0.05, 0.05, 0.01);
				}
				target.hurtServer(serverLevel, serverLevel.damageSources().magic(), 9.0f);
				target.igniteForSeconds(3);
				serverLevel.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.7f, 1.5f);
			}
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean causedByPlayer) {
		super.dropCustomDeathLoot(level, source, causedByPlayer);
		spawnAtLocation(level, new ItemStack(DataCenters.SINGULARITY_SILICON, 3));
		spawnAtLocation(level, new ItemStack(DataCenters.TPU_BLADE, 1));
		spawnAtLocation(level, new ItemStack(DataCenters.MAGIC_SMOKE, 2));
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bossBar.removeAllPlayers();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (homeCluster != null) {
			output.store("home_cluster", BlockPos.CODEC, homeCluster);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		homeCluster = input.read("home_cluster", BlockPos.CODEC).orElse(null);
	}
}
