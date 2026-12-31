package com.jheinz.tomyen.equipment;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.SimpleMenuProvider;

import com.jheinz.tomyen.MyMod;

/** Serverbound packets for opening the Equipment panel and firing active movement relics (Phase-Blink & Double-Jump). */
public final class EquipmentNetworking {
	private EquipmentNetworking() {
	}

	/** Opens the player's 4-slot Skyblock-style Equipment panel. */
	public record OpenEquipment() implements CustomPacketPayload {
		public static final OpenEquipment INSTANCE = new OpenEquipment();
		public static final Type<OpenEquipment> TYPE = new Type<>(MyMod.id("open_equipment"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenEquipment> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<OpenEquipment> type() {
			return TYPE;
		}
	}

	/** Triggered on sneak+jump while wearing Phase-Step Cloak, Riftwalker Mantle, or full Voidsteel armor. */
	public record PhaseBlink() implements CustomPacketPayload {
		public static final PhaseBlink INSTANCE = new PhaseBlink();
		public static final Type<PhaseBlink> TYPE = new Type<>(MyMod.id("equipment_phase_blink"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PhaseBlink> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<PhaseBlink> type() {
			return TYPE;
		}
	}

	/** Triggered on mid-air jump while wearing Fae-Wing Cape or Riftwalker Mantle. */
	public record DoubleJump() implements CustomPacketPayload {
		public static final DoubleJump INSTANCE = new DoubleJump();
		public static final Type<DoubleJump> TYPE = new Type<>(MyMod.id("equipment_double_jump"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DoubleJump> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<DoubleJump> type() {
			return TYPE;
		}
	}

	public static void initialize() {
		PayloadTypeRegistry.serverboundPlay().register(OpenEquipment.TYPE, OpenEquipment.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PhaseBlink.TYPE, PhaseBlink.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DoubleJump.TYPE, DoubleJump.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(OpenEquipment.TYPE, (payload, context) -> {
			var player = context.player();
			if (player.isAlive() && !player.isSpectator()) {
				player.openMenu(new SimpleMenuProvider(
						(syncId, inv, p) -> new EquipmentMenu(syncId, inv, new EquipmentSlots.EquipmentContainer(p)),
						Component.translatable("container.tomyen.equipment")));
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(PhaseBlink.TYPE, (payload, context) ->
				EquipmentEffects.tryPhaseBlink(context.player()));

		ServerPlayNetworking.registerGlobalReceiver(DoubleJump.TYPE, (payload, context) ->
				EquipmentEffects.tryDoubleJump(context.player()));
	}
}
