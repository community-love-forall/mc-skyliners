package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LaunchShock(float strength) implements CustomPacketPayload {
    public static final Type<LaunchShock> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "launch_shock"));
    public static final StreamCodec<ByteBuf, LaunchShock> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.FLOAT, LaunchShock::strength,
        LaunchShock::new
    );

    @Override
    public Type<LaunchShock> type() {
        return TYPE;
    }
}
