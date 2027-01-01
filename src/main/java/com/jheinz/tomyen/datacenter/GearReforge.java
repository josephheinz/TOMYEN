package com.jheinz.tomyen.datacenter;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.equipment.Equippable;

import com.jheinz.tomyen.GunItem;
import com.jheinz.tomyen.ModComponents;
import com.jheinz.tomyen.MyMod;
import com.jheinz.tomyen.drill.DrillItem;
import com.jheinz.tomyen.equipment.AccessoryItem;
import com.jheinz.tomyen.exoskeleton.ExoSockets;
import com.jheinz.tomyen.exoskeleton.ExoskeletonItem;
import com.jheinz.tomyen.powerarmor.PowerArmorPieceItem;
import com.jheinz.tomyen.util.SkyblockTooltip;

/**
 * Hypixel Skyblock-inspired Compute Reforge data component: named prefix, 7-tier Reforge Rarity
 * (ascendable via Data Center compute up to DIVINE), 0-100% Calibration Quality, real attribute &
 * firearm combat modifiers, unique Reforge Stone passives, and authentic Skyblock-style hover tooltips!
 */
public record GearReforge(ReforgeType type, ReforgeRarity rarity, int quality, boolean ascended) {
	public enum GearCategory {
		FIREARM,
		MELEE,
		ARMOR,
		TOOL,
		ACCESSORY
	}

	public enum ReforgeRarity implements StringRepresentable {
		COMMON("common", "COMMON", ChatFormatting.WHITE, Rarity.COMMON, 1.00, 15_000L),
		UNCOMMON("uncommon", "UNCOMMON", ChatFormatting.GREEN, Rarity.COMMON, 1.20, 60_000L),
		RARE("rare", "RARE", ChatFormatting.BLUE, Rarity.UNCOMMON, 1.45, 300_000L),
		EPIC("epic", "EPIC", ChatFormatting.DARK_PURPLE, Rarity.RARE, 1.75, 1_800_000L),
		LEGENDARY("legendary", "LEGENDARY", ChatFormatting.GOLD, Rarity.EPIC, 2.15, 18_000_000L),
		MYTHIC("mythic", "MYTHIC", ChatFormatting.LIGHT_PURPLE, Rarity.EPIC, 2.65, 180_000_000L),
		DIVINE("divine", "DIVINE", ChatFormatting.AQUA, Rarity.EPIC, 3.30, 0L);

