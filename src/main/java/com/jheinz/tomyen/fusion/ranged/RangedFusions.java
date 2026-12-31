package com.jheinz.tomyen.fusion.ranged;

import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.crow.Crows;
import com.jheinz.tomyen.silver.EvilBane;
import com.jheinz.tomyen.soul.Souls;

/**
 * The 5 Ranged Item Fusions:
 * <ul>
 * <li>{@link #CHUM_CANNON} (Fish Gun + Remington 870, Pond Tier 1): pump-action 6-pellet chum-fish spread shotgun.</li>
 * <li>{@link #HARPOON_HOOKSHOT} (Grapple Claw + Harpoon Gun, Pond Tier 1): tethered harpoon that reels you to walls
 * or skewers and yanks/reels mobs.</li>
 * <li>{@link #HOLY_RAY} (Crucifix + Ray Gun, Reactor Tier 1): piercing radiant holy beam that smites evil for 2.5×
 * damage and blesses grazed allies.</li>
 * <li>{@link #FEATHER_DUSTER} (Shrimp Pistol + Crow Feather, Pond Tier 1): whisper-quiet rapid pistol firing curving
 * homing cavitation darts.</li>
 * <li>{@link #SOUL_GALE} (Leaf Blower + Soul Vacuum, Reactor Tier 1): howling cyan spectral gale that harvests souls
 * to fuel devastating Wraith Vortexes.</li>
 * </ul>
 */
public final class RangedFusions {
	public static final EvilBane HOLY_RAY_BANE = new EvilBane(2.5f, true);

	// --- Data Components ---------------------------------------------------------------------------------------
	/** Stored souls (0..20) inside a Soul Gale canister. */
	public static final DataComponentType<Integer> SOUL_CHARGE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			MyMod.id("soul_gale_charge"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	// --- Entities ----------------------------------------------------------------------------------------------
	public static final EntityType<ChumPelletProjectile> CHUM_PELLET = entity("chum_pellet",
			EntityType.Builder.<ChumPelletProjectile>of(ChumPelletProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.32f, 0.32f)
					.clientTrackingRange(6)
					.updateInterval(2));

	public static final EntityType<HarpoonHookshotEntity> HARPOON_HOOKSHOT_ENTITY = entity("harpoon_hookshot_bolt",
			EntityType.Builder.<HarpoonHookshotEntity>of(HarpoonHookshotEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.45f, 0.45f)
					.clientTrackingRange(10)
					.updateInterval(1));

	public static final EntityType<FeatherDartProjectile> FEATHER_DART = entity("feather_dart",
			EntityType.Builder.<FeatherDartProjectile>of(FeatherDartProjectile::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.28f, 0.28f)
					.clientTrackingRange(8)
					.updateInterval(1));

	public static final EntityType<SoulVortexEntity> SOUL_VORTEX = entity("soul_vortex",
			EntityType.Builder.<SoulVortexEntity>of(SoulVortexEntity::new, MobCategory.MISC)
					.noLootTable()
					.sized(1.2f, 1.2f)
					.clientTrackingRange(10)
					.updateInterval(1));

	// --- Items -------------------------------------------------------------------------------------------------
	public static final Item CHUM_CANNON = item("chum_cannon", ChumCannonItem::new,
			new Item.Properties().stacksTo(1).durability(640).repairable(Items.IRON_INGOT).rarity(Rarity.RARE));

	public static final Item HARPOON_HOOKSHOT = item("harpoon_hookshot", HarpoonHookshotItem::new,
			new Item.Properties().stacksTo(1).durability(480).repairable(Items.IRON_INGOT).rarity(Rarity.RARE));

	public static final Item HOLY_RAY = item("holy_ray", HolyRayItem::new,
			new Item.Properties().stacksTo(1).durability(760).repairable(Items.GOLD_INGOT).rarity(Rarity.EPIC)
					.component(ModComponents.EVIL_BANE, HOLY_RAY_BANE));

	public static final Item FEATHER_DUSTER = item("feather_duster", FeatherDusterItem::new,
			new Item.Properties().stacksTo(1).durability(520).repairable(Crows.CROW_FEATHER).rarity(Rarity.RARE));

	public static final Item SOUL_GALE = item("soul_gale", SoulGaleItem::new,
			new Item.Properties().stacksTo(1).durability(840).repairable(Souls.SOUL_CHARGE).rarity(Rarity.EPIC)
					.component(SOUL_CHARGE, 0));

	// --- Packets -----------------------------------------------------------------------------------------------
	/** Clientbound radiant golden beam fired by the Holy Ray. */
	public record HolyRayBeamPayload(int shooterId, Vec3 from, Vec3 to, boolean smoteEvil) implements CustomPacketPayload {
		public static final Type<HolyRayBeamPayload> TYPE = new Type<>(MyMod.id("holy_ray_beam"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HolyRayBeamPayload> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.shooterId);
					buf.writeDouble(p.from.x);
					buf.writeDouble(p.from.y);
					buf.writeDouble(p.from.z);
					buf.writeDouble(p.to.x);
					buf.writeDouble(p.to.y);
					buf.writeDouble(p.to.z);
					buf.writeBoolean(p.smoteEvil);
				},
				buf -> new HolyRayBeamPayload(
						buf.readVarInt(),
						new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
						new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
						buf.readBoolean()));

		@Override
		public Type<HolyRayBeamPayload> type() {
			return TYPE;
		}
	}

