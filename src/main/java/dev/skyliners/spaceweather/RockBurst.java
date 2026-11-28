package dev.skyliners.spaceweather;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record RockBurst(long startedAt, int id, Vec3 at, Vec3 way) implements CustomPacketPayload {
    public static final Type<RockBurst> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "rock_burst"));
    public static final StreamCodec<ByteBuf, RockBurst> STREAM_CODEC = StreamCodec.of(RockBurst::write, RockBurst::read);

    private static void write(ByteBuf buffer, RockBurst burst) {
        buffer.writeLong(burst.startedAt());
        buffer.writeInt(burst.id());
        SpaceWeatherShown.writeVec(buffer, burst.at());
        buffer.writeFloat((float) burst.way().x);
        buffer.writeFloat((float) burst.way().y);
        buffer.writeFloat((float) burst.way().z);
    }

    private static RockBurst read(ByteBuf buffer) {
        long startedAt = buffer.readLong();
        int id = buffer.readInt();
        Vec3 at = SpaceWeatherShown.readVec(buffer);
        return new RockBurst(startedAt, id, at, new Vec3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat()));
    }

    @Override
    public Type<RockBurst> type() {
        return TYPE;
    }
}
