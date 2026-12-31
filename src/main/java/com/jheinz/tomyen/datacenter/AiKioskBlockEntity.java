package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.alien.Aliens;
import com.jheinz.tomyen.blueprint.Blueprints;
import com.jheinz.tomyen.casino.Casinos;
import com.jheinz.tomyen.fishing.Fishing;
import com.jheinz.tomyen.meteorite.Meteorites;
import com.jheinz.tomyen.voidsteel.Voidsteel;

/**
 * Automated 24/7 Villager-replacement Kiosk implementing vanilla's {@link Merchant} interface directly.
 * Absorbs a nearby villager's soul (profession, biome type, level, XP, and trades) with infinite stock,
 * leveling up authentically from Novice (1) to Master (5) as you trade with it!
 * Switches to absurd hallucinated deals when the linked Data Center overheats.
 */
public class AiKioskBlockEntity extends BlockEntity implements Merchant {
	private @Nullable ClusterPos linkedCluster;
	private @Nullable Player tradingPlayer;
	private MerchantOffers storedOffers = defaultOffers();
	private @Nullable VillagerData absorbedVillager;
	private int villagerXp;
	private boolean hallucinating;
	private boolean online;

	public AiKioskBlockEntity(BlockPos pos, BlockState state) {
		super(DataCenters.AI_KIOSK_ENTITY, pos, state);
	}

	public void setLinkedCluster(ClusterPos pos) {
		this.linkedCluster = pos;
		setChanged();
	}

	/** Absorbs a villager's soul (profession, biome, level, XP, and current trades) with unlimited stock! */
	public void absorbVillager(Villager villager) {
		MerchantOffers copied = new MerchantOffers();
		for (MerchantOffer offer : villager.getOffers()) {
			copied.add(infiniteOffer(offer));
		}
		if (!copied.isEmpty()) {
			storedOffers = copied;
			absorbedVillager = villager.getVillagerData();
			villagerXp = villager.getVillagerXp();
			setChanged();
		}
	}

