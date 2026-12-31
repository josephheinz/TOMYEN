package com.jheinz.tomyen.arsenal.heavy;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import com.jheinz.tomyen.ModCreativeTabs;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.froststeel.Froststeel;
import com.jheinz.tomyen.magmasteel.Magmasteel;
import com.jheinz.tomyen.meteorite.StarSteel;
import com.jheinz.tomyen.tungsten.Tungsten;

/**
 * Backlog #3 — Five Oversized Monster Hunter-Style Heavy Weapons, each with a sculpted 3D model and bespoke active
 * combat kit:
 * <ul>
 * <li>{@link SlagBreakerMaulItem} (Magmasteel): sweeping molten furnace warhammer + 3-stage charged molten ground slam.
 * <li>{@link GlacierPikeItem} (Froststeel): long-reach cryo-thruster crystal halberd + rocket impale charge &amp; 2x wall-slam shatter.
 * <li>{@link PistonPilebunkerItem} (Steel / Copper Pneumatic): arm-mounted hydraulic spike ram + explosive armor-piercing shield-break punch.
 * <li>{@link StarCleaverItem} (Star Steel): cosmic split-blade greatsword + Gravity Charge (0..5) leaping gravity pull &amp; starlight cleave.
 * <li>{@link TectonicSawAxeItem} (Tungsten Carbide + Oil): revving chainsaw-greataxe that shreds mobs &amp; chews wood/stone blocks.
 * </ul>
 */
public final class HeavyWeapons {
	private static final TagKey<Item> REPAIRS_STEEL = TagKey.create(Registries.ITEM, MyMod.id("repairs_steel_drill"));

	/** Stored Gravity Charge (0..5) on the Star-Cleaver, built by melee hits and consumed by Leaping Gravity Cleave. */
	public static final DataComponentType<Integer> GRAVITY_CHARGE = component(
			"star_cleaver_gravity_charge", Codec.INT, ByteBufCodecs.VAR_INT);

	// --- Tool Materials ----------------------------------------------------------------------------------------

	public static final ToolMaterial MAGMA_HEAVY = new ToolMaterial(
			BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1350, 7.5f, 3.0f, 20, Magmasteel.REPAIRS);
	public static final ToolMaterial FROST_HEAVY = new ToolMaterial(
			BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1450, 7.5f, 3.0f, 16, Froststeel.REPAIRS);
	public static final ToolMaterial PNEUMATIC_STEEL = new ToolMaterial(
			BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1500, 8.0f, 3.0f, 14, REPAIRS_STEEL);
	public static final ToolMaterial STAR_HEAVY = new ToolMaterial(
			BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2600, 9.5f, 4.0f, 18, StarSteel.REPAIR_MATERIALS);
	public static final ToolMaterial CARBIDE_HEAVY = new ToolMaterial(
			BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3200, 11.5f, 4.0f, 14, Tungsten.TOOL_MATERIALS);

	// --- Items -------------------------------------------------------------------------------------------------

	/** Slag-Breaker Maul: 11.5 dmg @ 0.85/s, +0.75 reach, shield-bashing, fire-resistant. */
	public static final Item SLAG_BREAKER_MAUL = item("slag_breaker_maul", SlagBreakerMaulItem::new,
			heavyProperties(MAGMA_HEAVY, 7.5f, -3.15f, 0.75, 3.0f, "slag_breaker_maul")
					.fireResistant()
					.rarity(Rarity.RARE));

	/** Glacier Pike: 9.5 dmg @ 1.0/s, +1.5 reach, frost halberd. */
	public static final Item GLACIER_PIKE = item("glacier_pike", GlacierPikeItem::new,
			heavyProperties(FROST_HEAVY, 5.5f, -3.0f, 1.5, 1.5f, "glacier_pike")
					.rarity(Rarity.RARE));

	/** Piston Pilebunker: 9.0 dmg @ 1.55/s fast heavy pneumatic jabs, heavy shield-breaker. */
	public static final Item PISTON_PILEBUNKER = item("piston_pilebunker", PistonPilebunkerItem::new,
			heavyProperties(PNEUMATIC_STEEL, 5.0f, -2.45f, 0.25, 5.0f, "piston_pilebunker")
					.rarity(Rarity.RARE));

	/** Star-Cleaver: 13.0 dmg @ 0.95/s, +1.25 reach, fire-resistant cosmic greatsword. */
	public static final Item STAR_CLEAVER = item("star_cleaver", StarCleaverItem::new,
			heavyProperties(STAR_HEAVY, 8.0f, -3.05f, 1.25, 2.0f, "star_cleaver")
					.fireResistant()
					.rarity(Rarity.EPIC));

