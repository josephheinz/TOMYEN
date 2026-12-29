package com.jheinz.tomyen.datacenter;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hypnotizes hostile mobs inside its broadcast radius while linked to an active Data Center cluster.
 * Also acts as a long-range relay for Deepfake Holo-Masks!
 */
public class BrainrotTowerBlockEntity extends BlockEntity {
	private static final String[] BRAINROT_SPAM = {
			"WAIT FOR THE END!! (Part 47/99)",
			"TOP 10 SKIBIDI REDSTONE HACKS",
			"POV: YOU ARE A ZOMBIE OPTIMIZING SYNERGY",
			"FREE EMERALDS?? CLICK THE ANTENNA NOW"
	};

	public BrainrotTowerBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.BRAINROT_TOWER_ENTITY, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, BrainrotTowerBlockEntity tower) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 10 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = ClusterRegistry.nearest(serverLevel, pos, 48.0);
		boolean active = cluster != null && cluster.stats().isOnline();
		if (state.getValue(BrainrotTowerBlock.ACTIVE) != active) {
			level.setBlock(pos, state.setValue(BrainrotTowerBlock.ACTIVE, active), Block.UPDATE_ALL);
		}
		if (!active) {
			return;
		}

		ClusterStats stats = cluster.stats();
		double radius = 14.0 + stats.modelTier() * 4.0 + Math.min(10.0, stats.flops() / 20.0);
		Vec3 dish = new Vec3(pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5);

		List<Monster> mobs = serverLevel.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(radius),
				m -> !(m instanceof RogueMainframeEntity) && m.isAlive());
		for (Monster mob : mobs) {
			mob.setTarget(null);
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, false));
			mob.getLookControl().setLookAt(dish.x, dish.y + 1.5, dish.z);
			if (mob.distanceToSqr(dish) > 9.0) {
				mob.getNavigation().moveTo(dish.x, pos.getY(), dish.z, 0.75);
			} else {
				mob.getNavigation().stop();
			}
			if (serverLevel.getRandom().nextInt(3) == 0) {
				serverLevel.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(),
						2, 0.2, 0.1, 0.2, 0.01);
			}
		}

		// Overheating broadcast leak: blasts goofy brainrot popups onto nearby players too!
		if (stats.isHallucinating() && serverLevel.getGameTime() % 100 == 0) {
			for (ServerPlayer player : serverLevel.getPlayers(p -> p.blockPosition().distSqr(pos) <= 18 * 18)) {
				String line = BRAINROT_SPAM[serverLevel.getRandom().nextInt(BRAINROT_SPAM.length)];
				player.sendOverlayMessage(Component.literal("[5G LEAK] " + line).withStyle(ChatFormatting.LIGHT_PURPLE));
				player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, false, false));
			}
		}
	}
}