	private static MerchantOffer infiniteOffer(MerchantOffer offer) {
		return new MerchantOffer(
				offer.getItemCostA(),
				offer.getItemCostB(),
				offer.getResult().copy(),
				0, 99999, Math.max(1, offer.getXp()), 0.0f);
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
		// Auto-layoff (soul-absorb!) an adjacent villager within 3 blocks if this kiosk hasn't claimed a soul yet!
		if (level instanceof ServerLevel serverLevel && absorbedVillager == null) {
			List<Villager> nearby = serverLevel.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(3.0));
			for (Villager v : nearby) {
				if (!v.getOffers().isEmpty()) {
					absorbVillager(v);
					serverLevel.sendParticles(ParticleTypes.SOUL, v.getX(), v.getY() + 1.0, v.getZ(), 16, 0.25, 0.45, 0.25, 0.04);
					serverLevel.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 1.0, v.getZ(), 12, 0.3, 0.5, 0.3, 0.03);
					serverLevel.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9f, 0.8f);
					serverLevel.playSound(null, worldPosition, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.0f, 1.1f);
					v.discard();
					player.sendSystemMessage(Component.translatable("message.tomyen.datacenter.kiosk_laid_off")
							.withStyle(ChatFormatting.YELLOW));
					break;
				}
			}
		}
		setTradingPlayer(player);
		Component title = buildTitle();
		openTradingScreen(player, title, currentLevel());
	}

	/**
	 * Opens the High-Roller Casino Chip Exchange without touching the kiosk's emerald/villager trades or leveling.
	 */
	public void openChipExchangeMenu(ServerPlayer player) {
		if (!online) {
			player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.offline")
					.withStyle(ChatFormatting.RED));
			return;
		}
		ChipExchangeMerchant exchange = new ChipExchangeMerchant(this, chipExchangeOffers());
		exchange.setTradingPlayer(player);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.35f);
		}
		player.sendOverlayMessage(Component.translatable("message.tomyen.datacenter.chip_exchange_open")
				.withStyle(ChatFormatting.GOLD));
		exchange.openTradingScreen(player, Component.translatable("container.tomyen.ai_kiosk.chip_exchange"), 5);
	}

	private static MerchantOffers chipExchangeOffers() {
		MerchantOffers offers = new MerchantOffers();
		// Encrypted Data Drives (feeds directly into Cluster Terminal decryption!)
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_100, 1), Optional.empty(),
				new ItemStack(DataCenters.ENCRYPTED_DATA_DRIVE, 1), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_100, 2), Optional.of(new ItemCost(Casinos.CHIP_25, 2)),
				new ItemStack(DataCenters.ENCRYPTED_DATA_DRIVE, 3), 0, 99999, 0, 0.0f));
		// Trophy Fishing Bait
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_25, 1), Optional.empty(),
				new ItemStack(Fishing.STAR_BAIT, 6), 0, 99999, 0, 0.0f));
		// Rare Cosmic & Industrial Materials
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_25, 2), Optional.empty(),
				new ItemStack(Aliens.ALIEN_ALLOY, 4), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_100, 1), Optional.empty(),
				new ItemStack(Meteorites.STAR_CRYSTAL_SHARD, 4), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_500, 1), Optional.empty(),
				new ItemStack(Voidsteel.VOID_FLUX, 4), 0, 99999, 0, 0.0f));
		// Blueprint & High-Tier Tech Hardware
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_100, 1), Optional.empty(),
				Blueprints.stack(Blueprints.SUPPRESSOR), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_500, 1), Optional.empty(),
				new ItemStack(DataCenters.GPU_BLADE, 1), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_1000, 1), Optional.empty(),
				new ItemStack(DataCenters.SINGULARITY_SILICON, 2), 0, 99999, 0, 0.0f));
		offers.add(new MerchantOffer(new ItemCost(Casinos.CHIP_5000, 1), Optional.empty(),
				new ItemStack(DataCenters.FRONTIER_CORE, 1), 0, 99999, 0, 0.0f));
		return offers;
	}

	/** Isolated Merchant proxy for the High-Roller Chip Exchange so villager XP/trades stay 100% intact. */
	private static final class ChipExchangeMerchant implements Merchant {
		private final AiKioskBlockEntity kiosk;
		private MerchantOffers offers;
		private @Nullable Player customer;

		ChipExchangeMerchant(AiKioskBlockEntity kiosk, MerchantOffers offers) {
			this.kiosk = kiosk;
			this.offers = offers;
		}

		@Override
		public void setTradingPlayer(@Nullable Player player) {
			this.customer = player;
		}

		@Override
		public @Nullable Player getTradingPlayer() {
			return customer;
		}

		@Override
		public MerchantOffers getOffers() {
			return offers;
		}

		@Override
		public void overrideOffers(MerchantOffers offers) {
			this.offers = offers;
		}

		@Override
		public void notifyTrade(MerchantOffer offer) {
			if (kiosk.level instanceof ServerLevel sl) {
				sl.playSound(null, kiosk.worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.45f);
				sl.sendParticles(ParticleTypes.END_ROD,
						kiosk.worldPosition.getX() + 0.5, kiosk.worldPosition.getY() + 1.15, kiosk.worldPosition.getZ() + 0.5,
						8, 0.25, 0.25, 0.25, 0.04);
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
			return SoundEvents.AMETHYST_BLOCK_CHIME;
		}

		@Override
		public boolean isClientSide() {
			return kiosk.isClientSide();
		}

		@Override
		public boolean stillValid(Player player) {
			return kiosk.stillValid(player);
		}
	}

	private Component buildTitle() {
		if (hallucinating) {
			return Component.translatable("container.tomyen.ai_kiosk.hallucinating");
		}
		if (absorbedVillager != null) {
			Component profName = absorbedVillager.profession().value().name();
			return Component.literal("AI Kiosk — ").append(profName);
		}
		return Component.translatable("container.tomyen.ai_kiosk");
	}

	private int currentLevel() {
		return absorbedVillager != null ? absorbedVillager.level() : 5;
	}

	/** Generates authentic vanilla/datapack trades for {@code data.level()} using the absorbed villager's profession & biome! */
	private void unlockTradesForLevel(ServerLevel serverLevel, VillagerData data) {
		VillagerProfession profession = data.profession().value();
		ResourceKey<TradeSet> tradeSetKey = profession.getTrades(data.level());
		if (tradeSetKey == null) return;

		Optional<TradeSet> optSet = serverLevel.registryAccess()
				.lookupOrThrow(Registries.TRADE_SET)
				.getOptional(tradeSetKey);
		if (optSet.isEmpty()) return;
		TradeSet tradeSet = optSet.get();

		// Unspawned proxy Villager carrying the absorbed soul's exact VillagerData & block position for LootContext!
		Villager soulProxy = new Villager(EntityTypes.VILLAGER, serverLevel);
		soulProxy.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
		soulProxy.setVillagerData(data);

		LootParams params = new LootParams.Builder(serverLevel)
				.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
				.withParameter(LootContextParams.THIS_ENTITY, soulProxy)
				.withParameter(LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED, Unit.INSTANCE)
				.create(LootContextParamSets.VILLAGER_TRADE);
		LootContext ctx = new LootContext.Builder(params).create(tradeSet.randomSequence());

		int wanted = tradeSet.calculateNumberOfTrades(ctx);
		List<Holder<VillagerTrade>> pool = new ArrayList<>();
		for (Holder<VillagerTrade> holder : tradeSet.trades()) {
			pool.add(holder);
		}
		boolean allowDupes = tradeSet.allowDuplicates();
		int added = 0;
		int guard = 0;
		while (added < wanted && !pool.isEmpty() && guard < 32) {
			guard++;
			int idx = ctx.getRandom().nextInt(pool.size());
			Holder<VillagerTrade> chosen = allowDupes ? pool.get(idx) : pool.remove(idx);
			MerchantOffer offer = chosen.value().getOffer(ctx);
			if (offer != null) {
				storedOffers.add(infiniteOffer(offer));
				added++;
			}
		}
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
		if (!(level instanceof ServerLevel serverLevel)) return;

		boolean leveledUp = false;
		if (!hallucinating && absorbedVillager != null) {
			int xpGain = Math.max(1, offer.getXp());
			villagerXp += xpGain;

			while (VillagerData.canLevelUp(absorbedVillager.level())
					&& villagerXp >= VillagerData.getMaxXpPerLevel(absorbedVillager.level())) {
				absorbedVillager = absorbedVillager.withLevel(absorbedVillager.level() + 1);
				unlockTradesForLevel(serverLevel, absorbedVillager);
				leveledUp = true;
			}
			setChanged();

			// Push live XP bar & newly unlocked trades immediately into the open Merchant screen!
			if (tradingPlayer instanceof ServerPlayer sp && sp.containerMenu != null) {
				sp.sendMerchantOffers(sp.containerMenu.containerId, getOffers(), currentLevel(), villagerXp, showProgressBar(), canRestock());
			}
		}

		if (leveledUp) {
			serverLevel.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 1.35f);
			serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
					worldPosition.getX() + 0.5, worldPosition.getY() + 1.15, worldPosition.getZ() + 0.5,
					16, 0.35, 0.3, 0.35, 0.04);
			serverLevel.sendParticles(ParticleTypes.SOUL,
					worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
					6, 0.25, 0.25, 0.25, 0.03);
		} else {
			serverLevel.playSound(null, worldPosition,
					hallucinating ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.EXPERIENCE_ORB_PICKUP,
					SoundSource.BLOCKS, 0.7f, hallucinating ? 1.7f : 1.2f);
		}
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return hallucinating ? 0 : villagerXp;
	}

	@Override
	public void overrideXp(int xp) {
		this.villagerXp = xp;
	}

	@Override
	public boolean showProgressBar() {
		return !hallucinating && absorbedVillager != null;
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
		input.read("villager_data", VillagerData.CODEC).ifPresent(vd -> absorbedVillager = vd);
		villagerXp = input.getIntOr("villager_xp", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (linkedCluster != null) {
			output.store("linked", ClusterPos.CODEC, linkedCluster);
		}
		output.store("offers", MerchantOffers.CODEC, storedOffers);
		if (absorbedVillager != null) {
			output.store("villager_data", VillagerData.CODEC, absorbedVillager);
		}
		output.putInt("villager_xp", villagerXp);
	}
}
