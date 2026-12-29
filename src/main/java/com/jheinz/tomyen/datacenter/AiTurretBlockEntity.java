package com.jheinz.tomyen.datacenter;

import java.util.Comparator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tracks and zaps threats in range; hallucinates passive animals as "Class-A Threats" when the cluster overheats. */
public class AiTurretBlockEntity extends BlockEntity {
	private int cooldown;
	private float yaw;

	public AiTurretBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.AI_TURRET_ENTITY, pos, state);
	}

	public float yaw() {
		return yaw;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AiTurretBlockEntity turret) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (turret.cooldown > 0) {
			turret.cooldown--;
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 48.0);
		if (cluster == null || !cluster.stats().isOnline()) {
			if (state.getValue(AiTurretBlock.FIRING)) {
				level.setBlock(pos, state.setValue(AiTurretBlock.FIRING, false), Block.UPDATE_ALL);
			}
			return;
		}

		ClusterStats stats = cluster.stats();
		double range = 16.0 + stats.modelTier() * 3.0;
		Vec3 origin = new Vec3(pos.getX() + 0.5, pos.getY() + 0.78, pos.getZ() + 0.5);

		LivingEntity target = null;
		boolean falsePositive = false;

		List<Monster> hostiles = serverLevel.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(range),
				m -> m.isAlive() && !m.isInvisible());
		if (!hostiles.isEmpty()) {
			hostiles.sort(Comparator.comparingDouble(m -> m.distanceToSqr(origin)));
			target = hostiles.getFirst();
		} else if (stats.isHallucinating() && serverLevel.getRandom().nextInt(3) == 0) {
			// Overheated camera flags passing chickens/cows/dogs as Class-A threats!
			List<Animal> animals = serverLevel.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(14.0), LivingEntity::isAlive);
			if (!animals.isEmpty()) {
				target = animals.get(serverLevel.getRandom().nextInt(animals.size()));
				falsePositive = true;
			}
		}

		if (target == null) {
			if (state.getValue(AiTurretBlock.FIRING)) {
				level.setBlock(pos, state.setValue(AiTurretBlock.FIRING, false), Block.UPDATE_ALL);
			}
			turret.cooldown = 10;
			return;
		}

		// Fire laser beam particles & damage!
		Vec3 aim = target.getEyePosition();
		Vec3 delta = aim.subtract(origin);
		turret.yaw = (float) Math.atan2(delta.z, delta.x);
		int steps = Math.max(6, (int) (delta.length() * 2.5));
		for (int i = 1; i <= steps; i++) {
			double t = (double) i / steps;
			serverLevel.sendParticles(falsePositive ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK,
					origin.x + delta.x * t, origin.y + delta.y * t, origin.z + delta.z * t,
					1, 0.0, 0.0, 0.0, 0.0);
		}

		float dmg = falsePositive ? 0.5f : (3.0f + stats.modelTier() * 1.5f);
		target.hurtServer(serverLevel, serverLevel.damageSources().magic(), dmg);
		serverLevel.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.55f, falsePositive ? 1.8f : 1.35f);

		if (falsePositive) {
			for (ServerPlayer p : serverLevel.getPlayers(pl -> pl.blockPosition().distSqr(pos) <= 24 * 24)) {
				p.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.turret_hallucinate",
						target.getDisplayName()).withStyle(ChatFormatting.RED));
			}
		}

		if (!state.getValue(AiTurretBlock.FIRING)) {
			level.setBlock(pos, state.setValue(AiTurretBlock.FIRING, true), Block.UPDATE_ALL);
		}
		turret.cooldown = Math.max(6, 22 - stats.modelTier() * 3);
	}
}
