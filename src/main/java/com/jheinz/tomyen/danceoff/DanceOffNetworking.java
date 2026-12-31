package com.jheinz.tomyen.danceoff;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.jheinz.tomyen.MyMod;

/**
 * Network packets for the 8-beat Villager Dance-Off rhythm showdown.
 */
public final class DanceOffNetworking {
	public static final int GRADE_MISS = 0;
	public static final int GRADE_GOOD = 1;
	public static final int GRADE_PERFECT = 2;

	private DanceOffNetworking() {
	}

	/** S2C: Start an 8-beat rhythm showdown against the given villager. */
	public record StartPayload(int sessionId, int villagerEntityId, long seed, int totalBeats) implements CustomPacketPayload {
		public static final Type<StartPayload> TYPE = new Type<>(MyMod.id("dance_off_start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StartPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, StartPayload::sessionId,
				ByteBufCodecs.VAR_INT, StartPayload::villagerEntityId,
				ByteBufCodecs.VAR_LONG, StartPayload::seed,
				ByteBufCodecs.VAR_INT, StartPayload::totalBeats,
				StartPayload::new);

		@Override
		public Type<StartPayload> type() {
			return TYPE;
		}
	}

	/** C2S: Player completed one beat with grade (0=MISS, 1=GOOD, 2=PERFECT). */
	public record BeatHitPayload(int sessionId, int beatIndex, int grade) implements CustomPacketPayload {
		public static final Type<BeatHitPayload> TYPE = new Type<>(MyMod.id("dance_off_beat"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BeatHitPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, BeatHitPayload::sessionId,
				ByteBufCodecs.VAR_INT, BeatHitPayload::beatIndex,
				ByteBufCodecs.VAR_INT, BeatHitPayload::grade,
				BeatHitPayload::new);

		@Override
		public Type<BeatHitPayload> type() {
			return TYPE;
		}
	}

	/** C2S: Client cancelled or aborted the showdown. */
	public record CancelPayload(int sessionId) implements CustomPacketPayload {
		public static final Type<CancelPayload> TYPE = new Type<>(MyMod.id("dance_off_cancel"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CancelPayload> CODEC =
				ByteBufCodecs.VAR_INT.map(CancelPayload::new, CancelPayload::sessionId).cast();

		@Override
		public Type<CancelPayload> type() {
			return TYPE;
		}
	}

	/** S2C: Authoritative Dance-Off verdict for the client HUD end banner. */
	public record EndPayload(int sessionId, boolean won, int score, int maxScore, int perfects, int emeralds,
			boolean droppedDisc) implements CustomPacketPayload {
		public static final Type<EndPayload> TYPE = new Type<>(MyMod.id("dance_off_end"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EndPayload> CODEC = new StreamCodec<>() {
			@Override
			public EndPayload decode(RegistryFriendlyByteBuf buf) {
				int sid = ByteBufCodecs.VAR_INT.decode(buf);
				boolean won = buf.readBoolean();
				int score = ByteBufCodecs.VAR_INT.decode(buf);
				int maxScore = ByteBufCodecs.VAR_INT.decode(buf);
				int perfects = ByteBufCodecs.VAR_INT.decode(buf);
				int emeralds = ByteBufCodecs.VAR_INT.decode(buf);
				boolean disc = buf.readBoolean();
				return new EndPayload(sid, won, score, maxScore, perfects, emeralds, disc);
			}

			@Override
			public void encode(RegistryFriendlyByteBuf buf, EndPayload payload) {
				ByteBufCodecs.VAR_INT.encode(buf, payload.sessionId());
				buf.writeBoolean(payload.won());
				ByteBufCodecs.VAR_INT.encode(buf, payload.score());
				ByteBufCodecs.VAR_INT.encode(buf, payload.maxScore());
				ByteBufCodecs.VAR_INT.encode(buf, payload.perfects());
				ByteBufCodecs.VAR_INT.encode(buf, payload.emeralds());
				buf.writeBoolean(payload.droppedDisc());
			}
		};

		@Override
		public Type<EndPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(StartPayload.TYPE, StartPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EndPayload.TYPE, EndPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BeatHitPayload.TYPE, BeatHitPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CancelPayload.TYPE, CancelPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(BeatHitPayload.TYPE, (payload, context) ->
				DanceOff.onBeatHit(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(CancelPayload.TYPE, (payload, context) ->
				DanceOff.onCancel(context.player(), payload.sessionId()));
	}
}
