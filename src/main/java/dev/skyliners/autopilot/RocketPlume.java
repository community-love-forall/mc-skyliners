package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RocketPlume(double x, double y, double z, float round, boolean falling) implements CustomPacketPayload {
    public static final Type<RocketPlume> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "rocket_plume"));
    public static final StreamCodec<ByteBuf, RocketPlume> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE, RocketPlume::x,
        ByteBufCodecs.DOUBLE, RocketPlume::y,
        ByteBufCodecs.DOUBLE, RocketPlume::z,
        ByteBufCodecs.FLOAT, RocketPlume::round,
        ByteBufCodecs.BOOL, RocketPlume::falling,
        RocketPlume::new
    );

    @Override
    public Type<RocketPlume> type() {
        return TYPE;
    }
}
