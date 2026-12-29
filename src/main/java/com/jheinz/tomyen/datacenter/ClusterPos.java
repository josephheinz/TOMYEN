package com.jheinz.tomyen.datacenter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A saved pointer to a {@link ClusterTerminalBlockEntity} in any dimension, stored on linked gear and drones. */
public record ClusterPos(ResourceKey<Level> dimension, BlockPos pos) {
	public static final Codec<ClusterPos> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(ClusterPos::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(ClusterPos::pos)
	).apply(instance, ClusterPos::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, ClusterPos> STREAM_CODEC = StreamCodec.composite(
			ResourceKey.streamCodec(Registries.DIMENSION), ClusterPos::dimension,
			BlockPos.STREAM_CODEC, ClusterPos::pos,
			ClusterPos::new);
}
