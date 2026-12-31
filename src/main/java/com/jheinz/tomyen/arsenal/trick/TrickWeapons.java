package com.jheinz.tomyen.arsenal.trick;

import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;

/**
 * Backlog #3 — All 7 Trick &amp; Transforming Weapons:
 * <ol>
 *   <li>{@link #COIN_TOSS_PISTOL} — Vegas brass marksman pistol with mid-air casino chip auto-ricochet crits.</li>
 *   <li>{@link #SWITCH_GLAIVE} — Fae silver Sabre &harr; Glaive dual-form weapon with transform flourish cleave.</li>
 *   <li>{@link #DUAL_MODE_HOOK_SHOOTER} — Industrial chain-hook launcher: Right-Click toggles Yank &harr; Grapple, Left-Click fires!</li>
 *   <li>{@link #GRAVITY_WELL_FLAIL} — Voidsteel flail launching a tethered Void Orb for self-yank or inward implosion.</li>
 *   <li>{@link #THERMAL_SAW_DISC} — Duralumin boomerang sawblade that superheats up to Tier 3 on catch.</li>
 *   <li>{@link #GRAVE_HARVESTER_SCYTHE} — Soul Steel war scythe trapping Souls (0..10) for homing wisps or healing cleave.</li>
 *   <li>{@link #POGO_LANCE} — Pneumatic blast-hammer lance chaining aerial downward shockwave bounces.</li>
 * </ol>
 */
public final class TrickWeapons {
	// --- Custom Data Components --------------------------------------------------------------------------------

	/** Present on {@link #SWITCH_GLAIVE} when transformed into Glaive Mode (absent = Sabre Mode). */
	public static final DataComponentType<Boolean> GLAIVE_MODE =
			component("glaive_mode", Codec.BOOL, ByteBufCodecs.BOOL);

	/** Present on {@link #DUAL_MODE_HOOK_SHOOTER} when toggled to Grapple Mode (absent = Yank Mode). */
	public static final DataComponentType<Boolean> HOOK_GRAPPLE_MODE =
			component("hook_grapple_mode", Codec.BOOL, ByteBufCodecs.BOOL);

	/** Current superheat tier (0..3) on {@link #THERMAL_SAW_DISC}. */
	public static final DataComponentType<Integer> THERMAL_HEAT =
			component("thermal_heat", Codec.INT, ByteBufCodecs.VAR_INT);

	/** Game tick when {@link #THERMAL_SAW_DISC} superheat expires. */
	public static final DataComponentType<Long> THERMAL_HEAT_EXPIRES =
			component("thermal_heat_expires", Codec.LONG, ByteBufCodecs.VAR_LONG);

	/** Trapped soul count (0..10) stored in {@link #GRAVE_HARVESTER_SCYTHE}. */
	public static final DataComponentType<Integer> STORED_SOULS =
			component("stored_souls", Codec.INT, ByteBufCodecs.VAR_INT);

	// --- Tool Materials ----------------------------------------------------------------------------------------

	private static final ToolMaterial VOID_FLAIL_MAT = material(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1650, 7.0f, 3.5f, 18, "voidsteel");
	private static final ToolMaterial SOUL_SCYTHE_MAT = material(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1450, 8.0f, 3.5f, 20, "soul_steel");
	private static final ToolMaterial POGO_LANCE_MAT = material(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1300, 7.0f, 3.0f, 14, "duralumin");

	// --- Entities ----------------------------------------------------------------------------------------------

	public static final EntityType<TossedCoinEntity> TOSSED_COIN = entity("tossed_coin",
			EntityType.Builder.<TossedCoinEntity>of(TossedCoinEntity::new, MobCategory.MISC)
					.noLootTable().noSummon().sized(0.35f, 0.35f).clientTrackingRange(8).updateInterval(1));

