package com.jheinz.tomyen.datacenter;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Swarm Command Remote: coordinates all your Compute Drones within 64 blocks!
 * Sneak + Right-Click cycles Swarm Mode (Roomba / Farmer / Ore Miner / Security Guard / Chunk Quarry).
 * Right-Click syncs all nearby drones to that mode and sets their work/quarry anchor!
 */
public class DroneControllerItem extends Item {
	public DroneControllerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (context.getLevel() instanceof ServerLevel serverLevel && context.getPlayer() instanceof ServerPlayer sp) {
			return handleCommand(serverLevel, sp, context.getItemInHand(), context.getClickedPos());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
			return handleCommand(serverLevel, sp, player.getItemInHand(hand), sp.blockPosition());
		}
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult handleCommand(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos anchor) {
		int mode = Math.floorMod(stack.getOrDefault(DataCenters.SCAN_MODE, ComputeDroneEntity.MODE_QUARRY), 5);
		if (player.isShiftKeyDown()) {
			mode = (mode + 1) % 5;
			stack.set(DataCenters.SCAN_MODE, mode);
			player.sendOverlayMessage(Component.literal("Swarm Command Mode: " + ComputeDroneEntity.modeLabel(mode))
					.withStyle(ChatFormatting.AQUA));
			level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
			return InteractionResult.SUCCESS;
		}

		List<ComputeDroneEntity> drones = level.getEntitiesOfClass(ComputeDroneEntity.class,
				new AABB(player.blockPosition()).inflate(64.0),
				d -> d.isAlive() && (d.ownerId() == null || d.ownerId().equals(player.getUUID())));
		if (drones.isEmpty()) {
			player.sendOverlayMessage(Component.literal("No Compute Drones within 64 blocks! Deploy drones first.")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.FAIL;
		}
		ClusterPos storageLink = stack.get(DataCenters.LINKED_STORAGE);
		ClusterPos clusterLink = stack.get(DataCenters.LINKED_TERMINAL);
		for (ComputeDroneEntity drone : drones) {
			drone.setMode(mode);
			drone.setPaperclipRogue(false);
			drone.setWorkAnchor(anchor);
			if (storageLink != null) {
				drone.setLinkedStorage(storageLink);
			}
			if (clusterLink != null) {
				drone.setLinkedCluster(clusterLink);
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, drone.getX(), drone.getY() + 0.5, drone.getZ(),
					10, 0.25, 0.25, 0.25, 0.08);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.5f);
		String extra = storageLink != null ? " -> Storage @ " + storageLink.pos().toShortString() : "";
		player.sendOverlayMessage(Component.literal("Synced " + drones.size() + " Drone(s) -> "
				+ ComputeDroneEntity.modeLabel(mode) + extra).withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}
}
