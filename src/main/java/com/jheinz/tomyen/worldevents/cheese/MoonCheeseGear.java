package com.jheinz.tomyen.worldevents.cheese;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.state.BlockState;

import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.exoskeleton.ExoSockets;

/**
 * Moon Cheese Armor Set (4 pieces), Moon Cheese Tools (5 tools), and the Lunar Cheese Grater.
 *
 * <ul>
 *   <li><b>Armor Set (Lunar Stride):</b> Passive low-gravity moon-bouncing with zero fall damage (wired into
 *       {@link com.jheinz.tomyen.equipment.ArmorSetBonuses}), plus Emergency Cheese Nibble when sneaking + right-clicking
 *       empty-handed while hungry.</li>
 *   <li><b>Tools:</b> Iron+ tier with 2s Lunar Gravity bounce on hit and fast Moon Cheese mining.</li>
 *   <li><b>Lunar Cheese Grater:</b> Steel-tier cheese shredder with 36x cheese mining speed, 2x wedge yield, and
 *       massive bonus damage + armor shredding against Moon Cheese Armor.</li>
 * </ul>
 */
public final class MoonCheeseGear {
	public static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	public static final TagKey<Item> REPAIR_TAG = TagKey.create(Registries.ITEM, MyMod.id("moon_cheese_repair"));
	public static final TagKey<Item> STEEL_REPAIR_TAG = TagKey.create(Registries.ITEM, MyMod.id("repairs_steel_drill"));

	/** Iron+ tier Moon Cheese Armor: durability mult 20, total 15 defense, enchantability 16, toughness 0.5. */
	public static final ArmorMaterial ARMOR_MATERIAL = new ArmorMaterial(
			20,
			Map.of(
					ArmorType.BOOTS, 2,
					ArmorType.LEGGINGS, 5,
					ArmorType.CHESTPLATE, 6,
					ArmorType.HELMET, 2,
					ArmorType.BODY, 6),
			16,
			SoundEvents.ARMOR_EQUIP_GOLD,
			0.5f,
			0.0f,
			REPAIR_TAG,
			ResourceKey.create(EquipmentAssets.ROOT_ID, MyMod.id("moon_cheese")));

	/** Iron+ tier Moon Cheese Tools: 420 durability, 7.5 speed, +2.5 attack bonus, 16 enchantability. */
	public static final ToolMaterial TOOL_MATERIAL = new ToolMaterial(
			BlockTags.INCORRECT_FOR_IRON_TOOL, 420, 7.5f, 2.5f, 16, REPAIR_TAG);

	/** Sturdy steel-tier material for the Lunar Cheese Grater: 500 durability, +1.0 attack bonus, 14 enchantability. */
	public static final ToolMaterial GRATER_MATERIAL = new ToolMaterial(
			BlockTags.INCORRECT_FOR_IRON_TOOL, 500, 7.0f, 1.0f, 14, STEEL_REPAIR_TAG);

	// --- Moon Cheese Armor (4 items) ---------------------------------------------------------------------------
	public static final Item MOON_CHEESE_HELMET = register("moon_cheese_helmet", MoonCheeseArmorItem::new,
			new Item.Properties().humanoidArmor(ARMOR_MATERIAL, ArmorType.HELMET));
	public static final Item MOON_CHEESE_CHESTPLATE = register("moon_cheese_chestplate", MoonCheeseArmorItem::new,
			new Item.Properties().humanoidArmor(ARMOR_MATERIAL, ArmorType.CHESTPLATE));
	public static final Item MOON_CHEESE_LEGGINGS = register("moon_cheese_leggings", MoonCheeseArmorItem::new,
			new Item.Properties().humanoidArmor(ARMOR_MATERIAL, ArmorType.LEGGINGS));
	public static final Item MOON_CHEESE_BOOTS = register("moon_cheese_boots", MoonCheeseArmorItem::new,
			new Item.Properties().humanoidArmor(ARMOR_MATERIAL, ArmorType.BOOTS));

	// --- Moon Cheese Tools (5 items) ---------------------------------------------------------------------------
	public static final Item MOON_CHEESE_SWORD = register("moon_cheese_sword", MoonCheeseToolItem::new,
			new Item.Properties().sword(TOOL_MATERIAL, 3.0f, -2.4f));
	public static final Item MOON_CHEESE_PICKAXE = register("moon_cheese_pickaxe", MoonCheeseToolItem::new,
			new Item.Properties().pickaxe(TOOL_MATERIAL, 1.0f, -2.8f));
	public static final Item MOON_CHEESE_AXE = register("moon_cheese_axe", MoonCheeseToolItem::new,
			new Item.Properties().axe(TOOL_MATERIAL, 6.0f, -3.1f));
	public static final Item MOON_CHEESE_SHOVEL = register("moon_cheese_shovel", MoonCheeseToolItem::new,
			new Item.Properties().shovel(TOOL_MATERIAL, 1.5f, -3.0f));
	public static final Item MOON_CHEESE_HOE = register("moon_cheese_hoe", MoonCheeseToolItem::new,
			new Item.Properties().hoe(TOOL_MATERIAL, -2.0f, -0.5f));

