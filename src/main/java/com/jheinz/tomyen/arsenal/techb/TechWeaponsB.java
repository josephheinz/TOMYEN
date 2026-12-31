package com.jheinz.tomyen.arsenal.techb;

import java.util.Set;
import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.bank.Banking;
import com.jheinz.tomyen.datacenter.ClusterPos;
import com.jheinz.tomyen.datacenter.DataCenters;

/**
 * Backlog #3 — Tech Weapons Part B (4 weird ranged/tech weapons) & 4 Cross-System 3D Utility Gadgets:
 * <ul>
 *   <li>Apothecary Injector (Herbalism dart rifle — buffs allies, debuffs hostiles, loads Kettle teas &amp; potions)</li>
 *   <li>Platform Foam Gun (Rubber/Tar sprayer — expands into temporary 3x3 bouncy/climbable Foam Platforms)</li>
 *   <li>Siphon Beam (Soul Vacuum upgrade — drains enemy HP into a 0..40 Soul Reservoir; Shift-Use heals &amp; blasts)</li>
 *   <li>Turret Briefcase (Throw/deploy spy briefcase that unfolds into a 30s/40-shot autonomous twin-barrel sentry)</li>
 *   <li>Cave Flare Launcher (Fires sticky light-15 amber cave flares that burn for 3 minutes)</li>
 *   <li>Portable Field Stove (Self-heated mobile tea brewing, herbal coating, and cozy warmth aura)</li>
 *   <li>Pocket Vault Relay (Remote Bank Vault &amp; linkable Storage Core transceiver)</li>
 *   <li>Boss Trophy Stand (Sculpted pedestal that displays rotating boss drops &amp; radiates base-wide aura buffs)</li>
 * </ul>
 */
