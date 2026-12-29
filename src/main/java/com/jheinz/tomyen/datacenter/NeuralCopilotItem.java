package com.jheinz.tomyen.datacenter;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * AI Neuralink Combat Co-Pilot: keep active in your inventory while linked to your Data Center cluster for:
 * <ul>
 *   <li><b>Emergency Auto-Totem Shield</b> (AI Tier 2+, 500+ FLOPS): intercepts lethal blows with a cyan EMP shockwave!</li>
 *   <li><b>Tactical Weak-Point Prediction</b> (AI Tier 1+, 100+ FLOPS): +15%..+60% weapon damage + auto-highlight enemies!</li>
 *   <li><b>Auto-Projectile Interception</b> (AI Tier 3+, 2,000+ FLOPS): zaps incoming hostile arrows & fireballs mid-air!</li>
 *   <li><b>Auto-Stim Injection</b> (AI Tier 2+, 1,000+ FLOPS): auto-Regeneration II + Speed below 40% HP!</li>
 * </ul>
 */
public class NeuralCopilotItem extends Item {
	public NeuralCopilotItem(Properties properties) {
		super(properties);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return Boolean.TRUE.equals(stack.getOrDefault(DataCenters.COPILOT_ACTIVE, true));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
			boolean next = !stack.getOrDefault(DataCenters.COPILOT_ACTIVE, true);
			stack.set(DataCenters.COPILOT_ACTIVE, next);
			ClusterTerminalBlockEntity cluster = resolveClusterFor(sp, stack);
			String status = next
					? (cluster != null && cluster.stats().isOnline()
							? "ONLINE (" + cluster.stats().flops() + " FLOPS, AI Tier " + cluster.stats().modelTier() + ")"
							: "ACTIVE (Waiting for Cluster Link)")
					: "STANDBY";
			sp.sendOverlayMessage(Component.literal("AI Combat Co-Pilot: " + status)
					.withStyle(next ? ChatFormatting.AQUA : ChatFormatting.GRAY));
			serverLevel.playSound(null, sp.blockPosition(),
					next ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
					SoundSource.PLAYERS, 0.55f, next ? 1.7f : 0.9f);
		}
		return InteractionResult.SUCCESS;
	}

	/** Finds an active Co-Pilot in the player's inventory and returns its linked online Data Center cluster, if any. */
	public static @Nullable ClusterTerminalBlockEntity findActiveCluster(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(DataCenters.NEURAL_COPILOT) && stack.getOrDefault(DataCenters.COPILOT_ACTIVE, true)) {
				ClusterTerminalBlockEntity cluster = resolveClusterFor(player, stack);
				if (cluster != null && cluster.stats().isOnline() && !cluster.stats().isHallucinating()) {
					return cluster;
				}
			}
		}
		return null;
	}

	private static @Nullable ClusterTerminalBlockEntity resolveClusterFor(ServerPlayer player, ItemStack stack) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return null;
		}
		ClusterPos explicit = stack.get(DataCenters.LINKED_TERMINAL);
		if (explicit != null) {
			ClusterTerminalBlockEntity c = ClusterRegistry.resolve(serverLevel.getServer(), explicit);
			if (c != null) return c;
		}
		return ClusterRegistry.forPlayer(player);
	}
}