	private RangedFusions() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void sendHolyRayBeam(ServerLevel level, Player shooter, Vec3 from, Vec3 to, boolean smoteEvil) {
		HolyRayBeamPayload payload = new HolyRayBeamPayload(shooter.getId(), from, to, smoteEvil);
		for (ServerPlayer watcher : PlayerLookup.tracking(shooter)) {
			ServerPlayNetworking.send(watcher, payload);
		}
		if (shooter instanceof ServerPlayer self) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	public static void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(HolyRayBeamPayload.TYPE, HolyRayBeamPayload.CODEC);

		ServerTickEvents.END_LEVEL_TICK.register(ChumCannonItem::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> ChumCannonItem.clear());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(CHUM_CANNON);
			output.accept(HARPOON_HOOKSHOT);
			output.accept(HOLY_RAY);
			output.accept(FEATHER_DUSTER);
			output.accept(SOUL_GALE);
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.FIREARMS_TAB_KEY).register(output -> {
			output.accept(CHUM_CANNON);
			output.accept(HARPOON_HOOKSHOT);
			output.accept(HOLY_RAY);
			output.accept(FEATHER_DUSTER);
			output.accept(SOUL_GALE);
		});
	}

	/** World-space weapon muzzle in front of the player's main hand. */
	public static Vec3 muzzlePos(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 right = new Vec3(-look.z, 0.0, look.x);
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
		Vec3 up = right.cross(look);
		double side = player.getMainArm() == HumanoidArm.LEFT ? -1.0 : 1.0;
		return eye.add(look.scale(0.95)).add(right.scale(0.28 * side)).add(up.scale(-0.18));
	}

	/** True if {@code attacker} can damage {@code target} (skips self, spectators, creative players, own pets, allies). */
	public static boolean canDamage(Entity attacker, LivingEntity target) {
		if (!target.isAlive() || target.isSpectator() || target == attacker) {
			return false;
		}
		if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		if (attacker != null && target instanceof OwnableEntity ownable && attacker.equals(ownable.getOwner())) {
			return false;
		}
		return attacker == null || !target.isAlliedTo(attacker);
	}

	/** Friendly target for Holy Ray blessing: other players (allied/non-hostile), villagers, iron golems, and own pets. */
	public static boolean isFriendly(Player shooter, LivingEntity target) {
		if (target == shooter || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		if (target instanceof AbstractVillager || target instanceof IronGolem) {
			return true;
		}
		if (target instanceof OwnableEntity ownable && shooter.equals(ownable.getOwner())) {
			return true;
		}
		if (target instanceof Player other) {
			return shooter.isAlliedTo(other) || shooter.getTeam() == null || other.getTeam() == null;
		}
		return false;
	}
}
