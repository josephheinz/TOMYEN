package com.jheinz.tomyen.datacenter;

import java.util.Set;
import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import com.jheinz.tomyen.MyMod;

/**
 * TOMYEN Data Centers & AI expansion: modular Server Racks, river-drinking Liquid Chillers, Overclock Switches &
 * Magic Smoke, Cluster Terminal, Slop Mill, AI Kiosks, VC Hype Terminal & Compliance Raids, Brainrot Broadcast Tower,
 * Deepfake Holo-Mask, Data-Center-Linked Neuralink Boost, Compute Drones (+ Paperclip Maximizer), AI Turrets,
 * Smart Storage Core, AI Synthesizer, and the Rogue Mainframe Boss!
 */
public final class DataCenters {
	// --- Data Components ---------------------------------------------------------------------------------------
	public static final DataComponentType<ClusterPos> LINKED_TERMINAL = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("linked_terminal"),
			DataComponentType.<ClusterPos>builder().persistent(ClusterPos.CODEC)
					.networkSynchronized(ClusterPos.STREAM_CODEC).build());

	public static final DataComponentType<ClusterPos> LINKED_STORAGE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("linked_storage"),
			DataComponentType.<ClusterPos>builder().persistent(ClusterPos.CODEC)
					.networkSynchronized(ClusterPos.STREAM_CODEC).build());

	public static final DataComponentType<Integer> SLOP_TIER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("slop_tier"),
			DataComponentType.<Integer>builder().persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT).build());

	public static final DataComponentType<Integer> SCAN_MODE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("scan_mode"),
			DataComponentType.<Integer>builder().persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT).build());

	public static final DataComponentType<Boolean> COPILOT_ACTIVE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("copilot_active"),
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL)
					.networkSynchronized(ByteBufCodecs.BOOL).build());

	// --- Blocks ------------------------------------------------------------------------------------------------
	public static final Block SERVER_RACK = block("server_rack", ServerRackBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.0f, 6.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(ServerRackBlock.STATUS) > 0 ? 7 + s.getValue(ServerRackBlock.STATUS) * 2 : 0));

	public static final Block LIQUID_CHILLER = block("liquid_chiller", LiquidChillerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.5f, 6.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(LiquidChillerBlock.ACTIVE) ? 8 : 0));

	public static final Block CRYO_TOWER = block("cryo_tower", CryoTowerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(4.0f, 8.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(CryoTowerBlock.ACTIVE) ? 10 : 2));

	public static final Block QUANTUM_CRYO_CORE = block("quantum_cryo_core", QuantumCryoBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(5.0f, 12.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(QuantumCryoBlock.ACTIVE) ? 14 : 4));

	public static final Block CLUSTER_UPLINK = block("cluster_uplink", ClusterUplinkBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(4.0f, 10.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(ClusterUplinkBlock.ACTIVE) ? 13 : 3));

	public static final Block OVERCLOCK_SWITCH = block("overclock_switch", OverclockSwitchBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.5f).sound(SoundType.METAL)
					.noOcclusion().lightLevel(s -> s.getValue(OverclockSwitchBlock.POWERED) ? 10 : 0));

	public static final Block CLUSTER_TERMINAL = block("cluster_terminal", ClusterTerminalBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 8.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(ClusterTerminalBlock.ONLINE) ? 11 : 2));

	public static final Block FIBER_CABLE = block("fiber_cable", FiberCableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.0f).sound(SoundType.GLASS)
					.noOcclusion().lightLevel(s -> s.getValue(FiberCableBlock.ACTIVE) ? 9 : 0));

	public static final Block SLOP_MILL = block("slop_mill", SlopMillBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.5f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(SlopMillBlock.RUNNING) ? 9 : 0));

	public static final Block AI_KIOSK = block("ai_kiosk", AiKioskBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.5f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(AiKioskBlock.ONLINE) ? 10 : 0));

	public static final Block VC_TERMINAL = block("vc_terminal", VcTerminalBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).strength(3.5f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(VcTerminalBlock.FUNDED) ? 10 : 3));

	public static final Block BRAINROT_TOWER = block("brainrot_tower", BrainrotTowerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(3.0f).sound(SoundType.METAL)
					.noOcclusion().lightLevel(s -> s.getValue(BrainrotTowerBlock.ACTIVE) ? 12 : 0));

	public static final Block AI_SYNTHESIZER = block("ai_synthesizer", AiSynthesizerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(4.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(AiSynthesizerBlock.WORKING) ? 12 : 3));

	public static final Block STORAGE_CORE = block("storage_core", StorageCoreBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(4.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(StorageCoreBlock.ONLINE) ? 10 : 2));

	public static final Block AI_TURRET = block("ai_turret", AiTurretBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5f).sound(SoundType.METAL)
					.noOcclusion().lightLevel(s -> s.getValue(AiTurretBlock.FIRING) ? 12 : 3));

	public static final Block AUTO_FABRICATOR = block("auto_fabricator", AutoFabricatorBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4.0f, 8.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(AutoFabricatorBlock.ACTIVE) ? 11 : 2));

	public static final Block ENCHANT_SYNTHESIZER = block("enchant_synthesizer", EnchantSynthesizerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(4.5f, 10.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(EnchantSynthesizerBlock.ACTIVE) ? 12 : 3));

	public static final Block WORLD_CONTROLLER = block("world_controller", WorldControllerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(4.5f, 10.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(WorldControllerBlock.ACTIVE) ? 14 : 3));

	public static final Block TRANSMUTATION_TABLE = block("transmutation_table", TransmutationTableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4.5f, 10.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(TransmutationTableBlock.WORKING) ? 14 : 5));

	public static final Block FIBER_POWER_GENERATOR = block("fiber_power_generator", FiberPowerGeneratorBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4.0f, 8.0f).sound(SoundType.METAL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(FiberPowerGeneratorBlock.ACTIVE) ? 12 : 2));

	public static final Block REFORGE_ANVIL = block("reforge_anvil", ReforgeAnvilBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(SoundType.ANVIL)
					.requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(s -> s.getValue(ReforgeAnvilBlock.ACTIVE) ? 13 : 4));

	// --- Block Entities ----------------------------------------------------------------------------------------
	public static final BlockEntityType<ServerRackBlockEntity> SERVER_RACK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("server_rack"),
			new BlockEntityType<>(ServerRackBlockEntity::new, Set.of(SERVER_RACK)));

	public static final BlockEntityType<LiquidChillerBlockEntity> LIQUID_CHILLER_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("liquid_chiller"),
			new BlockEntityType<>(LiquidChillerBlockEntity::new, Set.of(LIQUID_CHILLER)));

	public static final BlockEntityType<ClusterTerminalBlockEntity> CLUSTER_TERMINAL_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("cluster_terminal"),
			new BlockEntityType<>(ClusterTerminalBlockEntity::new, Set.of(CLUSTER_TERMINAL)));

	public static final BlockEntityType<SlopMillBlockEntity> SLOP_MILL_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("slop_mill"),
			new BlockEntityType<>(SlopMillBlockEntity::new, Set.of(SLOP_MILL)));

	public static final BlockEntityType<AiKioskBlockEntity> AI_KIOSK_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("ai_kiosk"),
			new BlockEntityType<>(AiKioskBlockEntity::new, Set.of(AI_KIOSK)));

	public static final BlockEntityType<VcTerminalBlockEntity> VC_TERMINAL_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("vc_terminal"),
			new BlockEntityType<>(VcTerminalBlockEntity::new, Set.of(VC_TERMINAL)));

	public static final BlockEntityType<BrainrotTowerBlockEntity> BRAINROT_TOWER_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("brainrot_tower"),
			new BlockEntityType<>(BrainrotTowerBlockEntity::new, Set.of(BRAINROT_TOWER)));

	public static final BlockEntityType<AiSynthesizerBlockEntity> AI_SYNTHESIZER_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("ai_synthesizer"),
			new BlockEntityType<>(AiSynthesizerBlockEntity::new, Set.of(AI_SYNTHESIZER)));

	public static final BlockEntityType<StorageCoreBlockEntity> STORAGE_CORE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("storage_core"),
			new BlockEntityType<>(StorageCoreBlockEntity::new, Set.of(STORAGE_CORE)));

	public static final BlockEntityType<AiTurretBlockEntity> AI_TURRET_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("ai_turret"),
			new BlockEntityType<>(AiTurretBlockEntity::new, Set.of(AI_TURRET)));

	public static final BlockEntityType<AutoFabricatorBlockEntity> AUTO_FABRICATOR_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("auto_fabricator"),
			new BlockEntityType<>(AutoFabricatorBlockEntity::new, Set.of(AUTO_FABRICATOR)));

	public static final BlockEntityType<EnchantSynthesizerBlockEntity> ENCHANT_SYNTHESIZER_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("enchant_synthesizer"),
			new BlockEntityType<>(EnchantSynthesizerBlockEntity::new, Set.of(ENCHANT_SYNTHESIZER)));

	public static final BlockEntityType<WorldControllerBlockEntity> WORLD_CONTROLLER_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("world_controller"),
			new BlockEntityType<>(WorldControllerBlockEntity::new, Set.of(WORLD_CONTROLLER)));

	public static final BlockEntityType<TransmutationTableBlockEntity> TRANSMUTATION_TABLE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("transmutation_table"),
			new BlockEntityType<>(TransmutationTableBlockEntity::new, Set.of(TRANSMUTATION_TABLE)));

	public static final BlockEntityType<FiberPowerGeneratorBlockEntity> FIBER_POWER_GENERATOR_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("fiber_power_generator"),
			new BlockEntityType<>(FiberPowerGeneratorBlockEntity::new, Set.of(FIBER_POWER_GENERATOR)));

	public static final BlockEntityType<ReforgeAnvilBlockEntity> REFORGE_ANVIL_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("reforge_anvil"),
			new BlockEntityType<>(ReforgeAnvilBlockEntity::new, Set.of(REFORGE_ANVIL)));

	// --- Menus -------------------------------------------------------------------------------------------------
	public static final MenuType<ServerRackMenu> SERVER_RACK_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("server_rack"),
			new MenuType<>(ServerRackMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<ClusterTerminalMenu> CLUSTER_TERMINAL_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("cluster_terminal"),
			new MenuType<>(ClusterTerminalMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<AiSynthesizerMenu> AI_SYNTHESIZER_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("ai_synthesizer"),
			new MenuType<>(AiSynthesizerMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<StorageCoreMenu> STORAGE_CORE_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("storage_core"),
			new MenuType<>(StorageCoreMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<AutoFabricatorMenu> AUTO_FABRICATOR_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("auto_fabricator"),
			new MenuType<>(AutoFabricatorMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<EnchantSynthesizerMenu> ENCHANT_SYNTHESIZER_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("enchant_synthesizer"),
			new MenuType<>(EnchantSynthesizerMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<WorldControllerMenu> WORLD_CONTROLLER_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("world_controller"),
			new MenuType<>(WorldControllerMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<TransmutationTableMenu> TRANSMUTATION_TABLE_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("transmutation_table"),
			new MenuType<>(TransmutationTableMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<FiberPowerGeneratorMenu> FIBER_POWER_GENERATOR_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("fiber_power_generator"),
			new MenuType<>(FiberPowerGeneratorMenu::new, FeatureFlags.VANILLA_SET));

	public static final MenuType<ReforgeAnvilMenu> REFORGE_ANVIL_MENU = Registry.register(
			BuiltInRegistries.MENU, MyMod.id("reforge_anvil"),
			new MenuType<>(ReforgeAnvilMenu::new, FeatureFlags.VANILLA_SET));

	// --- Entities ----------------------------------------------------------------------------------------------
	public static final EntityType<ComputeDroneEntity> COMPUTE_DRONE = entity("compute_drone",
			EntityType.Builder.of(ComputeDroneEntity::new, MobCategory.MISC)
					.sized(0.75f, 0.55f)
					.clientTrackingRange(10));

	public static final EntityType<VcInvestorEntity> VC_INVESTOR = entity("vc_investor",
			EntityType.Builder.of(VcInvestorEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f)
					.eyeHeight(1.62f)
					.clientTrackingRange(10));

	public static final EntityType<RogueMainframeEntity> ROGUE_MAINFRAME = entity("rogue_mainframe",
			EntityType.Builder.of(RogueMainframeEntity::new, MobCategory.MONSTER)
					.sized(1.6f, 3.2f)
					.eyeHeight(2.7f)
					.fireImmune()
					.clientTrackingRange(12));

	// --- Hardware & Utility Items ------------------------------------------------------------------------------
	public static final Item SILICON_WAFER = simpleItem("silicon_wafer", 64, Rarity.COMMON);
	public static final Item CPU_NODE = simpleItem("cpu_node", 16, Rarity.COMMON);
	public static final Item GPU_256KB = simpleItem("gpu_256kb", 16, Rarity.COMMON);
	public static final Item GPU_16MB = simpleItem("gpu_16mb", 16, Rarity.COMMON);
	public static final Item GPU_1GB = simpleItem("gpu_1gb", 16, Rarity.UNCOMMON);
	public static final Item GPU_8GB = simpleItem("gpu_8gb", 16, Rarity.UNCOMMON);
	public static final Item GPU_BLADE = simpleItem("gpu_blade", 16, Rarity.RARE);
	public static final Item TPU_BLADE = simpleItem("tpu_blade", 16, Rarity.RARE);
	public static final Item FRONTIER_CORE = simpleItem("frontier_core", 1, Rarity.EPIC);
	public static final Item RAM_MODULE = simpleItem("ram_module", 16, Rarity.UNCOMMON);
	public static final Item SAFETY_CHIP = simpleItem("safety_chip", 16, Rarity.UNCOMMON);
	public static final Item FRIED_GPU = simpleItem("fried_gpu", 16, Rarity.COMMON);
	public static final Item SINGULARITY_SILICON = simpleItem("singularity_silicon", 64, Rarity.EPIC);

	// --- Reforge Stones (Hypixel Skyblock-style targeted Compute Reforges!) ---
	public static final Item FABLED_DRAGON_CLAW = simpleItem("fabled_dragon_claw", 16, Rarity.EPIC);
	public static final Item ANCIENT_SINGULARITY_CORE = simpleItem("ancient_singularity_core", 16, Rarity.EPIC);
	public static final Item OVERCLOCKED_BALLISTICS_CHIP = simpleItem("overclocked_ballistics_chip", 16, Rarity.RARE);
	public static final Item WITHERED_SOUL_RELIC = simpleItem("withered_soul_relic", 16, Rarity.EPIC);
	public static final Item AUSPICIOUS_STAR_GEODE = simpleItem("auspicious_star_geode", 16, Rarity.RARE);
	public static final Item GIANTS_TITANIUM_PLATE = simpleItem("giants_titanium_plate", 16, Rarity.RARE);
	public static final Item SHADED_VOID_PRISM = simpleItem("shaded_void_prism", 16, Rarity.RARE);
	public static final Item QUANTUM_APEX_MATRIX = simpleItem("quantum_apex_matrix", 16, Rarity.EPIC);
	public static final Item ENCRYPTED_DATA_DRIVE = registerItem("encrypted_data_drive",
			p -> new Item(p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context,
						net.minecraft.world.item.component.TooltipDisplay display,
						java.util.function.Consumer<Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.encrypted_data_drive.use")
							.withStyle(ChatFormatting.AQUA));
					tooltip.accept(Component.translatable("tooltip.tomyen.encrypted_data_drive.source")
							.withStyle(ChatFormatting.GRAY));
				}
			}, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
	public static final Item ALCHEMICAL_WEIGHTS_DRIVE = registerItem("alchemical_weights_drive",
			p -> new Item(p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context,
						net.minecraft.world.item.component.TooltipDisplay display,
						java.util.function.Consumer<Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.alchemical_weights_drive.use")
							.withStyle(ChatFormatting.GOLD));
					tooltip.accept(Component.translatable("tooltip.tomyen.alchemical_weights_drive.detail")
							.withStyle(ChatFormatting.AQUA));
				}
			}, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));
	public static final Item DATA_LINKER = simpleItem("data_linker", 1, Rarity.UNCOMMON);
	public static final Item LAYOFF_NOTICE = simpleItem("layoff_notice", 16, Rarity.COMMON);

	public static final Item MAGIC_SMOKE = registerItem("magic_smoke", AiGearItems.MagicSmokeItem::new,
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item COMPUTE_DRONE_ITEM = registerItem("compute_drone", AiGearItems.ComputeDroneItem::new,
			new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
	public static final Item ORBITAL_SCANNER = registerItem("orbital_scanner", OrbitalScannerItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item DRONE_CONTROLLER = registerItem("drone_controller", DroneControllerItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item NEURAL_COPILOT = registerItem("neural_copilot", NeuralCopilotItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

	// --- Slop / VC / Hallucinated Consumables ------------------------------------------------------------------
	public static final Item AI_SLOP_BOOK = simpleItem("ai_slop_book", 16, Rarity.COMMON);
	public static final Item SIX_FINGERED_PAINTING = simpleItem("six_fingered_painting", 16, Rarity.UNCOMMON);
	public static final Item SPAM_NEWSLETTER = simpleItem("spam_newsletter", 64, Rarity.COMMON);
	public static final Item AI_WHITEPAPER = simpleItem("ai_whitepaper", 16, Rarity.UNCOMMON);

	public static final Item CURSED_BREAD = registerItem("cursed_bread", Item::new,
			new Item.Properties().stacksTo(16).food(
					new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).alwaysEdible().build(),
					Consumables.defaultFood()
							.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 1)))
							.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.SPEED, 200, 2)))
							.build()));

	public static final Item EDIBLE_IRON_BOOTS = registerItem("edible_iron_boots", Item::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).food(
					new FoodProperties.Builder().nutrition(12).saturationModifier(1.2f).alwaysEdible().build(),
					Consumables.defaultFood()
							.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.RESISTANCE, 300, 1)))
							.build()));

	// --- Wearables & AI Gear -----------------------------------------------------------------------------------
	public static final Item DEEPFAKE_MASK = registerItem("deepfake_mask", AiGearItems.DeepfakeMaskItem::new,
			new Item.Properties().stacksTo(1).durability(250).rarity(Rarity.RARE)
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.ARMOR, new AttributeModifier(MyMod.id("deepfake_mask"), 2.0,
									AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
							.build())
					.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD)
							.setEquipSound(SoundEvents.ARMOR_EQUIP_GENERIC).build()));

	public static final Item SEVEN_HANDLED_SWORD = registerItem("seven_handled_sword", AiGearItems.SevenHandledSwordItem::new,
			new Item.Properties().sword(ToolMaterial.IRON, 4.0f, -2.0f).rarity(Rarity.UNCOMMON));

	public static final Item BACKWARDS_BOW = registerItem("backwards_bow", AiGearItems.BackwardsBowItem::new,
			new Item.Properties().stacksTo(1).durability(220).rarity(Rarity.UNCOMMON));

	public static final Item SMART_HOMING_BOW = registerItem("smart_homing_bow", AiGearItems.SmartHomingBowItem::new,
			new Item.Properties().stacksTo(1).durability(650).rarity(Rarity.EPIC));

	public static final Item AUTO_SMELT_DRILL = registerItem("auto_smelt_drill", AiGearItems.AutoSmeltDrillItem::new,
			new Item.Properties().pickaxe(ToolMaterial.DIAMOND, 2.0f, -2.6f).rarity(Rarity.EPIC));

	public static final Item MAGNET_BLADE = registerItem("magnet_blade", AiGearItems.MagnetBladeItem::new,
			new Item.Properties().sword(ToolMaterial.DIAMOND, 5.0f, -2.2f).rarity(Rarity.EPIC));

	// --- Spawn Eggs --------------------------------------------------------------------------------------------
	public static final Item VC_INVESTOR_SPAWN_EGG = registerItem("vc_investor_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(VC_INVESTOR));
	public static final Item ROGUE_MAINFRAME_SPAWN_EGG = registerItem("rogue_mainframe_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ROGUE_MAINFRAME));

	// --- Creative Tab ------------------------------------------------------------------------------------------
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MyMod.id("datacenter"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.tomyen.datacenter"))
					.icon(() -> new ItemStack(SERVER_RACK))
					.displayItems((params, out) -> {
						out.accept(SERVER_RACK);
						out.accept(CLUSTER_TERMINAL);
						out.accept(LIQUID_CHILLER);
						out.accept(CRYO_TOWER);
						out.accept(QUANTUM_CRYO_CORE);
						out.accept(CLUSTER_UPLINK);
						out.accept(OVERCLOCK_SWITCH);
						out.accept(FIBER_CABLE);
						out.accept(SLOP_MILL);
						out.accept(AI_KIOSK);
						out.accept(VC_TERMINAL);
						out.accept(BRAINROT_TOWER);
						out.accept(AI_SYNTHESIZER);
						out.accept(STORAGE_CORE);
						out.accept(AI_TURRET);
						out.accept(AUTO_FABRICATOR);
						out.accept(ENCHANT_SYNTHESIZER);
						out.accept(WORLD_CONTROLLER);
						out.accept(TRANSMUTATION_TABLE);
						out.accept(FIBER_POWER_GENERATOR);
						out.accept(REFORGE_ANVIL);
						out.accept(FABLED_DRAGON_CLAW);
						out.accept(ANCIENT_SINGULARITY_CORE);
						out.accept(OVERCLOCKED_BALLISTICS_CHIP);
						out.accept(WITHERED_SOUL_RELIC);
						out.accept(AUSPICIOUS_STAR_GEODE);
						out.accept(GIANTS_TITANIUM_PLATE);
						out.accept(SHADED_VOID_PRISM);
						out.accept(QUANTUM_APEX_MATRIX);
						out.accept(SILICON_WAFER);
						out.accept(CPU_NODE);
						out.accept(GPU_256KB);
						out.accept(GPU_16MB);
						out.accept(GPU_1GB);
						out.accept(GPU_8GB);
						out.accept(GPU_BLADE);
						out.accept(TPU_BLADE);
						out.accept(FRONTIER_CORE);
						out.accept(RAM_MODULE);
						out.accept(SAFETY_CHIP);
						out.accept(SINGULARITY_SILICON);
						out.accept(ENCRYPTED_DATA_DRIVE);
						out.accept(ALCHEMICAL_WEIGHTS_DRIVE);
						out.accept(FRIED_GPU);
						out.accept(MAGIC_SMOKE);
						out.accept(DATA_LINKER);
						out.accept(LAYOFF_NOTICE);
						out.accept(COMPUTE_DRONE_ITEM);
						out.accept(DRONE_CONTROLLER);
						out.accept(ORBITAL_SCANNER);
						out.accept(NEURAL_COPILOT);
						out.accept(DEEPFAKE_MASK);
						out.accept(AI_SLOP_BOOK);
						out.accept(SIX_FINGERED_PAINTING);
						out.accept(SPAM_NEWSLETTER);
						out.accept(AI_WHITEPAPER);
						out.accept(CURSED_BREAD);
						out.accept(EDIBLE_IRON_BOOTS);
						out.accept(SEVEN_HANDLED_SWORD);
						out.accept(BACKWARDS_BOW);
						out.accept(SMART_HOMING_BOW);
						out.accept(AUTO_SMELT_DRILL);
						out.accept(MAGNET_BLADE);
						out.accept(VC_INVESTOR_SPAWN_EGG);
						out.accept(ROGUE_MAINFRAME_SPAWN_EGG);
					})
					.build());

	private DataCenters() {
	}

	/** Gives a stack to a player, or drops it at their feet if their inventory is full. */
	public static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		}
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	private static Item simpleItem(String name, int stackSize, Rarity rarity) {
		return registerItem(name, Item::new, new Item.Properties().stacksTo(stackSize).rarity(rarity));
	}

	private static Item registerItem(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void initialize() {
		DataCenterNetworking.initialize();
		EncryptedDriveLoot.initialize();
		ReforgeEffects.initialize();
		FabricDefaultAttributeRegistry.register(COMPUTE_DRONE, ComputeDroneEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(VC_INVESTOR, VcInvestorEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ROGUE_MAINFRAME, RogueMainframeEntity.createAttributes());

		ServerTickEvents.END_SERVER_TICK.register(DataCenterSystems::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ClusterRegistry.clear();
			SlopEconomy.clear();
		});

		// Villager interactions: sell AI Slop (Dead Internet economy) or serve a Layoff Notice!
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (entity instanceof Villager villager) {
				ItemStack held = serverPlayer.getItemInHand(hand);
				if (SlopEconomy.isSlop(held)) {
					return SlopEconomy.sellToVillager(serverPlayer, villager, held);
				}
				if (held.is(LAYOFF_NOTICE)) {
					held.shrink(1);
					ServerLevel serverLevel = (ServerLevel) level;
					serverLevel.sendParticles(ParticleTypes.POOF, villager.getX(), villager.getY() + 1.0, villager.getZ(),
							16, 0.3, 0.5, 0.3, 0.04);
					serverLevel.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0f, 0.75f);
					villager.spawnAtLocation(serverLevel, new ItemStack(Items.EMERALD, 1));
					villager.discard();
					serverPlayer.sendSystemMessage(Component.translatable("message.tomyen.datacenter.villager_laid_off")
							.withStyle(ChatFormatting.YELLOW));
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
	}
}
