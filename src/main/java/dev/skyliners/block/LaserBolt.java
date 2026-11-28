package dev.skyliners.block;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record LaserBolt(Vec3 from, Vec3 to, int glow, int holder, boolean strikes) implements CustomPacketPayload {
    public static final int RED = 0xA0FF2020;
    public static final int AMBER = 0xA0FFA020;
    public static final int NO_HOLDER = -1;
    public static final double HELD_SPEED = 3;
    public static final Type<LaserBolt> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "laser_bolt"));
    public static final StreamCodec<ByteBuf, LaserBolt> STREAM_CODEC = StreamCodec.of(LaserBolt::write, LaserBolt::read);
    public static Supplier<Seen> clientSeen = () -> null;

    public record Seen(int received, int holder, int frames, int shown, boolean fromMuzzle, @Nullable Vec3 fromCamera, double flown,
        double streak) {
    }

    public LaserBolt(Vec3 from, Vec3 to, int glow) {
        this(from, to, glow, NO_HOLDER, true);
    }

    private static void write(ByteBuf buffer, LaserBolt bolt) {
        for (Vec3 end : new Vec3[]{bolt.from(), bolt.to()}) {
            buffer.writeDouble(end.x);
            buffer.writeDouble(end.y);
            buffer.writeDouble(end.z);
        }
        buffer.writeInt(bolt.glow());
        buffer.writeInt(bolt.holder());
        buffer.writeBoolean(bolt.strikes());
    }

    private static LaserBolt read(ByteBuf buffer) {
        Vec3 from = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        Vec3 to = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        return new LaserBolt(from, to, buffer.readInt(), buffer.readInt(), buffer.readBoolean());
    }

    @Override
    public Type<LaserBolt> type() {
        return TYPE;
    }
}
