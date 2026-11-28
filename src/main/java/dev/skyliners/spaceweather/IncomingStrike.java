package dev.skyliners.spaceweather;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record IncomingStrike(SpaceWeather.Kind kind, int id, Vec3 onHer, Vec3 way, long at, long seed, float size,
                             float speed) implements CustomPacketPayload {
    public static final Type<IncomingStrike> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "incoming_strike"));
    public static final StreamCodec<ByteBuf, IncomingStrike> STREAM_CODEC = StreamCodec.of(IncomingStrike::write, IncomingStrike::read);
    private static final double TICKS = 20;

    private static void write(ByteBuf buffer, IncomingStrike strike) {
        buffer.writeByte(strike.kind().ordinal());
        buffer.writeInt(strike.id());
        SpaceWeatherShown.writeVec(buffer, strike.onHer());
        writeFloats(buffer, strike.way());
        buffer.writeLong(strike.at());
        buffer.writeLong(strike.seed());
        buffer.writeFloat(strike.size());
        buffer.writeFloat(strike.speed());
    }

    private static IncomingStrike read(ByteBuf buffer) {
        SpaceWeather.Kind kind = SpaceWeather.Kind.of(buffer.readByte());
        int id = buffer.readInt();
        Vec3 onHer = SpaceWeatherShown.readVec(buffer);
        Vec3 way = readFloats(buffer);
        long at = buffer.readLong();
        long seed = buffer.readLong();
        float size = buffer.readFloat();
        return new IncomingStrike(kind, id, onHer, way, at, seed, size, buffer.readFloat());
    }

    private static void writeFloats(ByteBuf buffer, Vec3 vec) {
        buffer.writeFloat((float) vec.x);
        buffer.writeFloat((float) vec.y);
        buffer.writeFloat((float) vec.z);
    }

    private static Vec3 readFloats(ByteBuf buffer) {
        return new Vec3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
    }

    public Vec3 position(Vec3 target, double now) {
        return target.subtract(way.scale((at - now) / TICKS * speed + size / 2));
    }

    public boolean rock() {
        return size > 0;
    }

    @Override
    public Type<IncomingStrike> type() {
        return TYPE;
    }
}
