package com.jheinz.tomyen.casino;

import java.util.Set;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.datacenter.AiKioskBlockEntity;
import com.jheinz.tomyen.datacenter.DataCenters;

/**
 * TOMYEN Diegetic Casino: 100% in-world tabletop Roulette, Blackjack, and Craps with physical 3D chips
 * (1:1 Emerald conversion via the Cashier Cage or crafting), zero GUIs!
 */
public final class Casinos {
	/** C2S payload sent when right-clicking a tall physical 3D chip stack extending into air above a table. */
	public record ChipStackClickPayload(BlockPos masterPos, int denomIdx) implements CustomPacketPayload {
		public static final Type<ChipStackClickPayload> TYPE = new Type<>(MyMod.id("casino_chip_stack_click"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChipStackClickPayload> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, ChipStackClickPayload::masterPos,
				ByteBufCodecs.VAR_INT, ChipStackClickPayload::denomIdx,
				ChipStackClickPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// --- Blocks ------------------------------------------------------------------------------------------------
	public static final Block CHIP_CAGE = block("chip_cage", ChipCageBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3.0f, 6.0f).sound(SoundType.WOOD)
					.noOcclusion().lightLevel(s -> 7));

	public static final Block ROULETTE_TABLE = block("roulette_table", RouletteTableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f, 5.0f).sound(SoundType.WOOD)
					.noOcclusion());

	public static final Block BLACKJACK_TABLE = block("blackjack_table", BlackjackTableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f, 5.0f).sound(SoundType.WOOD)
					.noOcclusion());

