package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import java.util.function.Supplier;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record HyperspaceWake(Stage stage, Vec3 at, Vec3 aboard, Vec3 ahead, float reach, int ticks) implements CustomPacketPayload {
    public static final Type<HyperspaceWake> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "hyperspace_wake"));
    public static final StreamCodec<ByteBuf, HyperspaceWake> STREAM_CODEC = StreamCodec.of(HyperspaceWake::write, HyperspaceWake::read);
    public static final double SEEN_WITHIN = 192;
    public static Supplier<Stretched> clientStretched = () -> null;

    public record Stretched(int jumps, double going, int goingFrames, double coming, int comingFrames) {
    }

    public enum Stage {
        GATHER, DEPART, INBOUND, ARRIVE;

        static Stage of(int index) {
            Stage[] stages = values();
            return stages[Mth.clamp(index, 0, stages.length - 1)];
        }
    }

    private static void write(ByteBuf buffer, HyperspaceWake wake) {
        buffer.writeByte(wake.stage().ordinal());
        writeVec(buffer, wake.at());
        writeVec(buffer, wake.aboard());
        buffer.writeFloat((float) wake.ahead().x);
        buffer.writeFloat((float) wake.ahead().y);
        buffer.writeFloat((float) wake.ahead().z);
        buffer.writeFloat(wake.reach());
        buffer.writeShort(wake.ticks());
    }

    private static HyperspaceWake read(ByteBuf buffer) {
        Stage stage = Stage.of(buffer.readByte());
        Vec3 at = readVec(buffer);
        Vec3 aboard = readVec(buffer);
        Vec3 ahead = new Vec3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
        return new HyperspaceWake(stage, at, aboard, ahead, buffer.readFloat(), buffer.readShort());
    }

    private static void writeVec(ByteBuf buffer, Vec3 vec) {
        buffer.writeDouble(vec.x);
        buffer.writeDouble(vec.y);
        buffer.writeDouble(vec.z);
    }

    private static Vec3 readVec(ByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    @Override
    public Type<HyperspaceWake> type() {
        return TYPE;
    }
}