	// --- Bonus Tool: Lunar Cheese Grater (1 item) --------------------------------------------------------------
	/** Base 5.0 attack damage (1.0 player + 1.0 material + 3.0 bonus), fast -2.0 swing speed, 500 durability. */
	public static final Item LUNAR_CHEESE_GRATER = register("lunar_cheese_grater", LunarCheeseGraterItem::new,
			new Item.Properties().sword(GRATER_MATERIAL, 3.0f, -2.0f).rarity(Rarity.UNCOMMON));

	private static final int NIBBLE_DURABILITY_COST = 15;
	private static final int NIBBLE_MIN_REMAINING = 17; // Requires remaining > 16 so nibbling never breaks a piece.
	private static final int NIBBLE_COOLDOWN_TICKS = 20;
	private static final Map<UUID, Integer> NEXT_NIBBLE = new HashMap<>();

	/** C2S trigger sent when sneaking + right-clicking empty-handed while wearing Moon Cheese Armor and hungry. */
	public record CheeseNibble() implements CustomPacketPayload {
		public static final CheeseNibble INSTANCE = new CheeseNibble();
		public static final Type<CheeseNibble> TYPE = new Type<>(MyMod.id("moon_cheese_nibble"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CheeseNibble> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<CheeseNibble> type() {
			return TYPE;
		}
	}

	private MoonCheeseGear() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static boolean isCheeseBlock(BlockState state) {
		return state.is(MoonCheese.MOON_CHEESE_BLOCK) || state.is(MoonCheese.CRUSTED_MOON_CHEESE);
	}

	public static boolean isMoonCheeseArmor(Item item) {
		return item == MOON_CHEESE_HELMET || item == MOON_CHEESE_CHESTPLATE
				|| item == MOON_CHEESE_LEGGINGS || item == MOON_CHEESE_BOOTS;
	}

	public static boolean isMoonCheeseArmor(ItemStack stack) {
		return !stack.isEmpty() && isMoonCheeseArmor(stack.getItem());
	}

	/** Counts equipped armor slots (HEAD/CHEST/LEGS/FEET) wearing Moon Cheese Armor (0..4). */
	public static int countMoonCheeseArmor(LivingEntity entity) {
		int count = 0;
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (isMoonCheeseArmor(entity.getItemBySlot(slot))) {
				count++;
			}
		}
		return count;
	}

	/** Counts worn Moon Cheese Armor pieces in standard slots or socketed inside a worn exoskeleton with Set-Bonus Relay (0..4). */
	public static int piecesWorn(LivingEntity entity) {
		List<ItemStack> socketed = ExoSockets.socketedArmorForSetBonus(entity);
		int worn = 0;
		worn += wearsPiece(entity, EquipmentSlot.HEAD, MOON_CHEESE_HELMET, socketed) ? 1 : 0;
		worn += wearsPiece(entity, EquipmentSlot.CHEST, MOON_CHEESE_CHESTPLATE, socketed) ? 1 : 0;
		worn += wearsPiece(entity, EquipmentSlot.LEGS, MOON_CHEESE_LEGGINGS, socketed) ? 1 : 0;
		worn += wearsPiece(entity, EquipmentSlot.FEET, MOON_CHEESE_BOOTS, socketed) ? 1 : 0;
		return worn;
	}

	/** Whether the entity has at least one Moon Cheese Armor piece available for Emergency Cheese Nibble. */
	public static boolean canNibbleArmor(LivingEntity entity) {
		if (countMoonCheeseArmor(entity) > 0) {
			return true;
		}
		if (!ExoSockets.hasAbilityConduit(entity)) {
			return false;
		}
		for (ItemStack stack : ExoSockets.socketedArmor(entity)) {
			if (isMoonCheeseArmor(stack)) {
				return true;
			}
		}
		return false;
	}

	private static boolean wearsPiece(LivingEntity entity, EquipmentSlot slot, Item piece, List<ItemStack> socketed) {
		return entity.getItemBySlot(slot).is(piece) || socketed.stream().anyMatch(stack -> stack.is(piece));
	}

	public static boolean wearsFullSet(LivingEntity entity) {
		return piecesWorn(entity) >= 4;
	}