	public static final EntityType<HookShotEntity> HOOK_SHOT = entity("hook_shot",
			EntityType.Builder.<HookShotEntity>of(HookShotEntity::new, MobCategory.MISC)
					.noLootTable().noSummon().sized(0.35f, 0.35f).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<GravityOrbEntity> GRAVITY_ORB = entity("gravity_orb",
			EntityType.Builder.<GravityOrbEntity>of(GravityOrbEntity::new, MobCategory.MISC)
					.noLootTable().noSummon().sized(0.55f, 0.55f).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<ThermalDiscEntity> THERMAL_DISC = entity("thermal_disc",
			EntityType.Builder.<ThermalDiscEntity>of(ThermalDiscEntity::new, MobCategory.MISC)
					.noLootTable().noSummon().sized(0.85f, 0.25f).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<SoulWispProjectileEntity> SOUL_WISP = entity("soul_wisp_projectile",
			EntityType.Builder.<SoulWispProjectileEntity>of(SoulWispProjectileEntity::new, MobCategory.MISC)
					.noLootTable().noSummon().sized(0.35f, 0.35f).clientTrackingRange(10).updateInterval(1));

	// --- The 7 Trick & Transforming Weapon Items ---------------------------------------------------------------

	public static final Item COIN_TOSS_PISTOL = item("coin_toss_pistol", CoinTossPistolItem::new,
			new Item.Properties().stacksTo(1).durability(950).rarity(Rarity.RARE));

	public static final Item SWITCH_GLAIVE = item("switch_glaive", SwitchGlaiveItem::new,
			new Item.Properties().stacksTo(1).durability(1350).enchantable(20).rarity(Rarity.RARE)
					.attributes(SwitchGlaiveItem.sabreAttributes()));

	public static final Item DUAL_MODE_HOOK_SHOOTER = item("dual_mode_hook_shooter", DualModeHookShooterItem::new,
			new Item.Properties().stacksTo(1).durability(1100).rarity(Rarity.RARE));

	public static final Item GRAVITY_WELL_FLAIL = item("gravity_well_flail", GravityWellFlailItem::new,
			new Item.Properties().sword(VOID_FLAIL_MAT, 5.0f, -2.8f).fireResistant().rarity(Rarity.EPIC));

	public static final Item THERMAL_SAW_DISC = item("thermal_saw_disc", ThermalSawDiscItem::new,
			new Item.Properties().stacksTo(1).durability(1200).enchantable(15).fireResistant().rarity(Rarity.RARE)
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.ATTACK_DAMAGE,
									new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 5.5, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ATTACK_SPEED,
									new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.build()));

	public static final Item GRAVE_HARVESTER_SCYTHE = item("grave_harvester_scythe", GraveHarvesterScytheItem::new,
			new Item.Properties().sword(SOUL_SCYTHE_MAT, 5.0f, -2.75f).rarity(Rarity.EPIC)
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.ATTACK_DAMAGE,
									new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 8.5, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ATTACK_SPEED,
									new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.75, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ENTITY_INTERACTION_RANGE,
									new AttributeModifier(MyMod.id("grave_harvester_reach"), 1.25, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.build()));

	public static final Item POGO_LANCE = item("pogo_lance", PogoLanceItem::new,
			new Item.Properties().sword(POGO_LANCE_MAT, 5.0f, -2.7f).rarity(Rarity.RARE)
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.ATTACK_DAMAGE,
									new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 8.0, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ATTACK_SPEED,
									new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.7, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.add(Attributes.ENTITY_INTERACTION_RANGE,
									new AttributeModifier(MyMod.id("pogo_lance_reach"), 1.0, AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.MAINHAND)
							.build()));

	// --- Networking Payloads -----------------------------------------------------------------------------------

	/** Sent when the player Left-Clicks while holding the Dual-Mode Hook Shooter. */
	public record FireHookPayload() implements CustomPacketPayload {
		public static final FireHookPayload INSTANCE = new FireHookPayload();
		public static final Type<FireHookPayload> TYPE = new Type<>(MyMod.id("trick_fire_hook"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FireHookPayload> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<FireHookPayload> type() {
			return TYPE;
		}
	}

	/** Sent to nearby players to draw crisp glowing beams (golden coin ricochets, hook pulls, void tethers). */
	public record TrickBeamPayload(int shooterId, Vec3 from, Vec3 to, int rgbColor, float width, int durationMs)
			implements CustomPacketPayload {
		public static final Type<TrickBeamPayload> TYPE = new Type<>(MyMod.id("trick_beam"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TrickBeamPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, TrickBeamPayload::shooterId,
				Vec3.STREAM_CODEC, TrickBeamPayload::from,
				Vec3.STREAM_CODEC, TrickBeamPayload::to,
				ByteBufCodecs.INT, TrickBeamPayload::rgbColor,
				ByteBufCodecs.FLOAT, TrickBeamPayload::width,
				ByteBufCodecs.VAR_INT, TrickBeamPayload::durationMs,
				TrickBeamPayload::new);

		@Override
		public Type<TrickBeamPayload> type() {
			return TYPE;
		}
	}

	private TrickWeapons() {
	}

	public static void sendBeam(ServerLevel sl, Entity shooter, Vec3 from, Vec3 to, int rgbColor, float width, int durationMs) {
		TrickBeamPayload payload = new TrickBeamPayload(shooter.getId(), from, to, rgbColor, width, durationMs);
		for (ServerPlayer viewer : PlayerLookup.tracking(sl, shooter.blockPosition())) {
			ServerPlayNetworking.send(viewer, payload);
		}
		if (shooter instanceof ServerPlayer sp && !PlayerLookup.tracking(sl, shooter.blockPosition()).contains(sp)) {
			ServerPlayNetworking.send(sp, payload);
		}
	}

	private static <T> DataComponentType<T> component(String name, Codec<T> codec,
			StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id(name),
				DataComponentType.<T>builder().persistent(codec).networkSynchronized(streamCodec).build());
	}

	private static ToolMaterial material(TagKey<net.minecraft.world.level.block.Block> incorrect, int durability, float speed,
			float damage, int enchantability, String repairName) {
		return new ToolMaterial(incorrect, durability, speed, damage, enchantability,
				TagKey.create(Registries.ITEM, MyMod.id("repairs_" + repairName)));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void initialize() {
		// Networking registration
		PayloadTypeRegistry.serverboundPlay().register(FireHookPayload.TYPE, FireHookPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TrickBeamPayload.TYPE, TrickBeamPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(FireHookPayload.TYPE, (payload, context) -> {
			ServerPlayer sp = context.player();
			ItemStack held = sp.getMainHandItem();
			if (held.getItem() instanceof DualModeHookShooterItem shooter && !sp.isSpectator()) {
				shooter.fireHook((ServerLevel) sp.level(), sp, held);
			}
		});

		// Grave-Harvester Scythe: trap Souls when killing any living entity!
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, damageSource) -> {
			if (damageSource.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
				ItemStack scythe = sp.getMainHandItem().is(GRAVE_HARVESTER_SCYTHE)
						? sp.getMainHandItem()
						: (sp.getOffhandItem().is(GRAVE_HARVESTER_SCYTHE) ? sp.getOffhandItem() : ItemStack.EMPTY);
				if (!scythe.isEmpty()) {
					int gain = victim.getMaxHealth() >= 50.0f ? 2 : 1;
					GraveHarvesterScytheItem.addSouls(sl, sp, scythe, gain);
				}
			}
		});

		// Server tick & cleanup hooks
		ServerTickEvents.END_LEVEL_TICK.register(PogoLanceItem::tickLevel);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			DualModeHookShooterItem.clear();
			GravityWellFlailItem.clear();
			PogoLanceItem.clear();
		});

		// Creative tab placements (Vanilla Combat + TOMYEN Firearms & Melee/Metals tabs)
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.insertAfter(Items.NETHERITE_SWORD,
					SWITCH_GLAIVE, GRAVITY_WELL_FLAIL, THERMAL_SAW_DISC, GRAVE_HARVESTER_SCYTHE, POGO_LANCE);
			output.insertAfter(Items.CROSSBOW, COIN_TOSS_PISTOL, DUAL_MODE_HOOK_SHOOTER);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.FIREARMS_TAB_KEY).register(output -> {
			output.accept(COIN_TOSS_PISTOL);
			output.accept(DUAL_MODE_HOOK_SHOOTER);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.MELEE_METALS_TAB_KEY).register(output -> {
			output.accept(SWITCH_GLAIVE);
			output.accept(GRAVITY_WELL_FLAIL);
			output.accept(THERMAL_SAW_DISC);
			output.accept(GRAVE_HARVESTER_SCYTHE);
			output.accept(POGO_LANCE);
		});
	}
}