	/** Tectonic Saw-Axe: 11.0 dmg @ 0.90/s, +0.75 reach, axe + pickaxe mining hybrid. */
	public static final Item TECTONIC_SAW_AXE = item("tectonic_saw_axe", TectonicSawAxeItem::new,
			sawAxeProperties(CARBIDE_HEAVY, 6.0f, -3.1f, 0.75));

	private HeavyWeapons() {
	}

	private static Item.Properties heavyProperties(ToolMaterial material, float attackBonus, float attackSpeed,
			double extraReach, float shieldDisableSeconds, String idPath) {
		ItemAttributeModifiers.Builder attrs = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
						attackBonus + material.attackDamageBonus(), AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
						attackSpeed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		if (extraReach > 0.0) {
			attrs.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(MyMod.id(idPath + "_reach"),
					extraReach, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return new Item.Properties()
				.sword(material, attackBonus, attackSpeed)
				.attributes(attrs.build())
				.component(DataComponents.WEAPON, new Weapon(1, shieldDisableSeconds));
	}

	private static Item.Properties sawAxeProperties(ToolMaterial material, float attackBonus, float attackSpeed, double extraReach) {
		var blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
		Tool hybridTool = new Tool(List.of(
				Tool.Rule.deniesDrops(blocks.getOrThrow(material.incorrectBlocksForDrops())),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_AXE), material.speed()),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_PICKAXE), material.speed() * 0.9f)),
				1.0f, 1, true);
		ItemAttributeModifiers attrs = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
						attackBonus + material.attackDamageBonus(), AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
						attackSpeed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(MyMod.id("tectonic_saw_axe_reach"),
						extraReach, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.build();
		return new Item.Properties()
				.axe(material, attackBonus, attackSpeed)
				.component(DataComponents.TOOL, hybridTool)
				.component(DataComponents.WEAPON, new Weapon(1, 3.5f))
				.attributes(attrs)
				.rarity(Rarity.EPIC);
	}

	private static <T> DataComponentType<T> component(String name, Codec<T> codec, StreamCodec<? super ByteBuf, T> streamCodec) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MyMod.id(name),
				DataComponentType.<T>builder().persistent(codec).networkSynchronized(streamCodec).build());
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MyMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	/** Safe target predicate: excludes self, allies, owned pets, marker stands, and non-harmable players. */
	public static boolean canHit(Player owner, LivingEntity target) {
		return target != owner && target.isAlive() && !owner.isAlliedTo(target)
				&& !(target instanceof ArmorStand stand && stand.isMarker())
				&& !(target instanceof OwnableEntity pet && owner.equals(pet.getOwner()))
				&& !(target instanceof Player other && (other.isSpectator() || !owner.canHarmPlayer(other)));
	}

	/** Normalized horizontal facing vector for ground slams, charges, and cleaves. */
	public static Vec3 flatLook(LivingEntity entity) {
		float yaw = entity.getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
	}

	/** Appends the Heavy Weapon header plus Left-Click and Right-Click active ability lines. */
	public static void appendAbilityTooltip(Consumer<Component> tooltip, ChatFormatting accent,
			String leftKey, String rightKey, String extraKey) {
		tooltip.accept(Component.translatable("tooltip.tomyen.heavy_weapon.tag").withStyle(accent));
		tooltip.accept(Component.translatable(leftKey).withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable(rightKey).withStyle(ChatFormatting.GOLD));
		if (extraKey != null) {
			tooltip.accept(Component.translatable(extraKey).withStyle(ChatFormatting.DARK_AQUA));
		}
	}

	public static void initialize() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			GlacierPikeItem.tick(level);
			PistonPilebunkerItem.tick(level);
			StarCleaverItem.tick(level);
			TectonicSawAxeItem.tick(level);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			GlacierPikeItem.clear();
			PistonPilebunkerItem.clear();
			StarCleaverItem.clear();
			TectonicSawAxeItem.clear();
		});
		CreativeModeTabEvents.modifyOutputEvent(ModCreativeTabs.MELEE_METALS_TAB_KEY).register(output -> {
			output.accept(SLAG_BREAKER_MAUL);
			output.accept(GLACIER_PIKE);
			output.accept(PISTON_PILEBUNKER);
			output.accept(STAR_CLEAVER);
			output.accept(TECTONIC_SAW_AXE);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output ->
				output.insertAfter(Items.MACE, SLAG_BREAKER_MAUL, GLACIER_PIKE, PISTON_PILEBUNKER, STAR_CLEAVER, TECTONIC_SAW_AXE));
	}
}
