package com.jheinz.tomyen.wyvern;

import net.minecraft.ChatFormatting;

/**
 * The four elemental wyvern lineages and their corresponding dragonscale armor sets.
 */
public enum WyvernElement {
	EARTH("earth", "quakescale", ChatFormatting.GOLD, 135.0, 8.0, 11.0, 0.75, 0.27),
	FIRE("fire", "emberscale", ChatFormatting.RED, 120.0, 6.0, 10.0, 0.45, 0.29),
	ICE("ice", "glacierscale", ChatFormatting.AQUA, 120.0, 6.0, 10.0, 0.45, 0.29),
	LIGHTNING("lightning", "stormscale", ChatFormatting.YELLOW, 105.0, 4.0, 9.5, 0.35, 0.34);

	private final String id;
	private final String armorPrefix;
	private final ChatFormatting color;
	private final double maxHealth;
	private final double armor;
	private final double attackDamage;
	private final double knockbackResistance;
	private final double movementSpeed;

	WyvernElement(String id, String armorPrefix, ChatFormatting color,
			double maxHealth, double armor, double attackDamage, double knockbackResistance, double movementSpeed) {
		this.id = id;
		this.armorPrefix = armorPrefix;
		this.color = color;
		this.maxHealth = maxHealth;
		this.armor = armor;
		this.attackDamage = attackDamage;
		this.knockbackResistance = knockbackResistance;
		this.movementSpeed = movementSpeed;
	}

	public String id() {
		return id;
	}

	public String entityId() {
		return id + "_wyvern";
	}

	public String scaleId() {
		return id + "_wyvern_scale";
	}

	public String armorPrefix() {
		return armorPrefix;
	}

	public ChatFormatting color() {
		return color;
	}

	public double maxHealth() {
		return maxHealth;
	}

	public double armor() {
		return armor;
	}

	public double attackDamage() {
		return attackDamage;
	}

	public double knockbackResistance() {
		return knockbackResistance;
	}

	public double movementSpeed() {
		return movementSpeed;
	}
}
