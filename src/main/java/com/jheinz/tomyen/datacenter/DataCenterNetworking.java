package com.jheinz.tomyen.datacenter;

import java.util.List;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import com.jheinz.tomyen.MyMod;

/** Network payloads for Tech Tree sync, research selection, and Orbital Scanner live radar pings. */
public final class DataCenterNetworking {
	public static final int CREATIVE_UNLOCK_ALL = -99;

	private DataCenterNetworking() {
	}

	public record TechTreeSync(int unlockedMask, int activeNodeIndex, int progress, int highestAiTier)
			implements CustomPacketPayload {
		public static final Type<TechTreeSync> TYPE = new Type<>(MyMod.id("datacenter_tech_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TechTreeSync> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, TechTreeSync::unlockedMask,
				ByteBufCodecs.VAR_INT, TechTreeSync::activeNodeIndex,
				ByteBufCodecs.VAR_INT, TechTreeSync::progress,
				ByteBufCodecs.VAR_INT, TechTreeSync::highestAiTier,
				TechTreeSync::new);

		@Override
		public Type<TechTreeSync> type() {
			return TYPE;
		}
	}

	public record SelectResearch(int nodeIndex) implements CustomPacketPayload {
		public static final Type<SelectResearch> TYPE = new Type<>(MyMod.id("datacenter_select_research"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectResearch> CODEC =
				ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(SelectResearch::new, SelectResearch::nodeIndex);

		@Override
		public Type<SelectResearch> type() {
			return TYPE;
		}
	}

	public record ScanHit(BlockPos pos, String label, int color) {
		public static final StreamCodec<RegistryFriendlyByteBuf, ScanHit> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, ScanHit::pos,
				ByteBufCodecs.STRING_UTF8, ScanHit::label,
				ByteBufCodecs.INT, ScanHit::color,
				ScanHit::new);
	}

	public record ScannerResults(String modeName, int radius, int flops, List<ScanHit> hits)
			implements CustomPacketPayload {
		public static final Type<ScannerResults> TYPE = new Type<>(MyMod.id("datacenter_scanner_results"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ScannerResults> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, ScannerResults::modeName,
				ByteBufCodecs.VAR_INT, ScannerResults::radius,
				ByteBufCodecs.VAR_INT, ScannerResults::flops,
				ScanHit.CODEC.apply(ByteBufCodecs.list()), ScannerResults::hits,
				ScannerResults::new);

		@Override
		public Type<ScannerResults> type() {
			return TYPE;
		}
	}

	public static void sendSync(ServerPlayer player, TechTreeSync payload) {
		ServerPlayNetworking.send(player, payload);
	}

	public static void sendScannerResults(ServerPlayer player, ScannerResults payload) {
		ServerPlayNetworking.send(player, payload);
	}

	public static void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(TechTreeSync.TYPE, TechTreeSync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ScannerResults.TYPE, ScannerResults.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SelectResearch.TYPE, SelectResearch.CODEC);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				TechTreeState.get(server.overworld()).syncTo(handler.player));

		ServerPlayNetworking.registerGlobalReceiver(SelectResearch.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			TechTreeState state = TechTreeState.get(player.level().getServer().overworld());
			if (payload.nodeIndex() == CREATIVE_UNLOCK_ALL) {
				if (player.isCreative()) {
					state.unlockAllCreative(player.level().getServer());
					player.sendOverlayMessage(Component.literal("Creative: Unlocked all Computing Tech Tree nodes!")
							.withStyle(ChatFormatting.GOLD));
				}
				return;
			}
			TechTree.Node node = TechTree.byIndex(payload.nodeIndex());
			if (state.selectResearch(player.level().getServer(), payload.nodeIndex()) && node != null) {
				player.sendOverlayMessage(Component.literal("Researching: " + node.title() + " (" + node.cost() + " CP)")
						.withStyle(ChatFormatting.AQUA));
			}
		});
	}
}
