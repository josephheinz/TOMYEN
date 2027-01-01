package com.jheinz.tomyen.exoskeleton;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.neuralink.NeuralinkItem;

/**
 * A powered exoskeleton: a frame over the whole body. It goes in the chest slot but takes up every armor slot,
 * so the head, legs and feet must be empty to put it on and nothing can go in them while it's worn (see
 * {@link #refusal}), not even a Neuralink. Armor goes in its sockets instead: {@link #BASE_SOCKETS_MK1} on Mk I
 * or {@link #BASE_SOCKETS_MK2} on Mk II, expandable by up to {@link #MAX_BONUS_SOCKETS} via Aux Socket Rails
 * (up to {@link #MAX_SOCKETS} total), each holding a module, or a piece of armor or an elytra that the frame wears
 * for you (see {@link ExoSockets}). An exoskeleton with nothing socketed is also the frame power armor is worn over
 * (see {@link com.jheinz.tomyen.powerarmor.PowerArmor}), whose helmet has Neuralink sockets of its own.
 */
public class ExoskeletonItem extends Item {
	// Mk I stats: full iron is 15 armor / 0 toughness, diamond 20 / 8.
	public static final double ARMOR = 18.0;
	public static final double TOUGHNESS = 3.0;
	public static final double KNOCKBACK_RESISTANCE = 0.2;
	/** Fraction of movement speed lost on Mk I. */
	public static final double SPEED_PENALTY = 0.05;
	/** Around a diamond chestplate's: the suit is one piece, so it takes the wear of one piece in a set. */
	public static final int DURABILITY = 560;

	// Mk II stats: alloyed chassis, zero speed penalty, higher toughness/knockback resistance & durability.
	public static final double MK2_ARMOR = 18.0;
	public static final double MK2_TOUGHNESS = 5.0;
	public static final double MK2_KNOCKBACK_RESISTANCE = 0.25;
	public static final int MK2_DURABILITY = 920;

	public static final int BASE_SOCKETS_MK1 = ExoSockets.COUNT;
	public static final int BASE_SOCKETS_MK2 = 8;
	public static final int MAX_BONUS_SOCKETS = 2;
	public static final int MAX_SOCKETS = ExoSockets.MAX_COUNT;

	public static final TagKey<Item> REPAIRS_MK2 = TagKey.create(Registries.ITEM, MyMod.id("repairs_exoskeleton_mk2"));

