package com.jheinz.tomyen.exoskeleton;

import java.util.List;
import java.util.Locale;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import com.jheinz.tomyen.MyMod;

/**
 * What a module installed in a worn exoskeleton does. Each module works once per suit. So far every module is
 * a passive set of attribute bonuses, applied while the suit is worn (see {@link ExoskeletonEffects}).
 */
public enum ExoModule {
	/** Extra armor plates bolted onto the frame: +4 armor, +2 toughness. */
	REINFORCED_PLATING("reinforced_plating", 0xB0BEC5,
			new Bonus(Attributes.ARMOR, 4.0),
			new Bonus(Attributes.ARMOR_TOUGHNESS, 2.0)),
	/** Powered knee and ankle servos: steps up full blocks, jumps higher and lands harder falls. */
	SERVO_LEGS("servo_legs", 0xFFB300,
			new Bonus(Attributes.STEP_HEIGHT, 0.5),
			new Bonus(Attributes.JUMP_STRENGTH, 0.1),
			new Bonus(Attributes.SAFE_FALL_DISTANCE, 3.0)),
	/** Werewolf hide padding the frame's joints: some of the beast's pace and strength. +10% speed, +1 attack damage. */
	FERAL_LINING("feral_lining", 0xB07A4A,
			new Bonus(Attributes.MOVEMENT_SPEED, 0.01),
			new Bonus(Attributes.ATTACK_DAMAGE, 1.0)),
	/** Neural interface bridge: wear a Neuralink on the head alongside the suit, or socket one inside the suit. */
	NEURALINK_INTERFACE("neuralink_interface", 0x36E6F5),
	/** Set-bonus relay: enables full armor set bonuses from armor pieces socketed in the exoskeleton. */
	SET_SYNERGY("set_synergy", 0xF2B830),
	/** Ability conduit: channels active and special abilities from socketed armor, wings, boots, and gear. */
	ABILITY_CONDUIT("ability_conduit", 0xA84BFF),
	/** Nutrient injector: continuously replenishes hunger and saturation while the suit is worn. */
	NUTRIENT_INJECTOR("nutrient_injector", 0xF7C42E),
	/** Gyro-Stabilizer Harness: -40% gun recoil & bloom, negates heavy gun slow, knockback immunity while holding a gun; -10% melee speed. */
	GYRO_STABILIZER("gyro_stabilizer", 0xEB7B1E,
			new Bonus(Attributes.ATTACK_SPEED, -0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
	/** Pneumatic Pile-Drivers: +35% mining speed, +1.5 block reach, 1x2 sneak-mine shaft with pickaxes, 30% drill fuel save. */
	PNEUMATIC_PILEDRIVER("pneumatic_piledriver", 0xF0A629,
			new Bonus(Attributes.BLOCK_BREAK_SPEED, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
			new Bonus(Attributes.BLOCK_INTERACTION_RANGE, 1.5, AttributeModifier.Operation.ADD_VALUE)),
	/** Cryo-Loop Radiator: -50% fire/lava/freeze damage, blocks Radiation Sickness buildup, cools Neuralink heat. */
	CRYO_LOOP("cryo_loop", 0x5CE4FF),
	/** Kinetic Slam Pistons: charges from sprinting, falling, and hits; discharges a 4m pneumatic shockwave on hard landings or sprint jump-crits. */
	KINETIC_SLAM("kinetic_slam", 0xA2F035),
	/** Deep-Sea Scrubber & Ballast: infinite underwater air, full submerged mining speed, cleanses toxins/blindness every 4s, sneak to sink; slower surface swim. */
	DEEP_SEA_SCRUBBER("deep_sea_scrubber", 0x22A6BD,
			new Bonus(Attributes.SUBMERGED_MINING_SPEED, 4.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
			new Bonus(Attributes.WATER_MOVEMENT_EFFICIENCY, -0.15, AttributeModifier.Operation.ADD_VALUE)),
	/** Field Auto-Tinker Unit: out of combat, repairs damaged socketed armor and held tools/guns using XP or scrap buffer. */
	AUTO_TINKER("auto_tinker", 0xF7A859),
	/** Alien Capacitor Bus: amplifies other installed module bonuses by +25% and grants a 120s Hard-Light Fail-Safe against lethal hits; drains suit durability in combat. */
	ALIEN_CAPACITOR("alien_capacitor", 0x49F588);

	/** A modifier added to one of the wearer's attributes. */
	public record Bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
		public Bonus(Holder<Attribute> attribute, double amount) {
			this(attribute, amount, AttributeModifier.Operation.ADD_VALUE);
		}
	}

	private final String id;
	private final int color;
	private final List<Bonus> bonuses;
	private final Identifier modifierId;

	ExoModule(String id, int color, Bonus... bonuses) {
		this.id = id;
		this.color = color;
		this.bonuses = List.of(bonuses);
		this.modifierId = MyMod.id("exo_module." + name().toLowerCase(Locale.ROOT));
	}

	public String id() {
		return id;
	}

	/** The module's accent colour (RGB) in tooltips and the interface. */
	public int color() {
		return color;
	}

	public List<Bonus> bonuses() {
		return bonuses;
	}

	/** The module's attribute modifiers, one per bonus; they share an id, each on its own attribute. */
	public AttributeModifier modifier(Bonus bonus) {
		return modifier(bonus, 1.0);
	}

	/** The module's attribute modifier with positive bonuses scaled (e.g. +25% from Alien Capacitor Bus). */
	public AttributeModifier modifier(Bonus bonus, double positiveScale) {
		double value = bonus.amount() > 0.0 ? bonus.amount() * positiveScale : bonus.amount();
		return new AttributeModifier(modifierId, value, bonus.operation());
	}

	public Identifier modifierId() {
		return modifierId;
	}

	public Component displayName() {
		return Component.translatable("exo_module.tomyen." + id);
	}

	public Component description() {
		return Component.translatable("exo_module.tomyen." + id + ".description");
	}
}