public final class TechWeaponsB {
	// --- Data Components ---------------------------------------------------------------------------------------
	public static final DataComponentType<ApothecaryInjectorItem.InjectorLoad> INJECTOR_LOAD = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("injector_load"),
			DataComponentType.<ApothecaryInjectorItem.InjectorLoad>builder()
					.persistent(ApothecaryInjectorItem.InjectorLoad.CODEC)
					.networkSynchronized(ApothecaryInjectorItem.InjectorLoad.STREAM_CODEC)
					.build());

	public static final DataComponentType<Integer> SOUL_RESERVOIR = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id("soul_reservoir"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.intRange(0, SiphonBeamItem.MAX_RESERVOIR))
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	// --- Blocks ------------------------------------------------------------------------------------------------
	public static final Block FOAM_PLATFORM = blockOnly("foam_platform", FoamPlatformBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_ORANGE)
					.strength(0.35f)
					.sound(SoundType.SLIME_BLOCK)
					.noOcclusion()
					.noLootTable()
					.lightLevel(s -> 7)
					.pushReaction(PushReaction.POPPED));

	public static final Block STICKY_FLARE = blockOnly("sticky_flare", StickyFlareBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.FIRE)
					.instabreak()
					.noCollision()
					.noOcclusion()
					.noLootTable()
					.sound(SoundType.METAL)
					.lightLevel(s -> 15)
					.pushReaction(PushReaction.POPPED));

	public static final Block DEPLOYED_TURRET = blockOnly("deployed_turret", DeployedTurretBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.METAL)
					.strength(2.5f, 6.0f)
					.sound(SoundType.METAL)
					.noOcclusion()
					.noLootTable()
					.lightLevel(s -> s.getValue(DeployedTurretBlock.FIRING) ? 12 : 4)
					.pushReaction(PushReaction.POPPED));

	public static final Block PORTABLE_FIELD_STOVE = blockOnly("portable_field_stove", PortableFieldStoveBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_ORANGE)
					.strength(1.0f, 3.0f)
					.sound(SoundType.COPPER)
					.noOcclusion()
					.lightLevel(s -> 13)
					.pushReaction(PushReaction.POPPED));

	public static final Block BOSS_TROPHY_STAND = blockOnly("boss_trophy_stand", BossTrophyStandBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.DEEPSLATE)
					.strength(3.0f, 8.0f)
					.sound(SoundType.DEEPSLATE_BRICKS)
					.requiresCorrectToolForDrops()
					.noOcclusion()
					.lightLevel(s -> s.getValue(BossTrophyStandBlock.LIT) ? 9 : 0));

	// --- Block Entities ----------------------------------------------------------------------------------------
	public static final BlockEntityType<DeployedTurretBlockEntity> DEPLOYED_TURRET_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("deployed_turret"),
			new BlockEntityType<>(DeployedTurretBlockEntity::new, Set.of(DEPLOYED_TURRET)));

	public static final BlockEntityType<PortableFieldStoveBlockEntity> PORTABLE_FIELD_STOVE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("portable_field_stove"),
			new BlockEntityType<>(PortableFieldStoveBlockEntity::new, Set.of(PORTABLE_FIELD_STOVE)));

	public static final BlockEntityType<BossTrophyStandBlockEntity> BOSS_TROPHY_STAND_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, MyMod.id("boss_trophy_stand"),
			new BlockEntityType<>(BossTrophyStandBlockEntity::new, Set.of(BOSS_TROPHY_STAND)));

	// --- Entities ----------------------------------------------------------------------------------------------
	public static final EntityType<TonicDartEntity> TONIC_DART = entity("tonic_dart",
			EntityType.Builder.<TonicDartEntity>of(TonicDartEntity::new, MobCategory.MISC)
					.sized(0.25f, 0.25f)
					.clientTrackingRange(6)
					.updateInterval(10));

	public static final EntityType<FoamGlobEntity> FOAM_GLOB = entity("foam_glob",
			EntityType.Builder.<FoamGlobEntity>of(FoamGlobEntity::new, MobCategory.MISC)
					.sized(0.35f, 0.35f)
					.clientTrackingRange(6)
					.updateInterval(10));

	public static final EntityType<CaveFlareEntity> CAVE_FLARE = entity("cave_flare",
			EntityType.Builder.<CaveFlareEntity>of(CaveFlareEntity::new, MobCategory.MISC)
					.sized(0.25f, 0.25f)
					.clientTrackingRange(6)
					.updateInterval(10));

	public static final EntityType<ThrownBriefcaseEntity> THROWN_BRIEFCASE = entity("thrown_briefcase",
			EntityType.Builder.<ThrownBriefcaseEntity>of(ThrownBriefcaseEntity::new, MobCategory.MISC)
					.sized(0.45f, 0.45f)
					.clientTrackingRange(6)
					.updateInterval(10));

	// --- Items -------------------------------------------------------------------------------------------------
	public static final Item APOTHECARY_INJECTOR = item("apothecary_injector", ApothecaryInjectorItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

	public static final Item PLATFORM_FOAM_GUN = item("platform_foam_gun", PlatformFoamGunItem::new,
			new Item.Properties().stacksTo(1).durability(320).rarity(Rarity.UNCOMMON));

	public static final Item SIPHON_BEAM = item("siphon_beam", SiphonBeamItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE).component(SOUL_RESERVOIR, 0));

	public static final Item TURRET_BRIEFCASE = item("turret_briefcase", TurretBriefcaseItem::new,
			new Item.Properties().stacksTo(4).rarity(Rarity.RARE));

	public static final Item CAVE_FLARE_LAUNCHER = item("cave_flare_launcher", CaveFlareLauncherItem::new,
			new Item.Properties().stacksTo(1).durability(256).rarity(Rarity.UNCOMMON));

	public static final Item POCKET_VAULT_RELAY = item("pocket_vault_relay", PocketVaultRelayItem::new,
			new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	public static final Item PORTABLE_FIELD_STOVE_ITEM = item("portable_field_stove",
			p -> new BlockItem(PORTABLE_FIELD_STOVE, p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context,
						net.minecraft.world.item.component.TooltipDisplay display,
						java.util.function.Consumer<Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.portable_field_stove.1").withStyle(ChatFormatting.GOLD));
					tooltip.accept(Component.translatable("tooltip.tomyen.portable_field_stove.2").withStyle(ChatFormatting.GRAY));
					tooltip.accept(Component.translatable("tooltip.tomyen.portable_field_stove.3").withStyle(ChatFormatting.DARK_GRAY));
				}
			}, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).useBlockDescriptionPrefix());

	public static final Item BOSS_TROPHY_STAND_ITEM = item("boss_trophy_stand",
			p -> new BlockItem(BOSS_TROPHY_STAND, p) {
				@Override
				public void appendHoverText(ItemStack stack, TooltipContext context,
						net.minecraft.world.item.component.TooltipDisplay display,
						java.util.function.Consumer<Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
					tooltip.accept(Component.translatable("tooltip.tomyen.boss_trophy_stand.1").withStyle(ChatFormatting.GOLD));
					tooltip.accept(Component.translatable("tooltip.tomyen.boss_trophy_stand.2").withStyle(ChatFormatting.GRAY));
				}
			}, new Item.Properties().rarity(Rarity.RARE).useBlockDescriptionPrefix());

	private TechWeaponsB() {
	}

	private static Block blockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MyMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void initialize() {
		// Sneak+Right-Click linking for Pocket Vault Relay on Storage Core or ATM (vanilla bypasses block interaction when sneaking with an item).
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!player.isShiftKeyDown() || player.isSpectator() || !held.is(POCKET_VAULT_RELAY)) {
				return InteractionResult.PASS;
			}
			BlockPos pos = hit.getBlockPos();
			var state = level.getBlockState(pos);
			if (state.is(DataCenters.STORAGE_CORE)) {
				if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
					held.set(DataCenters.LINKED_STORAGE, new ClusterPos(sl.dimension(), pos.immutable()));
					sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.45f);
					sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
							12, 0.3, 0.3, 0.3, 0.04);
					sp.sendOverlayMessage(Component.translatable("message.tomyen.pocket_vault_relay.linked", pos.toShortString())
							.withStyle(ChatFormatting.AQUA));
				}
				return InteractionResult.SUCCESS;
			}
			if (state.is(Banking.ATM)) {
				if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
					held.remove(DataCenters.LINKED_STORAGE);
					sl.playSound(null, pos, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.PLAYERS, 0.7f, 1.35f);
					sp.sendOverlayMessage(Component.translatable("message.tomyen.pocket_vault_relay.unlinked")
							.withStyle(ChatFormatting.GREEN));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		// Vanilla Creative Tabs
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
			out.accept(APOTHECARY_INJECTOR);
			out.accept(SIPHON_BEAM);
			out.accept(TURRET_BRIEFCASE);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> {
			out.accept(PLATFORM_FOAM_GUN);
			out.accept(CAVE_FLARE_LAUNCHER);
			out.accept(POCKET_VAULT_RELAY);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> {
			out.accept(PORTABLE_FIELD_STOVE_ITEM);
			out.accept(BOSS_TROPHY_STAND_ITEM);
		});

		// TOMYEN Category Creative Tabs
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.FIREARMS_TAB_KEY).register(out -> {
			out.accept(APOTHECARY_INJECTOR);
			out.accept(PLATFORM_FOAM_GUN);
			out.accept(SIPHON_BEAM);
			out.accept(TURRET_BRIEFCASE);
			out.accept(CAVE_FLARE_LAUNCHER);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.SURVIVAL_TAB_KEY).register(out -> {
			out.accept(APOTHECARY_INJECTOR);
			out.accept(PORTABLE_FIELD_STOVE_ITEM);
			out.accept(CAVE_FLARE_LAUNCHER);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.CYBERNETICS_TAB_KEY).register(out -> {
			out.accept(TURRET_BRIEFCASE);
			out.accept(POCKET_VAULT_RELAY);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.ECONOMY_TAB_KEY).register(out ->
				out.accept(POCKET_VAULT_RELAY));
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.WORLD_TAB_KEY).register(out ->
				out.accept(BOSS_TROPHY_STAND_ITEM));
	}
}
