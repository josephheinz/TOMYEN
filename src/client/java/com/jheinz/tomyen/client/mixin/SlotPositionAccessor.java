package com.jheinz.tomyen.client.mixin;

import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allows repositioning wrapped accessory slots inside Creative's Survival Inventory tab. */
@Mixin(Slot.class)
public interface SlotPositionAccessor {
	@Accessor("x")
	@Mutable
	void tomyen$setX(int x);

	@Accessor("y")
	@Mutable
	void tomyen$setY(int y);
}
