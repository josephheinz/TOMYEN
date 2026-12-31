package com.jheinz.tomyen.worldevents.cheese;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import com.jheinz.tomyen.MyMod;

/**
 * Lunar Gravity: eaten from a Moon Cheese Wedge. Drops gravity by 65%, adds +12 blocks of safe fall distance,
 * and boosts jump strength by +0.2 for effortless moon-bounding.
 */
public class LunarGravityEffect extends MobEffect {
	private static final int COLOR = 0xF5D042;

	public LunarGravityEffect() {
		super(MobEffectCategory.BENEFICIAL, COLOR);
		addAttributeModifier(Attributes.GRAVITY, MyMod.id("effect.lunar_gravity.gravity"), -0.65,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, MyMod.id("effect.lunar_gravity.safe_fall"), 12.0,
				AttributeModifier.Operation.ADD_VALUE);
		addAttributeModifier(Attributes.JUMP_STRENGTH, MyMod.id("effect.lunar_gravity.jump"), 0.2,
				AttributeModifier.Operation.ADD_VALUE);
	}
}
