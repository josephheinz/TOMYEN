package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.equipment.Equippable;

import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.MyMod;

/**
 * Wynncraft-style rolled gear modifiers decrypted from an Encrypted Data Drive at a Data Center Cluster Terminal.
 * Every stat roll is backed by real vanilla {@link DataComponents#ATTRIBUTE_MODIFIERS} so all bonuses genuinely apply
 * in gameplay, accompanied by a crisp rarity tier header and colored stat lines on the tooltip.
 */
public record RolledStats(RarityTier tier, List<StatRoll> rolls) {
	public enum RarityTier implements StringRepresentable {
		COMMON("common", "Common", ChatFormatting.WHITE, Rarity.COMMON, 2, 0.45, 0.70),
		RARE("rare", "Rare", ChatFormatting.AQUA, Rarity.UNCOMMON, 2, 0.65, 0.85),
		EPIC("epic", "Epic", ChatFormatting.LIGHT_PURPLE, Rarity.RARE, 3, 0.80, 0.95),
		MYTHIC("mythic", "Mythic", ChatFormatting.GOLD, Rarity.EPIC, 3, 0.92, 1.00);

		public static final Codec<RarityTier> CODEC = StringRepresentable.fromEnum(RarityTier::values);
		public static final StreamCodec<ByteBuf, RarityTier> STREAM_CODEC =
				ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], RarityTier::ordinal);

		private final String id;
		private final String label;
		private final ChatFormatting color;
		private final Rarity vanillaRarity;
		private final int rollCount;
		private final double minScale;
		private final double maxScale;

		RarityTier(String id, String label, ChatFormatting color, Rarity vanillaRarity, int rollCount, double minScale, double maxScale) {
			this.id = id;
			this.label = label;
			this.color = color;
			this.vanillaRarity = vanillaRarity;
			this.rollCount = rollCount;
			this.minScale = minScale;
			this.maxScale = maxScale;
		}

		@Override
		public String getSerializedName() {
			return id;
		}

		public String label() {
			return label;
		}

		public ChatFormatting color() {
			return color;
		}

		public Rarity vanillaRarity() {
			return vanillaRarity;
		}

		public int rollCount() {
			return rollCount;
		}

		public double minScale() {
			return minScale;
		}

		public double maxScale() {
			return maxScale;
		}
	}

	public enum StatType implements StringRepresentable {
		ATTACK_DAMAGE("attack_damage", "Attack Damage", Attributes.ATTACK_DAMAGE, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.08, 0.28, true),
		ATTACK_SPEED("attack_speed", "Attack Speed", Attributes.ATTACK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.08, 0.25, true),
		MINING_SPEED("mining_speed", "Mining Speed", Attributes.BLOCK_BREAK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.10, 0.32, true),
		MAX_HEALTH("max_health", "Max Health", Attributes.MAX_HEALTH, AttributeModifier.Operation.ADD_VALUE, 1.0, 6.0, false),
		MOVEMENT_SPEED("movement_speed", "Movement Speed", Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.04, 0.16, true),
		ARMOR("armor", "Armor", Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, 1.0, 4.0, false),
		ARMOR_TOUGHNESS("armor_toughness", "Armor Toughness", Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, 1.0, 3.0, false),
		KNOCKBACK_RESIST("knockback_resist", "Knockback Resist", Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE, 0.05, 0.20, true),
		LUCK("luck", "Loot Luck", Attributes.LUCK, AttributeModifier.Operation.ADD_VALUE, 0.5, 2.5, false);

		public static final Codec<StatType> CODEC = StringRepresentable.fromEnum(StatType::values);
		public static final StreamCodec<ByteBuf, StatType> STREAM_CODEC =
				ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], StatType::ordinal);

		private final String id;
		private final String label;
		private final Holder<Attribute> attribute;
		private final AttributeModifier.Operation operation;
		private final double minBase;
		private final double maxBase;
		private final boolean percent;

		StatType(String id, String label, Holder<Attribute> attribute, AttributeModifier.Operation operation,
				double minBase, double maxBase, boolean percent) {
			this.id = id;
			this.label = label;
			this.attribute = attribute;
			this.operation = operation;
			this.minBase = minBase;
			this.maxBase = maxBase;
			this.percent = percent;
		}

		@Override
		public String getSerializedName() {
			return id;
		}

		public String label() {
			return label;
		}

		public Holder<Attribute> attribute() {
			return attribute;
		}

		public AttributeModifier.Operation operation() {
			return operation;
		}

		public boolean percent() {
			return percent;
		}

		public double rollValue(RarityTier tier, RandomSource random) {
			double scale = tier.minScale() + random.nextDouble() * (tier.maxScale() - tier.minScale());
			double raw = minBase + (maxBase - minBase) * scale;
			if (percent) {
				// Clean whole percentage points (e.g. +14%, +18%)
				return Math.max(0.01, Math.round(raw * 100.0) / 100.0);
			}
			if (this == LUCK) {
				return Math.round(raw * 2.0) / 2.0; // 0.5 steps
			}
			return Math.max(1.0, Math.round(raw)); // Whole integer points (+2 Max Health, +3 Armor)
		}

		public boolean isHighRoll(double value) {
			return value >= minBase + (maxBase - minBase) * 0.85;
		}

		public String formatValue(double value) {
			if (percent) {
				return "+" + Math.round(value * 100.0) + "% " + label;
			}
			if (value == Math.floor(value)) {
				return "+" + (int) value + " " + label;
			}
			return String.format(Locale.ROOT, "+%.1f %s", value, label);
		}
	}

	public record StatRoll(StatType type, double value) {
		public static final Codec<StatRoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				StatType.CODEC.fieldOf("type").forGetter(StatRoll::type),
				Codec.DOUBLE.fieldOf("value").forGetter(StatRoll::value)
		).apply(instance, StatRoll::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, StatRoll> STREAM_CODEC = StreamCodec.composite(
				StatType.STREAM_CODEC, StatRoll::type,
				ByteBufCodecs.DOUBLE, StatRoll::value,
				StatRoll::new);
	}

	public static final Codec<RolledStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			RarityTier.CODEC.fieldOf("tier").forGetter(RolledStats::tier),
			StatRoll.CODEC.listOf().fieldOf("rolls").forGetter(RolledStats::rolls)
	).apply(instance, RolledStats::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, RolledStats> STREAM_CODEC = StreamCodec.composite(
			RarityTier.STREAM_CODEC, RolledStats::tier,
			StatRoll.STREAM_CODEC.apply(ByteBufCodecs.list()), RolledStats::rolls,
			RolledStats::new);

	private static final String MODIFIER_PREFIX = "rolled.";

	public static @Nullable RolledStats of(ItemStack stack) {
		return stack.isEmpty() ? null : stack.get(ModComponents.ROLLED_STATS);
	}

	/**
	 * Applies {@code stats} onto {@code stack}, preserving all built-in item attribute modifiers (base weapon damage,
	 * attack speed, armor points, toughness) and adding each rolled stat to the item's {@link DataComponents#ATTRIBUTE_MODIFIERS}.
	 */
	public static ItemStack apply(ItemStack stack, RolledStats stats) {
		stack.set(ModComponents.ROLLED_STATS, stats);
		stack.set(DataComponents.RARITY, stats.tier().vanillaRarity());

		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		EquipmentSlotGroup group = equippable != null
				? EquipmentSlotGroup.bySlot(equippable.slot())
				: EquipmentSlotGroup.MAINHAND;

		ItemAttributeModifiers base = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> kept = new ArrayList<>();
		for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
			if (!(entry.modifier().id().getNamespace().equals(MyMod.MOD_ID)
					&& entry.modifier().id().getPath().startsWith(MODIFIER_PREFIX))) {
				kept.add(entry);
			}
		}
		ItemAttributeModifiers updated = new ItemAttributeModifiers(List.copyOf(kept));
		for (StatRoll roll : stats.rolls()) {
			Identifier id = MyMod.id(MODIFIER_PREFIX + group.getSerializedName() + "." + roll.type().getSerializedName());
			AttributeModifier mod = new AttributeModifier(id, roll.value(), roll.type().operation());
			updated = updated.withModifierAdded(roll.type().attribute(), mod, group);
		}
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, updated);
		return stack;
	}

	/** Generates a random set of 2-3 non-duplicate rolls appropriate to the gear category. */
	public static RolledStats generate(RarityTier tier, List<StatType> pool, RandomSource random) {
		List<StatType> available = new ArrayList<>(pool);
		List<StatRoll> chosen = new ArrayList<>();
		int count = tier == RarityTier.RARE ? (random.nextBoolean() ? 3 : 2) : tier.rollCount();
		count = Math.min(count, available.size());
		for (int i = 0; i < count; i++) {
			StatType picked = available.remove(random.nextInt(available.size()));
			chosen.add(new StatRoll(picked, picked.rollValue(tier, random)));
		}
		return new RolledStats(tier, List.copyOf(chosen));
	}

	public static TooltipProvider tooltip(RolledStats stats) {
		return (Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag, DataComponentGetter components) -> {
			tooltip.accept(Component.literal("[" + stats.tier().label().toUpperCase(Locale.ROOT) + "] ")
					.withStyle(stats.tier().color(), ChatFormatting.BOLD)
					.append(Component.translatable("tooltip.tomyen.rolled_stats.header").withStyle(ChatFormatting.GRAY)));
			for (StatRoll roll : stats.rolls()) {
				boolean star = roll.type().isHighRoll(roll.value());
				ChatFormatting col = star ? ChatFormatting.AQUA : ChatFormatting.GREEN;
				String line = "  " + roll.type().formatValue(roll.value()) + (star ? " ★" : "");
				tooltip.accept(Component.literal(line).withStyle(col));
			}
		};
	}
}