	private static final Component TITLE_MK1 = Component.translatable("container.tomyen.exoskeleton");
	private static final Component TITLE_MK2 = Component.translatable("container.tomyen.exoskeleton_mk2");
	/** The armor slots the suit fills besides its own. */
	private static final List<EquipmentSlot> COVERED = List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET);

	private final int baseSockets;
	private final boolean mk2;

	public ExoskeletonItem(Properties properties) {
		this(properties, BASE_SOCKETS_MK1, false);
	}

	public ExoskeletonItem(Properties properties, int baseSockets, boolean mk2) {
		super(properties);
		this.baseSockets = baseSockets;
		this.mk2 = mk2;
	}

	public int baseSockets() {
		return baseSockets;
	}

	public boolean isMk2() {
		return mk2;
	}

	/** Bonus sockets installed via Aux Socket Rails (0..{@link #MAX_BONUS_SOCKETS}). */
	public static int bonusSockets(ItemStack suit) {
		return Mth.clamp(suit.getOrDefault(ModComponents.EXO_BONUS_SOCKETS, 0), 0, MAX_BONUS_SOCKETS);
	}

	public static void setBonusSockets(ItemStack suit, int bonus) {
		int clamped = Mth.clamp(bonus, 0, MAX_BONUS_SOCKETS);
		if (clamped <= 0) {
			suit.remove(ModComponents.EXO_BONUS_SOCKETS);
		} else {
			suit.set(ModComponents.EXO_BONUS_SOCKETS, clamped);
		}
	}

	/** Returns the given suit stack with +1 bonus socket installed (clamped to {@link #MAX_BONUS_SOCKETS}). */
	public static ItemStack addBonusSocket(ItemStack suit) {
		setBonusSockets(suit, bonusSockets(suit) + 1);
		return suit;
	}

	/** Total socket capacity of this exoskeleton (base + Aux Socket Rails, capped at {@link #MAX_SOCKETS}). */
	public static int socketCount(ItemStack suit) {
		if (suit.getItem() instanceof ExoskeletonItem exo) {
			return Math.min(MAX_SOCKETS, exo.baseSockets + bonusSockets(suit));
		}
		return ExoSockets.COUNT;
	}

	/** The Mk I suit's base stats: equipped to the chest, repaired with iron ingots. */
	public static Item.Properties properties() {
		Identifier id = MyMod.id("exoskeleton");
		ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
				.add(Attributes.ARMOR, new AttributeModifier(id, ARMOR, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
				.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, TOUGHNESS, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.CHEST)
				.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.CHEST)
				.add(Attributes.MOVEMENT_SPEED, new AttributeModifier(id, -SPEED_PENALTY, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
						EquipmentSlotGroup.CHEST)
				.build();
		// No equipment asset: the frame is drawn in code (ExoskeletonRenderer), not as an armor texture.
		return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).durability(DURABILITY).repairable(Items.IRON_INGOT)
				.attributes(attributes)
				.component(DataComponents.EQUIPPABLE,
						Equippable.builder(EquipmentSlot.CHEST).setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE).build());
	}

	/** The Mk II suit's stats: 8 base sockets, 18 armor, 5 toughness, 0.25 KB resist, no speed penalty, 920 durability. */
	public static Item.Properties mk2Properties() {
		Identifier id = MyMod.id("exoskeleton_mk2");
		ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
				.add(Attributes.ARMOR, new AttributeModifier(id, MK2_ARMOR, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
				.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, MK2_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.CHEST)
				.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, MK2_KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.CHEST)
				.build();
		return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).durability(MK2_DURABILITY).repairable(REPAIRS_MK2)
				.attributes(attributes)
				.component(DataComponents.EQUIPPABLE,
						Equippable.builder(EquipmentSlot.CHEST).setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE).build());
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player.isSecondaryUseActive()) {
			// Equips it; the slot rules are checked where every equip goes through (see EquippableExoskeletonMixin).
			return super.use(level, player, hand);
		}
		if (player instanceof ServerPlayer serverPlayer) {
			Component title = mk2 ? TITLE_MK2 : TITLE_MK1;
			serverPlayer.openMenu(new SimpleMenuProvider((containerId, inventory, user) -> new ExoskeletonMenu(containerId, inventory, hand), title));
		}
		return InteractionResult.SUCCESS;
	}

	public static boolean isWearing(LivingEntity entity) {
		return entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ExoskeletonItem;
	}

	/** Whether {@code entity} wears an Exoskeleton Mk II frame. */
	public static boolean isWearingMk2(LivingEntity entity) {
		return entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ExoskeletonItem exo && exo.isMk2();
	}

	/** Whether {@code entity} has an active Cryo-Loop Radiator module (exposed for Neuralink heat synergy & radiation/thermal checks). */
	public static boolean hasCryoLoop(LivingEntity entity) {
		return activeModules(entity).contains(ExoModule.CRYO_LOOP);
	}

	/**
	 * Why a stack can't go in one of an entity's armor slots because of the exoskeleton, or null if the suit
	 * doesn't stand in the way: the suit needs the head, legs and feet clear, and while it's worn they stay that way.
	 */
	public static @Nullable Component refusal(LivingEntity entity, ItemStack stack, EquipmentSlot slot) {
		if (stack.isEmpty()) {
			return null;
		}
		if (slot == EquipmentSlot.CHEST && stack.getItem() instanceof ExoskeletonItem) {
			for (EquipmentSlot covered : COVERED) {
				if (!mayStayWithSuit(stack, entity.getItemBySlot(covered), covered)) {
					return Component.translatable("item.tomyen.exoskeleton.slots_occupied");
				}
			}
			return null;
		}
		if (COVERED.contains(slot) && isWearing(entity)
				&& !mayStayWithSuit(entity.getItemBySlot(EquipmentSlot.CHEST), stack, slot)) {
			return Component.translatable("item.tomyen.exoskeleton.slot_blocked");
		}
		return null;
	}

	/** Whether a worn stack is allowed in a covered slot while the suit is on: nothing, or a Neuralink on the head with Neuralink Bridge. */
	static boolean mayStayWithSuit(ItemStack suit, ItemStack stack, EquipmentSlot slot) {
		if (stack.isEmpty()) {
			return true;
		}
		return slot == EquipmentSlot.HEAD
				&& stack.getItem() instanceof NeuralinkItem
				&& modules(suit).contains(ExoModule.NEURALINK_INTERFACE);
	}

	static List<EquipmentSlot> coveredSlots() {
		return COVERED;
	}

	/** The modules installed in an exoskeleton stack. */
	public static Set<ExoModule> modules(ItemStack suit) {
		Set<ExoModule> modules = EnumSet.noneOf(ExoModule.class);
		suit.getOrDefault(ModComponents.EXOSKELETON_MODULES, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
				.forEach(stack -> {
					if (stack.getItem() instanceof ExoModuleItem module) {
						modules.add(module.module());
					}
				});
		return modules;
	}

	/** The modules working for an entity: those in the exoskeleton it wears, if it wears one. */
	public static Set<ExoModule> activeModules(LivingEntity entity) {
		ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
		return chest.getItem() instanceof ExoskeletonItem ? modules(chest) : EnumSet.noneOf(ExoModule.class);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
			TooltipFlag flag) {
		int capacity = socketCount(stack);
		int bonus = bonusSockets(stack);
		List<ItemStack> socketed = ExoSockets.contents(stack).stream().filter(item -> !item.isEmpty()).toList();
		Component socketHeader = bonus > 0
				? Component.translatable("item.tomyen.exoskeleton.sockets_expanded", socketed.size(), capacity, bonus)
				: Component.translatable("item.tomyen.exoskeleton.sockets", socketed.size(), capacity);
		tooltip.accept(socketHeader.copy().withStyle(ChatFormatting.GOLD));
		if (mk2) {
			tooltip.accept(Component.translatable("item.tomyen.exoskeleton_mk2.synergy").withStyle(ChatFormatting.AQUA));
		}
		if (socketed.isEmpty()) {
			tooltip.accept(Component.translatable("item.tomyen.exoskeleton.nothing_socketed").withStyle(ChatFormatting.DARK_GRAY));
		}
		for (ItemStack item : socketed) {
			if (item.getItem() instanceof ExoModuleItem module) {
				tooltip.accept(Component.literal("▪ ").append(module.module().displayName()).withColor(module.module().color()));
			} else {
				tooltip.accept(Component.literal("▪ ").append(Component.translatable("item.tomyen.exoskeleton.socketed", item.getHoverName(),
						socketKind(item))).withStyle(ChatFormatting.GRAY));
			}
		}
		tooltip.accept(Component.translatable("item.tomyen.exoskeleton.full_body").withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("item.tomyen.exoskeleton.open").withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("item.tomyen.exoskeleton.wear").withStyle(ChatFormatting.GRAY));
	}

	/** What a socketed stack is there as: a module, a Neuralink, gear, an elytra, or the armor for one slot. */
	public static Component socketKind(ItemStack socketed) {
		if (socketed.getItem() instanceof NeuralinkItem) {
			return Component.translatable("container.tomyen.exoskeleton.kind.neuralink");
		}
		if (ExoSockets.isGear(socketed)) {
			return Component.translatable("container.tomyen.exoskeleton.kind.gear");
		}
		EquipmentSlot slot = ExoSockets.armorSlot(socketed);
		if (slot == null) {
			return Component.translatable("container.tomyen.exoskeleton.kind.module");
		}
		String kind = ExoSockets.isGlider(socketed) ? "elytra" : slot.getSerializedName();
		return Component.translatable("container.tomyen.exoskeleton.kind." + kind);
	}

	/** Compact uppercase badge for the 2-column industrial GUI (HEAD, CHEST, LEGS, FEET, WING, GEAR, LINK, MOD). */
	public static String compactSocketKind(ItemStack socketed) {
		if (socketed.getItem() instanceof NeuralinkItem) {
			return "LINK";
		}
		if (ExoSockets.isGear(socketed)) {
			return "GEAR";
		}
		EquipmentSlot slot = ExoSockets.armorSlot(socketed);
		if (slot == null) {
			return "MOD";
		}
		if (ExoSockets.isGlider(socketed)) {
			return "WING";
		}
		return switch (slot) {
			case HEAD -> "HEAD";
			case CHEST -> "CHEST";
			case LEGS -> "LEGS";
			case FEET -> "FEET";
			default -> "ARMOR";
		};
	}
}
