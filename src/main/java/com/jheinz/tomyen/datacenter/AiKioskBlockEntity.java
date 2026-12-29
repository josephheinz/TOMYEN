package com.jheinz.tomyen.datacenter;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Automated 24/7 Villager-replacement Kiosk implementing vanilla's {@link Merchant} interface directly.
 * Absorbs a nearby villager's offers (or uses built-in digital trade bundles) with infinite stock while online;
 * switches to absurd hallucinated deals when the linked Data Center overheats!
 */
public class AiKioskBlockEntity extends BlockEntity implements Merchant {
	private @Nullable ClusterPos linkedCluster;
	private @Nullable Player tradingPlayer;
	private MerchantOffers storedOffers = defaultOffers();
	private boolean hallucinating;
	private boolean online;

	public AiKioskBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.AI_KIOSK_ENTITY, pos, state);
	}

	public void setLinkedCluster(ClusterPos pos) {
		this.linkedCluster = pos;
		setChanged();
	}

	/** Absorbs a villager's trades ("AI Layoff") and stores them with unlimited stock. */
	public void absorbVillager(Villager villager) {
		MerchantOffers copied = new MerchantOffers();
		for (MerchantOffer offer : villager.getOffers()) {
			copied.add(new MerchantOffer(
					offer.getItemCostA(),
					offer.getItemCostB(),
					offer.getResult().copy(),
					0, 99999, offer.getXp(), 0.0f));
		}
		if (!copied.isEmpty()) {
			storedOffers = copied;
			setChanged();
		}
	}

	private static MerchantOffers defaultOffers() {
		MerchantOffers offers = new MerchantOffers();
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), Optional.empty(), new ItemStack(Items.COOKED_BEEF, 8), 0, 99999, 1, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), Optional.empty(), new ItemStack(Items.IRON_INGOT, 6), 0, 99999, 1, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.COAL, 16), Optional.empty(), new ItemStack(Items.EMERALD, 2), 0, 99999, 1, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), Optional.empty(), new ItemStack(DataCenters.SILICON_WAFER, 2), 0, 99999, 2, 0.0f));
		return offers;
	}

	private static MerchantOffers hallucinatedOffers() {
		MerchantOffers offers = new MerchantOffers();
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 64), Optional.empty(), new ItemStack(Items.DIRT, 1), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.ROTTEN_FLESH, 3), Optional.empty(), new ItemStack(Items.DIAMOND, 1), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), Optional.empty(), new ItemStack(DataCenters.CURSED_BREAD, 2), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.STICK, 1), Optional.empty(), new ItemStack(DataCenters.SIX_FINGERED_PAINTING, 1), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Items.GOLD_INGOT, 2), Optional.empty(), new ItemStack(DataCenters.EDIBLE_IRON_BOOTS, 1), 0, 99999, 0, 0.0f));
		return offers;
	}

	public void openTradeMenu(ServerPlayer player) {
		if (!online) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.offline")
					.withStyle(ChatFormatting.RED));
			return;
		}
		// Auto-layoff any adjacent villager within 3 blocks if still on default offers!
		if (level instanceof ServerLevel serverLevel) {
			List<Villager> nearby = serverLevel.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(3.0));
			if (!nearby.isEmpty() && storedOffers.size() <= 4) {
				Villager v = nearby.getFirst();
				if (!v.getOffers().isEmpty()) {
					absorbVillager(v);
					serverLevel.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 1.0, v.getZ(), 14, 0.3, 0.5, 0.3, 0.03);
					serverLevel.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0f, 0.8f);
					v.discard();
					player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.kiosk_laid_off")
							.withStyle(ChatFormatting.YELLOW));
				}
			}
		}
		setTradingPlayer(player);
		Component title = Component.translatable(hallucinating
				? "container.tomyen.ai_kiosk.hallucinating" : "container.tomyen.ai_kiosk");
		openTradingScreen(player, title, 5);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AiKioskBlockEntity kiosk) {
		if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) {
			return;
		}
		ClusterTerminalBlockEntity cluster = kiosk.linkedCluster != null
				? ClusterRegistry.resolve(serverLevel.getServer(), kiosk.linkedCluster)
				: ClusterRegistry.nearest(serverLevel, pos, 48.0);
		kiosk.online = cluster != null && cluster.stats().isOnline();
		kiosk.hallucinating = kiosk.online && cluster.stats().isHallucinating();
		if (state.getValue(AiKioskBlock.ONLINE) != kiosk.online || state.getValue(AiKioskBlock.GLITCH) != kiosk.hallucinating) {
			level.setBlock(pos, state.setValue(AiKioskBlock.ONLINE, kiosk.online)
					.setValue(AiKioskBlock.GLITCH, kiosk.hallucinating), Block.UPDATE_ALL);
		}
	}

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		this.tradingPlayer = player;
	}

	@Override
	public @Nullable Player getTradingPlayer() {
		return tradingPlayer;
	}

	@Override
	public MerchantOffers getOffers() {
		return hallucinating ? hallucinatedOffers() : storedOffers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		this.storedOffers = offers;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		if (level != null) {
			level.playSound(null, worldPosition, hallucinating ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.EXPERIENCE_ORB_PICKUP,
					SoundSource.BLOCKS, 0.7f, hallucinating ? 1.7f : 1.2f);
		}
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean isClientSide() {
		return level != null && level.isClientSide();
	}

	@Override
	public boolean stillValid(Player player) {
		return !isRemoved() && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
				worldPosition.getZ() + 0.5) <= 64.0;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.read("linked", ClusterPos.CODEC).ifPresent(pos -> linkedCluster = pos);
		input.read("offers", MerchantOffers.CODEC).ifPresent(offers -> storedOffers = offers);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (linkedCluster != null) {
			output.store("linked", ClusterPos.CODEC, linkedCluster);
		}
		output.store("offers", MerchantOffers.CODEC, storedOffers);
	}
}
