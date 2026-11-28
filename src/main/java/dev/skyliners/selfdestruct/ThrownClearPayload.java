package dev.skyliners.selfdestruct;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ThrownClearPayload() implements CustomPacketPayload {
    public static final ThrownClearPayload INSTANCE = new ThrownClearPayload();
    public static final Type<ThrownClearPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "thrown_clear"));
    public static final StreamCodec<ByteBuf, ThrownClearPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<ThrownClearPayload> type() {
        return TYPE;
    }
}