	/**
	 * Emergency Cheese Nibble: Sneak + Right-Click with an empty main hand when wearing at least 1 Moon Cheese armor
	 * piece and hungry. Nibbles 15 durability off the highest-remaining-durability piece (requiring > 16 remaining so
	 * it never breaks a piece), restores 4 hunger + 0.6 saturation, plays eat sound, and bursts cheese crumbs.
	 */
	public static boolean tryEmergencyNibble(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()
				|| !player.isShiftKeyDown()
				|| !player.getMainHandItem().isEmpty()
				|| !player.canEat(false)) {
			return false;
		}
		ServerLevel level = player.level();
		int now = level.getServer().getTickCount();
		if (NEXT_NIBBLE.getOrDefault(player.getUUID(), 0) > now) {
			return false;
		}

		EquipmentSlot bestSlot = null;
		ItemStack bestStack = ItemStack.EMPTY;
		boolean bestFromSocket = false;
		int bestRemaining = 0;

		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack worn = player.getItemBySlot(slot);
			if (isMoonCheeseArmor(worn) && worn.isDamageableItem()) {
				int remaining = worn.getMaxDamage() - worn.getDamageValue();
				if (remaining >= NIBBLE_MIN_REMAINING && remaining > bestRemaining) {
					bestRemaining = remaining;
					bestSlot = slot;
					bestStack = worn;
					bestFromSocket = false;
				}
			}
		}
		if (ExoSockets.hasAbilityConduit(player)) {
			for (ItemStack socketed : ExoSockets.socketedArmor(player)) {
				if (isMoonCheeseArmor(socketed) && socketed.isDamageableItem()) {
					int remaining = socketed.getMaxDamage() - socketed.getDamageValue();
					EquipmentSlot slot = ExoSockets.armorSlot(socketed);
					if (slot != null && remaining >= NIBBLE_MIN_REMAINING && remaining > bestRemaining) {
						bestRemaining = remaining;
						bestSlot = slot;
						bestStack = socketed;
						bestFromSocket = true;
					}
				}
			}
		}
		if (bestSlot == null || bestStack.isEmpty()) {
			return false;
		}

		NEXT_NIBBLE.put(player.getUUID(), now + NIBBLE_COOLDOWN_TICKS);
		if (bestFromSocket) {
			ExoSockets.damageAbilityItem(player, bestSlot, bestStack.getItem(), NIBBLE_DURABILITY_COST);
		} else {
			bestStack.hurtAndBreak(NIBBLE_DURABILITY_COST, player, bestSlot);
		}
		player.getFoodData().eat(4, 0.6f);

		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.9f, 0.95f + level.getRandom().nextFloat() * 0.2f);
		level.sendParticles(
				new BlockParticleOption(ParticleTypes.BLOCK, MoonCheese.MOON_CHEESE_BLOCK.defaultBlockState()),
				player.getX(), player.getEyeY() - 0.15, player.getZ(),
				16, 0.25, 0.18, 0.25, 0.08);
		player.sendOverlayMessage(Component.translatable("message.tomyen.moon_cheese.nibble")
				.withStyle(ChatFormatting.YELLOW));
		return true;
	}

	public static void initialize() {
		PayloadTypeRegistry.serverboundPlay().register(CheeseNibble.TYPE, CheeseNibble.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CheeseNibble.TYPE, (payload, context) ->
				tryEmergencyNibble(context.player()));

		// Also catch Sneak + Right-Click against a block with an empty main hand so it works reliably everywhere.
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
				return InteractionResult.PASS;
			}
			if (!player.canEat(false) || !canNibbleArmor(player)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer && tryEmergencyNibble(serverPlayer)) {
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		ServerPlayerEvents.LEAVE.register(player -> NEXT_NIBBLE.remove(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NEXT_NIBBLE.clear());

		// Vanilla Creative Tabs (TOMYEN's All Items & Melee/Metals tabs automatically include these too).
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output ->
				output.insertAfter(Items.GOLDEN_HOE,
						MOON_CHEESE_SHOVEL, MOON_CHEESE_PICKAXE, MOON_CHEESE_AXE, MOON_CHEESE_HOE, LUNAR_CHEESE_GRATER));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.insertAfter(Items.GOLDEN_SWORD, MOON_CHEESE_SWORD, LUNAR_CHEESE_GRATER);
			output.insertAfter(Items.GOLDEN_AXE, MOON_CHEESE_AXE);
			output.insertAfter(Items.GOLDEN_BOOTS,
					MOON_CHEESE_HELMET, MOON_CHEESE_CHESTPLATE, MOON_CHEESE_LEGGINGS, MOON_CHEESE_BOOTS);
		});
	}
}