		public static final Codec<ReforgeRarity> CODEC = StringRepresentable.fromEnum(ReforgeRarity::values);
		public static final StreamCodec<ByteBuf, ReforgeRarity> STREAM_CODEC =
				ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], ReforgeRarity::ordinal);

		private final String id;
		private final String label;
		private final ChatFormatting color;
		private final Rarity vanillaRarity;
		private final double multiplier;
		/** FLOP-seconds required to ascend from this tier to the next tier (0 at DIVINE). */
		private final long ascendFlopSec;

		ReforgeRarity(String id, String label, ChatFormatting color, Rarity vanillaRarity, double multiplier, long ascendFlopSec) {
			this.id = id;
			this.label = label;
			this.color = color;
			this.vanillaRarity = vanillaRarity;
			this.multiplier = multiplier;
			this.ascendFlopSec = ascendFlopSec;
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

		public double multiplier() {
			return multiplier;
		}

		public long ascendFlopSec() {
			return ascendFlopSec;
		}

		public @Nullable ReforgeRarity next() {
			int nextIdx = ordinal() + 1;
			return nextIdx < values().length ? values()[nextIdx] : null;
		}

		public static ReforgeRarity baseFor(ItemStack stack) {
			RolledStats rolled = RolledStats.of(stack);
			if (rolled != null) {
				return switch (rolled.tier()) {
					case COMMON -> COMMON;
					case RARE -> RARE;
					case EPIC -> EPIC;
					case MYTHIC -> LEGENDARY;
				};
			}
			Rarity r = stack.getOrDefault(DataComponents.RARITY, Rarity.COMMON);
			return switch (r) {
				case COMMON -> COMMON;
				case UNCOMMON -> UNCOMMON;
				case RARE -> RARE;
				case EPIC -> EPIC;
			};
		}
	}

	/**
	 * All 32 reforges: 24 standard compute-rolled reforges across 5 categories + 8 elite Stone reforges
	 * with unique gameplay passives. All numeric values are base values at COMMON / 100% calibration and
	 * scale smoothly by {@link ReforgeRarity#multiplier()} and Calibration Quality!
	 */
	public enum ReforgeType implements StringRepresentable {
		// --- Standard Melee Reforges ---
		SHARP("sharp", "Sharp", false, 18, EnumSet.of(GearCategory.MELEE),
				0.10, 0.5, 0.03, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		SPICY("spicy", "Spicy", false, 15, EnumSet.of(GearCategory.MELEE),
				0.08, 0.4, 0.06, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.08, null, null),
		HEROIC("heroic", "Heroic", false, 14, EnumSet.of(GearCategory.MELEE),
				0.07, 0.3, 0.08, 0, 0, 0, 0, 0.03, 0, 0, 0.35, 0, 0, 0, 0, 0, null, null),
		FAST("fast", "Fast", false, 14, EnumSet.of(GearCategory.MELEE),
				0.03, 0, 0.14, 0, 0, 0, 0, 0.03, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		ODD("odd", "Odd", false, 12, EnumSet.of(GearCategory.MELEE),
				0.06, 0, 0.04, 0, 0, 0, 0, 0, 0, 0.6, 0.30, 0, 0, 0, 0, 0.05, null, null),
		LEGENDARY("legendary", "Legendary", false, 6, EnumSet.of(GearCategory.MELEE),
				0.13, 0.8, 0.10, 0, 0, 0, 0, 0.04, 0, 0.5, 0.30, 0, 0, 0, 0, 0.10, null, null),

		// --- Standard Firearm Reforges ---
		STABILIZED("stabilized", "Stabilized", false, 16, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.04, 0.16, 0.14, 0.04, 0, null, null),
		RAPID("rapid", "Rapid", false, 15, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0.04, 0, 0, 0, 0.05, 0.05, 0.04, 0.14, 0, null, null),
		HEAVY_CALIBER("heavy_caliber", "Heavy-Caliber", false, 12, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.14, 0.04, 0.04, 0, 0, null, null),
		DEADEYE("deadeye", "Deadeye", false, 10, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.10, 0.12, 0.18, 0.05, 0.08, null, null),
		TACTICAL("tactical", "Tactical", false, 6, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0.03, 0, 0, 0, 0.12, 0.16, 0.16, 0.12, 0.06, null, null),

		// --- Standard Armor Reforges ---
		HEAVY("heavy", "Heavy", false, 16, EnumSet.of(GearCategory.ARMOR),
				0, 0, 0, 0, 1.0, 1.6, 0.8, 0, 0.05, 0, 0, 0, 0, 0, 0, 0, null, null),
		LIGHT("light", "Light", false, 16, EnumSet.of(GearCategory.ARMOR),
				0, 0, 0.04, 0, 0.5, 0.5, 0, 0.05, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		TITANIC("titanic", "Titanic", false, 14, EnumSet.of(GearCategory.ARMOR),
				0, 0, 0, 0, 2.2, 1.2, 0.6, 0, 0.04, 0, 0, 0, 0, 0, 0, 0, null, null),
		FIERCE("fierce", "Fierce", false, 14, EnumSet.of(GearCategory.ARMOR),
				0.05, 0, 0.03, 0, 0.5, 0.6, 0, 0.02, 0, 0, 0, 0, 0, 0, 0, 0.05, null, null),
		PURE("pure", "Pure", false, 10, EnumSet.of(GearCategory.ARMOR),
				0.04, 0, 0.04, 0, 1.2, 0.9, 0.4, 0.03, 0, 0.3, 0, 0, 0, 0, 0, 0, null, null),
		RENOWNED("renowned", "Renowned", false, 5, EnumSet.of(GearCategory.ARMOR),
				0.06, 0, 0.05, 0, 1.8, 1.2, 0.7, 0.04, 0.04, 0.6, 0, 0, 0, 0, 0, 0.05, null, null),

		// --- Standard Tool / Drill Reforges ---
		FLEET("fleet", "Fleet", false, 16, EnumSet.of(GearCategory.TOOL),
				0, 0, 0, 0.14, 0, 0, 0, 0.05, 0, 0, 0.2, 0, 0, 0, 0, 0, null, null),
		FRUITFUL("fruitful", "Fruitful", false, 16, EnumSet.of(GearCategory.TOOL),
				0, 0, 0, 0.12, 0, 0, 0, 0, 0, 0.9, 0, 0, 0, 0, 0, 0, null, null),
		MAGNETIC("magnetic", "Magnetic", false, 14, EnumSet.of(GearCategory.TOOL),
				0, 0, 0, 0.10, 0, 0, 0, 0.02, 0, 0.5, 0.6, 0, 0, 0, 0, 0, null, null),
		REFINED("refined", "Refined", false, 6, EnumSet.of(GearCategory.TOOL),
				0, 0, 0, 0.20, 0, 0, 0, 0.03, 0, 1.1, 0.45, 0, 0, 0, 0, 0, null, null),

		// --- Standard Accessory Reforges ---
		FORCEFUL("forceful", "Forceful", false, 16, EnumSet.of(GearCategory.ACCESSORY),
				0.06, 0.4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		ITCHY("itchy", "Itchy", false, 16, EnumSet.of(GearCategory.ACCESSORY),
				0.02, 0, 0.08, 0, 0, 0, 0, 0.03, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		STRONG("strong", "Strong", false, 12, EnumSet.of(GearCategory.ACCESSORY),
				0.05, 0.3, 0.02, 0, 0.8, 0.8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null),
		HURTFUL("hurtful", "Hurtful", false, 12, EnumSet.of(GearCategory.ACCESSORY),
				0.04, 0, 0.04, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.09, null, null),
		GODLY("godly", "Godly", false, 5, EnumSet.of(GearCategory.ACCESSORY),
				0.07, 0.5, 0.06, 0, 1.0, 0.6, 0, 0.04, 0, 0.6, 0, 0, 0, 0, 0, 0.06, null, null),

		// --- 8 Elite Reforge Stone Exclusives (Unique Passives!) ---
		FABLED("fabled", "Fabled", true, 0, EnumSet.of(GearCategory.MELEE, GearCategory.FIREARM),
				0.18, 1.2, 0.10, 0, 0, 0, 0, 0.03, 0, 0, 0, 0.16, 0.08, 0.08, 0.06, 0.15,
				"Fabled Bonus", "Critical hits deal +15% to +35% bonus damage."),
		ANCIENT("ancient", "Ancient", true, 0, EnumSet.of(GearCategory.ARMOR),
				0.06, 0, 0.05, 0, 2.0, 1.6, 1.0, 0.04, 0.04, 0.5, 0, 0, 0, 0, 0, 0.05,
				"Ancient Bonus", "Grants +4% outgoing damage per cluster AI Tier."),
		BALLISTIC("ballistic", "Ballistic", true, 0, EnumSet.of(GearCategory.FIREARM),
				0, 0, 0, 0, 0, 0, 0, 0.04, 0, 0, 0, 0.22, 0.22, 0.22, 0.16, 0.08,
				"Ballistic Bonus", "Gyro-stabilized recoil, laser-tight bloom & fast reloads."),
		WITHERED("withered", "Withered", true, 0, EnumSet.of(GearCategory.MELEE),
				0.22, 1.8, 0.08, 0, 0, 0, 0, 0, 0, 0, 0.35, 0, 0, 0, 0, 0,
				"Withered Bonus", "Strikes inflict Wither II and steal +1.5 HP."),
		AUSPICIOUS("auspicious", "Auspicious", true, 0, EnumSet.of(GearCategory.TOOL),
				0, 0, 0, 0.28, 0, 0, 0, 0.04, 0, 1.6, 0.75, 0, 0, 0, 0, 0,
				"Auspicious Bonus", "20% chance to yield bonus ore drops when mining."),
		GIANT("giant", "Giant", true, 0, EnumSet.of(GearCategory.ARMOR),
				0, 0, 0, 0, 4.8, 2.0, 1.0, 0, 0.08, 0, 0, 0, 0, 0, 0, 0,
				"Giant Bonus", "Massive vitality boost for endgame boss fights."),
		SHADED("shaded", "Shaded", true, 0, EnumSet.of(GearCategory.ACCESSORY, GearCategory.ARMOR),
				0.09, 0.6, 0.09, 0, 0, 0, 0, 0.05, 0, 0.5, 0, 0, 0, 0, 0, 0.14,
				"Shaded Bonus", "Shadow-calibrated strikes deal +14% bonus crit damage."),
		QUANTUM("quantum", "Quantum", true, 0,
				EnumSet.of(GearCategory.MELEE, GearCategory.FIREARM, GearCategory.ARMOR, GearCategory.TOOL, GearCategory.ACCESSORY),
				0.20, 1.5, 0.12, 0.25, 2.6, 1.8, 1.0, 0.05, 0.05, 1.0, 0.55, 0.24, 0.20, 0.20, 0.16, 0.15,
				"Quantum Bonus", "Neural perfection: +15% crit spike & -20% reload delay.");

		public static final Codec<ReforgeType> CODEC = StringRepresentable.fromEnum(ReforgeType::values);
		public static final StreamCodec<ByteBuf, ReforgeType> STREAM_CODEC =
				ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], ReforgeType::ordinal);

		private final String id;
		private final String displayName;
		private final boolean stoneOnly;
		private final int weight;
		private final Set<GearCategory> categories;

		final double attackDmgPct;
		final double attackDmgFlat;
		final double attackSpeedPct;
		final double miningSpeedPct;
		final double maxHealthFlat;
		final double armorFlat;
		final double toughnessFlat;
		final double moveSpeedPct;
		final double knockbackResist;
		final double luckFlat;
		final double reachFlat;
		final double bulletDmgPct;
		final double recoilRedPct;
		final double spreadRedPct;
		final double reloadSpeedPct;
		final double critSpikePct;
		final @Nullable String bonusTitle;
		final @Nullable String bonusDesc;

		ReforgeType(String id, String displayName, boolean stoneOnly, int weight, Set<GearCategory> categories,
				double attackDmgPct, double attackDmgFlat, double attackSpeedPct, double miningSpeedPct,
				double maxHealthFlat, double armorFlat, double toughnessFlat, double moveSpeedPct,
				double knockbackResist, double luckFlat, double reachFlat,
				double bulletDmgPct, double recoilRedPct, double spreadRedPct, double reloadSpeedPct,
				double critSpikePct, @Nullable String bonusTitle, @Nullable String bonusDesc) {
			this.id = id;
			this.displayName = displayName;
			this.stoneOnly = stoneOnly;
			this.weight = weight;
			this.categories = categories;
			this.attackDmgPct = attackDmgPct;
			this.attackDmgFlat = attackDmgFlat;
			this.attackSpeedPct = attackSpeedPct;
			this.miningSpeedPct = miningSpeedPct;
			this.maxHealthFlat = maxHealthFlat;
			this.armorFlat = armorFlat;
			this.toughnessFlat = toughnessFlat;
			this.moveSpeedPct = moveSpeedPct;
			this.knockbackResist = knockbackResist;
			this.luckFlat = luckFlat;
			this.reachFlat = reachFlat;
			this.bulletDmgPct = bulletDmgPct;
			this.recoilRedPct = recoilRedPct;
			this.spreadRedPct = spreadRedPct;
			this.reloadSpeedPct = reloadSpeedPct;
			this.critSpikePct = critSpikePct;
			this.bonusTitle = bonusTitle;
			this.bonusDesc = bonusDesc;
		}

		@Override
		public String getSerializedName() {
			return id;
		}

		public String displayName() {
			return displayName;
		}

		public boolean stoneOnly() {
			return stoneOnly;
		}

		public int weight() {
			return weight;
		}

		public boolean supports(GearCategory cat) {
			return categories.contains(cat);
		}

		public @Nullable String bonusTitle() {
			return bonusTitle;
		}

		public @Nullable String bonusDesc() {
			return bonusDesc;
		}

		/** Maps a Reforge Stone item to its guaranteed ReforgeType (or null if not a Reforge Stone). */
		public static @Nullable ReforgeType forStone(ItemStack stone) {
			if (stone.isEmpty()) return null;
			Item item = stone.getItem();
			if (item == DataCenters.FABLED_DRAGON_CLAW) return FABLED;
			if (item == DataCenters.ANCIENT_SINGULARITY_CORE) return ANCIENT;
			if (item == DataCenters.OVERCLOCKED_BALLISTICS_CHIP) return BALLISTIC;
			if (item == DataCenters.WITHERED_SOUL_RELIC) return WITHERED;
			if (item == DataCenters.AUSPICIOUS_STAR_GEODE) return AUSPICIOUS;
			if (item == DataCenters.GIANTS_TITANIUM_PLATE) return GIANT;
			if (item == DataCenters.SHADED_VOID_PRISM) return SHADED;
			if (item == DataCenters.QUANTUM_APEX_MATRIX) return QUANTUM;
			return null;
		}

		/** Compute cycle cost (FLOP-seconds) to apply this Reforge Stone. */
		public long stoneComputeCost() {
			return switch (this) {
				case QUANTUM -> 120_000L;
				case ANCIENT, FABLED, WITHERED -> 25_000L;
				case BALLISTIC, AUSPICIOUS, GIANT, SHADED -> 15_000L;
				default -> 5_000L;
			};
		}
	}

	public static final Codec<GearReforge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ReforgeType.CODEC.fieldOf("type").forGetter(GearReforge::type),
			ReforgeRarity.CODEC.fieldOf("rarity").forGetter(GearReforge::rarity),
			Codec.INT.fieldOf("quality").forGetter(GearReforge::quality),
			Codec.BOOL.optionalFieldOf("ascended", false).forGetter(GearReforge::ascended)
	).apply(instance, GearReforge::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, GearReforge> STREAM_CODEC = StreamCodec.composite(
			ReforgeType.STREAM_CODEC, GearReforge::type,
			ReforgeRarity.STREAM_CODEC, GearReforge::rarity,
			ByteBufCodecs.VAR_INT, GearReforge::quality,
			ByteBufCodecs.BOOL, GearReforge::ascended,
			GearReforge::new);

	private static final String MODIFIER_PREFIX = "reforge.";

	public static @Nullable GearReforge of(ItemStack stack) {
		return stack.isEmpty() ? null : stack.get(ModComponents.REFORGE);
	}

	/** Determines which reforge category an item belongs to, or null if the item cannot be reforged. */
	public static @Nullable GearCategory categoryOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		Item item = stack.getItem();
		if (item instanceof GunItem) {
			return GearCategory.FIREARM;
		}
		if (item instanceof AccessoryItem || ExoSockets.isGear(stack)) {
			return GearCategory.ACCESSORY;
		}
		if (item instanceof DrillItem) {
			return GearCategory.TOOL;
		}
		if (item instanceof ExoskeletonItem || item instanceof PowerArmorPieceItem) {
			return GearCategory.ARMOR;
		}
		Equippable eq = stack.get(DataComponents.EQUIPPABLE);
		if (eq != null && ExoSockets.ARMOR_SLOTS.contains(eq.slot())) {
			return GearCategory.ARMOR;
		}
		if (item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem || item instanceof MaceItem) {
			return GearCategory.MELEE;
		}
		if (stack.has(DataComponents.WEAPON)) {
			// Distinguish mining tools (pickaxe/shovel/hoe) vs weapons (swords/axes/polearms/hammers)
			boolean hasTool = stack.has(DataComponents.TOOL);
			String id = stack.getItem().builtInRegistryHolder().key().identifier().getPath();
			if (hasTool && (id.contains("pickaxe") || id.contains("shovel") || id.contains("hoe") || id.contains("auger") || id.contains("drill"))) {
				return GearCategory.TOOL;
			}
			return GearCategory.MELEE;
		}
		if (stack.has(DataComponents.TOOL)) {
			return GearCategory.TOOL;
		}
		// Any item with positive mainhand attack damage attribute is reforgable as MELEE!
		ItemAttributeModifiers attrs = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		for (ItemAttributeModifiers.Entry e : attrs.modifiers()) {
			if (e.attribute().equals(Attributes.ATTACK_DAMAGE) && e.modifier().amount() > 0.0) {
				return GearCategory.MELEE;
			}
		}
		return null;
	}

	/** Skyblock-style uppercase item type label for the bold rarity footer (e.g. "SWORD", "FIREARM", "CHESTPLATE"). */
	public static String categoryLabel(ItemStack stack) {
		if (stack.getItem() instanceof SkyblockTooltip.SkyblockItem sb) {
			return sb.skyblockCategory();
		}
		GearCategory cat = categoryOf(stack);
		if (cat == null) return "ITEM";
		if (cat == GearCategory.FIREARM) return "FIREARM";
		if (cat == GearCategory.ACCESSORY) return "ACCESSORY";
		if (cat == GearCategory.ARMOR) {
			Equippable eq = stack.get(DataComponents.EQUIPPABLE);
			if (eq != null) {
				return switch (eq.slot()) {
					case HEAD -> "HELMET";
					case CHEST -> "CHESTPLATE";
					case LEGS -> "LEGGINGS";
					case FEET -> "BOOTS";
					default -> "ARMOR";
				};
			}
			return "ARMOR";
		}
		String path = stack.getItem().builtInRegistryHolder().key().identifier().getPath();
		if (cat == GearCategory.TOOL) {
			if (stack.getItem() instanceof DrillItem || path.contains("drill")) return "DRILL";
			if (path.contains("pickaxe")) return "PICKAXE";
			if (path.contains("shovel")) return "SHOVEL";
			if (path.contains("auger")) return "AUGER";
			return "TOOL";
		}
		if (path.contains("sword") || path.contains("blade") || path.contains("katana") || path.contains("claymore") || path.contains("cleaver")) return "SWORD";
		if (path.contains("axe")) return "AXE";
		if (path.contains("bow")) return "BOW";
		if (path.contains("hammer") || path.contains("maul")) return "HAMMER";
		if (path.contains("scythe")) return "SCYTHE";
		if (path.contains("flail")) return "FLAIL";
		if (path.contains("glaive")) return "GLAIVE";
		if (path.contains("lance") || path.contains("pike") || path.contains("spear")) return "POLEARM";
		return "WEAPON";
	}

	/** Combined scale factor from Reforge Rarity and Calibration Quality (0..100%). */
	public double scale() {
		double qualMult = 0.70 + 0.30 * (Mth.clamp(quality, 0, 100) / 100.0);
		return rarity.multiplier() * qualMult;
	}

	// --- Scaled stat getters ---
	public double attackDamagePct() { return roundPct(type.attackDmgPct * scale(), 1.25); }
	public double attackDamageFlat() { return roundHalf(type.attackDmgFlat * scale()); }
	public double attackSpeedPct() { return roundPct(type.attackSpeedPct * scale(), 0.75); }
	public double miningSpeedPct() { return roundPct(type.miningSpeedPct * scale(), 1.50); }
	public double maxHealthFlat() { return Math.round(type.maxHealthFlat * scale()); }
	public double armorFlat() { return roundHalf(type.armorFlat * scale()); }
	public double toughnessFlat() { return roundHalf(type.toughnessFlat * scale()); }
	public double moveSpeedPct() { return roundPct(type.moveSpeedPct * scale(), 0.40); }
	public double knockbackResist() { return Math.min(0.40, roundPct(type.knockbackResist * scale(), 0.40)); }
	public double luckFlat() { return roundHalf(type.luckFlat * scale()); }
	public double reachFlat() { return roundQuarter(Math.min(2.5, type.reachFlat * scale())); }

	// Firearm stats (capped cleanly so guns never invert recoil/spread/reload!)
	public double bulletDamagePct() { return roundPct(type.bulletDmgPct * scale(), 1.20); }
	public double recoilReductionPct() { return Math.min(0.65, roundPct(type.recoilRedPct * scale(), 0.65)); }
	public double spreadReductionPct() { return Math.min(0.65, roundPct(type.spreadRedPct * scale(), 0.65)); }
	public double reloadSpeedPct() { return Math.min(0.55, roundPct(type.reloadSpeedPct * scale(), 0.55)); }
	public double critSpikePct() { return roundPct(type.critSpikePct * scale(), 0.65); }

	private static double roundPct(double raw, double cap) {
		if (raw <= 0.0) return 0.0;
		return Math.min(cap, Math.round(raw * 100.0) / 100.0);
	}

	private static double roundHalf(double raw) {
		if (raw <= 0.0) return 0.0;
		return Math.round(raw * 2.0) / 2.0;
	}

	private static double roundQuarter(double raw) {
		if (raw <= 0.0) return 0.0;
		return Math.round(raw * 4.0) / 4.0;
	}

	/** Standard Compute Reforge cost (FLOP-seconds) scaling smoothly with rarity. */
	public static long standardReforgeCost(ReforgeRarity rarity) {
		return switch (rarity) {
			case COMMON -> 300L;
			case UNCOMMON -> 600L;
			case RARE -> 1_200L;
			case EPIC -> 2_500L;
			case LEGENDARY -> 5_000L;
			case MYTHIC -> 12_000L;
			case DIVINE -> 25_000L;
		};
	}

	/** Deep Calibration cost (FLOP-seconds) to tune current reforge quality closer to 100% PERFECT. */
	public static long calibrateCost(ReforgeRarity rarity, int currentQuality) {
		long base = standardReforgeCost(rarity) * 4L;
		return currentQuality >= 85 ? base * 2L : base;
	}

	/** Rolls a random standard reforge for {@code category}, weighted upward by cluster AI Tier & FLOPS! */
	public static GearReforge rollRandom(GearCategory category, ReforgeRarity rarity, boolean ascended,
			int aiTier, int flops, @Nullable ReforgeType avoid, RandomSource random) {
		List<ReforgeType> pool = new ArrayList<>();
		for (ReforgeType t : ReforgeType.values()) {
			if (!t.stoneOnly() && t.supports(category)) {
				pool.add(t);
			}
		}
		if (pool.size() > 1 && avoid != null) {
			pool.remove(avoid);
		}
		// Higher AI Tier boosts weight of rarer (lower-base-weight) reforges!
		int totalWeight = 0;
		int[] weights = new int[pool.size()];
		for (int i = 0; i < pool.size(); i++) {
			int w = pool.get(i).weight();
			if (w <= 8) {
				w += aiTier * 3; // Legendary / Tactical / Renowned / Refined / Godly get much better odds!
			} else if (w <= 12) {
				w += aiTier;
			}
			weights[i] = Math.max(1, w);
			totalWeight += weights[i];
		}
		int pick = random.nextInt(Math.max(1, totalWeight));
		ReforgeType chosen = pool.getFirst();
		int acc = 0;
		for (int i = 0; i < pool.size(); i++) {
			acc += weights[i];
			if (pick < acc) {
				chosen = pool.get(i);
				break;
			}
		}

		// Quality 0..100 biased upward by AI Tier & Cluster FLOPS!
		int floor = Math.min(82, 20 + aiTier * 10 + (int) Math.min(18, Math.log10(Math.max(10, flops)) * 4));
		int quality = Mth.clamp(floor + random.nextInt(Math.max(1, 101 - floor)), 10, 100);
		return new GearReforge(chosen, rarity, quality, ascended);
	}

	/**
	 * Applies {@code reforge} onto {@code stack}, cleanly replacing only previous {@code reforge.*} attribute
	 * modifiers while keeping all base stats, Enchantments, StarForge Infusions, and Encrypted Drive rolls intact!
	 */
	public static ItemStack apply(ItemStack stack, GearReforge reforge) {
		stack.set(ModComponents.REFORGE, reforge);
		GearCategory cat = categoryOf(stack);

		// Strip any prior reforge.* modifiers (leave base, infusion.*, rolled.*, bayonet, m249_weight untouched!)
		ItemAttributeModifiers base = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> kept = new ArrayList<>();
		for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
			if (!(entry.modifier().id().getNamespace().equals(MyMod.MOD_ID)
					&& entry.modifier().id().getPath().startsWith(MODIFIER_PREFIX))) {
				kept.add(entry);
			}
		}
		ItemAttributeModifiers updated = new ItemAttributeModifiers(List.copyOf(kept));

		// Accessories apply dynamically via ReforgeEffects while worn in the 4 Equipment slots;
		// all held/worn gear applies directly to vanilla ATTRIBUTE_MODIFIERS!
		if (cat != GearCategory.ACCESSORY) {
			Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
			EquipmentSlotGroup group = (cat == GearCategory.ARMOR && equippable != null)
					? EquipmentSlotGroup.bySlot(equippable.slot())
					: EquipmentSlotGroup.MAINHAND;
			String p = MODIFIER_PREFIX + group.getSerializedName() + ".";

			if (reforge.attackDamagePct() > 0 && cat != GearCategory.FIREARM) {
				updated = add(updated, Attributes.ATTACK_DAMAGE, p + "dmg_pct", reforge.attackDamagePct(),
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
			}
			if (reforge.attackDamageFlat() > 0 && cat != GearCategory.FIREARM) {
				updated = add(updated, Attributes.ATTACK_DAMAGE, p + "dmg_flat", reforge.attackDamageFlat(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.attackSpeedPct() > 0 && cat != GearCategory.FIREARM) {
				updated = add(updated, Attributes.ATTACK_SPEED, p + "atk_spd", reforge.attackSpeedPct(),
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
			}
			if (reforge.miningSpeedPct() > 0) {
				updated = add(updated, Attributes.BLOCK_BREAK_SPEED, p + "mine_spd", reforge.miningSpeedPct(),
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
			}
			if (reforge.maxHealthFlat() > 0) {
				updated = add(updated, Attributes.MAX_HEALTH, p + "hp", reforge.maxHealthFlat(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.armorFlat() > 0) {
				updated = add(updated, Attributes.ARMOR, p + "armor", reforge.armorFlat(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.toughnessFlat() > 0) {
				updated = add(updated, Attributes.ARMOR_TOUGHNESS, p + "tough", reforge.toughnessFlat(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.moveSpeedPct() > 0) {
				updated = add(updated, Attributes.MOVEMENT_SPEED, p + "move", reforge.moveSpeedPct(),
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
			}
			if (reforge.knockbackResist() > 0) {
				updated = add(updated, Attributes.KNOCKBACK_RESISTANCE, p + "kb", reforge.knockbackResist(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.luckFlat() > 0) {
				updated = add(updated, Attributes.LUCK, p + "luck", reforge.luckFlat(),
						AttributeModifier.Operation.ADD_VALUE, group);
			}
			if (reforge.reachFlat() > 0) {
				if (cat == GearCategory.TOOL) {
					updated = add(updated, Attributes.BLOCK_INTERACTION_RANGE, p + "reach_blk", reforge.reachFlat(),
							AttributeModifier.Operation.ADD_VALUE, group);
				} else if (cat == GearCategory.MELEE) {
					updated = add(updated, Attributes.ENTITY_INTERACTION_RANGE, p + "reach_ent", reforge.reachFlat(),
							AttributeModifier.Operation.ADD_VALUE, group);
				}
			}
		}

		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, updated);
		return stack;
	}

	private static ItemAttributeModifiers add(ItemAttributeModifiers mods,
			net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
			String path, double amount, AttributeModifier.Operation op, EquipmentSlotGroup group) {
		return mods.withModifierAdded(attr, new AttributeModifier(MyMod.id(path), amount, op), group);
	}

	/**
	 * Hypixel Skyblock-style hover tooltip: clean color-coded stat lines without redundant vanilla duplicates,
	 * golden {@code <Name> Bonus} passive description, and calibration score.
	 */
	public static TooltipProvider tooltip(GearReforge reforge) {
		return new TooltipProvider() {
			@Override
			public void addToTooltip(Item.TooltipContext context, Consumer<Component> out, TooltipFlag flag, DataComponentGetter components) {
				boolean isGun = reforge.type.bulletDmgPct > 0 || reforge.type.recoilRedPct > 0 || reforge.type.spreadRedPct > 0;
				ItemAttributeModifiers attrs = components.get(DataComponents.ATTRIBUTE_MODIFIERS);
				boolean vanillaShowsMove = hasReforgeModifier(attrs, ".move");

				out.accept(Component.empty());

				// Clean Skyblock color hierarchy: Gray Label + Colored Value (no duplicate (+X) suffix)
				if (reforge.bulletDamagePct() > 0) {
					statPct(out, "Bullet Damage", reforge.bulletDamagePct(), ChatFormatting.RED);
				}
				if (reforge.attackDamageFlat() > 0 && !isGun) {
					statFlat(out, "Damage", reforge.attackDamageFlat(), "", ChatFormatting.RED);
				}
				if (reforge.attackDamagePct() > 0 && !isGun) {
					statPct(out, "Melee Damage", reforge.attackDamagePct(), ChatFormatting.RED);
				}
				if (reforge.critSpikePct() > 0) {
					statPct(out, "Crit Spike", reforge.critSpikePct(), ChatFormatting.GOLD);
				}
				if (reforge.attackSpeedPct() > 0 && !isGun) {
					statPct(out, "Attack Speed", reforge.attackSpeedPct(), ChatFormatting.YELLOW);
				}
				if (reforge.recoilReductionPct() > 0) {
					statPct(out, "Recoil Control", reforge.recoilReductionPct(), ChatFormatting.AQUA);
				}
				if (reforge.spreadReductionPct() > 0) {
					statPct(out, "Accuracy", reforge.spreadReductionPct(), ChatFormatting.AQUA);
				}
				if (reforge.reloadSpeedPct() > 0) {
					statPct(out, "Reload Speed", reforge.reloadSpeedPct(), ChatFormatting.YELLOW);
				}
				if (reforge.miningSpeedPct() > 0) {
					statPct(out, "Mining Speed", reforge.miningSpeedPct(), ChatFormatting.GREEN);
				}
				if (reforge.maxHealthFlat() > 0) {
					statFlat(out, "Health", reforge.maxHealthFlat(), " HP", ChatFormatting.GREEN);
				}
				if (reforge.armorFlat() > 0) {
					statFlat(out, "Defense", reforge.armorFlat(), "", ChatFormatting.GREEN);
				}
				if (reforge.toughnessFlat() > 0) {
					statFlat(out, "Toughness", reforge.toughnessFlat(), "", ChatFormatting.GREEN);
				}
				if (reforge.moveSpeedPct() > 0 && !vanillaShowsMove) {
					statPct(out, "Speed", reforge.moveSpeedPct(), ChatFormatting.WHITE);
				}
				if (reforge.knockbackResist() > 0) {
					statPct(out, "Knockback Resist", reforge.knockbackResist(), ChatFormatting.GRAY);
				}
				if (reforge.reachFlat() > 0) {
					statFlat(out, "Reach", reforge.reachFlat(), "m", ChatFormatting.AQUA);
				}
				if (reforge.luckFlat() > 0) {
					statFlat(out, "Magic Find", reforge.luckFlat(), "", ChatFormatting.AQUA);
				}

				// Calibration quality line
				if (reforge.quality() >= 100) {
					out.accept(Component.literal("Calibration: ").withStyle(ChatFormatting.GRAY)
							.append(Component.literal("✦ 100% PERFECT ✦").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
				} else {
					ChatFormatting qCol = reforge.quality() >= 85 ? ChatFormatting.AQUA
							: reforge.quality() >= 60 ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
					out.accept(Component.literal("Calibration: ").withStyle(ChatFormatting.GRAY)
							.append(Component.literal(reforge.quality() + "%").withStyle(qCol)));
				}

				// Golden Skyblock Passive Bonus section for elite Reforge Stones!
				if (reforge.type.bonusTitle() != null && reforge.type.bonusDesc() != null) {
					out.accept(Component.empty());
					out.accept(Component.literal(reforge.type.bonusTitle()).withStyle(ChatFormatting.GOLD));
					out.accept(Component.literal(reforge.type.bonusDesc()).withStyle(ChatFormatting.GRAY));
				}
			}

			private static boolean hasReforgeModifier(@Nullable ItemAttributeModifiers attrs, String suffix) {
				if (attrs == null) return false;
				for (ItemAttributeModifiers.Entry e : attrs.modifiers()) {
					Identifier id = e.modifier().id();
					if (MyMod.MOD_ID.equals(id.getNamespace())
							&& id.getPath().startsWith(MODIFIER_PREFIX)
							&& id.getPath().endsWith(suffix)) {
						return true;
					}
				}
				return false;
			}

			private static void statPct(Consumer<Component> out, String label, double val, ChatFormatting valColor) {
				String s = "+" + Math.round(val * 100.0) + "%";
				out.accept(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(s).withStyle(valColor)));
			}

			private static void statFlat(Consumer<Component> out, String label, double val, String unit, ChatFormatting valColor) {
				String num = val == Math.floor(val)
						? "+" + (int) val
						: String.format(Locale.ROOT, "+%.1f", val);
				out.accept(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(num + unit).withStyle(valColor)));
			}
		};
	}
}
