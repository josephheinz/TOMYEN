package com.jheinz.tomyen.arsenal.techb;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import com.jheinz.tomyen.bank.VaultContainer;
import com.jheinz.tomyen.bank.VaultMenu;
import com.jheinz.tomyen.bank.Vaults;
import com.jheinz.tomyen.datacenter.ClusterPos;
import com.jheinz.tomyen.datacenter.DataCenters;
import com.jheinz.tomyen.datacenter.StorageCoreBlockEntity;
import com.jheinz.tomyen.datacenter.StorageCoreMenu;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Pocket Vault Relay: handheld slate-and-brass Data Center transceiver with a floating emerald hologram.
 * <ul>
 *   <li><b>Right-Click</b>: opens your personal Bank Vault ({@link VaultMenu}) from anywhere — OR opens your linked
 *       {@link StorageCoreBlockEntity} remotely if linked &amp; loaded!</li>
 *   <li><b>Shift+Right-Click on Storage Core</b>: links the relay to that Storage Core (Shift+Click an ATM to unlink).</li>
 *   <li><b>Shift+Right-Click in air</b>: always opens your personal Bank Vault directly even while linked to a Storage Core.</li>
 * </ul>
 */
public class PocketVaultRelayItem extends Item implements SkyblockTooltip.SkyblockItem {
	@Override
	public String skyblockCategory() {
		return "GADGET";
	}
	private static final Component VAULT_TITLE = Component.translatable("container.tomyen.bank_vault");
	private static final int COOLDOWN_TICKS = 20;
	private static final DustParticleOptions HOLO_CYAN = new DustParticleOptions(0x36F0A8, 1.0f);

	public PocketVaultRelayItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
			ClusterPos linked = stack.get(DataCenters.LINKED_STORAGE);
			boolean openedStorage = false;

			if (linked != null && !sp.isShiftKeyDown()) {
				ServerLevel targetDim = serverLevel.getServer().getLevel(linked.dimension());
				BlockPos corePos = linked.pos();
				if (targetDim != null && targetDim.isLoaded(corePos)
						&& targetDim.getBlockEntity(corePos) instanceof StorageCoreBlockEntity core) {
					if (core.isOnline()) {
						sp.openMenu(new SimpleMenuProvider((containerId, inv, user) -> new StorageCoreMenu(containerId, inv, core) {
							@Override
							public boolean stillValid(Player p) {
								return !core.isRemoved() && core.isOnline();
							}
						}, core.getDisplayName()));
						emitHoloFX(serverLevel, sp);
						openedStorage = true;
					} else {
						sp.sendOverlayMessage(Component.translatable("message.tomyen.pocket_vault_relay.core_offline")
								.withStyle(ChatFormatting.YELLOW));
					}
				} else {
					sp.sendOverlayMessage(Component.translatable("message.tomyen.pocket_vault_relay.core_unloaded")
							.withStyle(ChatFormatting.YELLOW));
				}
			}

			if (!openedStorage) {
				VaultContainer vault = Vaults.of(sp);
				sp.openMenu(new SimpleMenuProvider((containerId, inv, user) ->
						new VaultMenu(containerId, inv, vault, ContainerLevelAccess.NULL), VAULT_TITLE));
				emitHoloFX(serverLevel, sp);
			}
		}
		player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	private static void emitHoloFX(ServerLevel level, ServerPlayer player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.PLAYERS, 0.65f, 1.3f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55f, 1.55f);
		level.sendParticles(HOLO_CYAN, player.getX(), player.getY(0.6), player.getZ(),
				14, 0.35, 0.45, 0.35, 0.04);
		level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.75), player.getZ(),
				6, 0.25, 0.3, 0.25, 0.03);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		ClusterPos linked = stack.get(DataCenters.LINKED_STORAGE);
		if (linked != null) {
			SkyblockTooltip.status(tooltip, "Linked Core", linked.pos().toShortString(), ChatFormatting.AQUA);
		} else {
			SkyblockTooltip.status(tooltip, "Mode", "Remote Bank Vault", ChatFormatting.GREEN);
		}
		tooltip.accept(Component.empty());
		SkyblockTooltip.ability(tooltip, "Remote Vault", "RIGHT CLICK");
		SkyblockTooltip.line(tooltip, "Open your linked ", SkyblockTooltip.hl("Storage Core", ChatFormatting.AQUA),
				" or Bank Vault from anywhere. Shift+Click a Core to link.");
		SkyblockTooltip.cooldown(tooltip, "1s");
	}
}