	public static final Block CRAPS_TABLE = block("craps_table", CrapsTableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f, 5.0f).sound(SoundType.WOOD)
					.noOcclusion());

	public static final Block TABLE_PART = blockOnly("casino_table_part", CasinoTablePartBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f, 5.0f).sound(SoundType.WOOD)
					.noOcclusion());

	public static final Block CHIP_STACK = blockOnly("chip_stack", ChipStackBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(0.25f, 1.0f).sound(SoundType.AMETHYST)
					.noOcclusion());

	// --- Block Entities ----------------------------------------------------------------------------------------
	public static final BlockEntityType<RouletteTableBlockEntity> ROULETTE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("roulette_table"),
			new BlockEntityType<>(RouletteTableBlockEntity::new, Set.of(ROULETTE_TABLE)));

	public static final BlockEntityType<BlackjackTableBlockEntity> BLACKJACK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("blackjack_table"),
			new BlockEntityType<>(BlackjackTableBlockEntity::new, Set.of(BLACKJACK_TABLE)));

	public static final BlockEntityType<CrapsTableBlockEntity> CRAPS_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("craps_table"),
			new BlockEntityType<>(CrapsTableBlockEntity::new, Set.of(CRAPS_TABLE)));

	public static final BlockEntityType<ChipStackBlockEntity> CHIP_STACK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("chip_stack"),
			new BlockEntityType<>(ChipStackBlockEntity::new, Set.of(CHIP_STACK)));

	// --- Menus -------------------------------------------------------------------------------------------------
	public static final MenuType<ChipCageMenu> CHIP_CAGE_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("chip_cage"),
			new MenuType<>(ChipCageMenu::new, FeatureFlags.VANILLA_SET));

	// --- Casino Chips (1:1 Emerald value: $1, $5, $25, $100, $500, $1K, $5K!) ----------------------------------
	public static final Item CHIP_1 = registerItem("casino_chip_1",
			p -> new CasinoChipItem(1, 0xF2F2F5, p), new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
	public static final Item CHIP_5 = registerItem("casino_chip_5",
			p -> new CasinoChipItem(5, 0xE03030, p), new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
	public static final Item CHIP_25 = registerItem("casino_chip_25",
			p -> new CasinoChipItem(25, 0x22B855, p), new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON));
	public static final Item CHIP_100 = registerItem("casino_chip_100",
			p -> new CasinoChipItem(100, 0x1E1E28, p), new Item.Properties().stacksTo(64).rarity(Rarity.RARE));
	public static final Item CHIP_500 = registerItem("casino_chip_500",
			p -> new CasinoChipItem(500, 0x8C38D8, p), new Item.Properties().stacksTo(64).rarity(Rarity.RARE));
	public static final Item CHIP_1000 = registerItem("casino_chip_1000",
			p -> new CasinoChipItem(1000, 0xF0B828, p), new Item.Properties().stacksTo(64).rarity(Rarity.EPIC));
	public static final Item CHIP_5000 = registerItem("casino_chip_5000",
			p -> new CasinoChipItem(5000, 0x28D4E6, p), new Item.Properties().stacksTo(64).rarity(Rarity.EPIC));

	// --- Creative Tab ------------------------------------------------------------------------------------------
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MyMod.id("casino"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.tomyen.casino"))
					.icon(() -> new ItemStack(CHIP_1000))
					.displayItems((params, out) -> {
						out.accept(CHIP_CAGE);
						out.accept(ROULETTE_TABLE);
						out.accept(BLACKJACK_TABLE);
						out.accept(CRAPS_TABLE);
						out.accept(CHIP_1);
						out.accept(CHIP_5);
						out.accept(CHIP_25);
						out.accept(CHIP_100);
						out.accept(CHIP_500);
						out.accept(CHIP_1000);
						out.accept(CHIP_5000);
					})
					.build());

	private Casinos() {
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	private static Block blockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		CasinoMultiplayerTest.initialize();
		// 1. C2S packet for clicking tall physical 3D chip stacks extending into air above the table
		PayloadTypeRegistry.serverboundPlay().register(ChipStackClickPayload.TYPE, ChipStackClickPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChipStackClickPayload.TYPE, (payload, context) -> {
			ServerPlayer sp = context.player();
			if (sp.isSpectator()) return;
			BlockPos pos = payload.masterPos();
			if (sp.getEyePosition().distanceToSqr(pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0) > 49.0) {
				return;
			}
			if (sp.level().getBlockEntity(pos) instanceof DiegeticTableBlockEntity table) {
				table.onPhysicalChipStackClick(sp, sp.getMainHandItem(), payload.denomIdx());
			}
		});

		// 2. Intercept BOTH physical 3D chip stack clicks AND Shift+Right-Click on tables/cashier BEFORE vanilla skips blocks!
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);

			// Priority A: Did the player's eye ray hit a physical 3D chip stack in front of the block?
			double blockDist = hit.getLocation().distanceTo(player.getEyePosition());
			CasinoChipLayout.StackHit chipHit = CasinoChipLayout.raycastRailStacks(player, level, blockDist + 0.08);
			if (chipHit != null) {
				if (!level.isClientSide() && player instanceof ServerPlayer sp) {
					chipHit.table().onPhysicalChipStackClick(sp, held, chipHit.bounds().denomIdx());
				}
				return InteractionResult.SUCCESS;
			}

			// Priority B: Shift+Right-Click while holding an item on a Casino Table (vanilla skips block.useItemOn when sneaking!)
			BlockPos hitPos = hit.getBlockPos();
			BlockState state = level.getBlockState(hitPos);
			if (player.isShiftKeyDown() && !held.isEmpty()) {
				if (state.getBlock() instanceof AbstractCasinoTableBlock || state.getBlock() instanceof CasinoTablePartBlock) {
					BlockPos master = state.getBlock() instanceof AbstractCasinoTableBlock
							? hitPos
							: CasinoTablePartBlock.masterPos(hitPos, state);
					Direction facing = state.getBlock() instanceof AbstractCasinoTableBlock
							? state.getValue(AbstractCasinoTableBlock.FACING)
							: state.getValue(CasinoTablePartBlock.FACING);
					if (!level.isClientSide() && player instanceof ServerPlayer sp
							&& level.getBlockEntity(master) instanceof DiegeticTableBlockEntity table) {
						double[] uv = TableCoords.worldToTable(master, facing, hit.getLocation());
						table.onTableInteract(sp, held, uv[0], uv[1]);
					}
					return InteractionResult.SUCCESS;
				}
				// Priority C: Shift+Right-Click holding Emeralds, Emerald Blocks, or Chips on the Cashier Cage!
				if (state.is(CHIP_CAGE) && (held.is(Items.EMERALD) || held.is(Items.EMERALD_BLOCK) || CasinoChipItem.isChip(held))) {
					if (!level.isClientSide() && player instanceof ServerPlayer sp) {
						ChipCageBlock.handleItemUse(sp, (ServerLevel) level, hitPos, held);
					}
					return InteractionResult.SUCCESS;
				}
				// Priority D: Shift+Right-Click holding Casino Chips on a placed ChipStackBlock stacks the whole held stack!
				if (state.is(CHIP_STACK) && held.getItem() instanceof CasinoChipItem chip) {
					if (!level.isClientSide() && player instanceof ServerPlayer sp) {
						ChipStackBlock.addHeldToStack(sp, (ServerLevel) level, hitPos, held, chip);
					}
					return InteractionResult.SUCCESS;
				}
				// Priority E: Shift+Right-Click holding Casino Chips on an AI Kiosk opens the High-Roller Chip Exchange!
				if (state.is(DataCenters.AI_KIOSK) && CasinoChipItem.isChip(held)) {
					if (!level.isClientSide() && player instanceof ServerPlayer sp
							&& level.getBlockEntity(hitPos) instanceof AiKioskBlockEntity kiosk) {
						kiosk.openChipExchangeMenu(sp);
					}
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
	}
}
