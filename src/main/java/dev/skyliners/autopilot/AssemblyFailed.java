package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record AssemblyFailed(BlockPos pos) implements CustomPacketPayload {
    public static final Type<AssemblyFailed> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "assembly_failed"));
    public static final StreamCodec<FriendlyByteBuf, AssemblyFailed> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, AssemblyFailed::pos,
        AssemblyFailed::new
    );

    @Override
    public Type<AssemblyFailed> type() {
        return TYPE;
    }
}
