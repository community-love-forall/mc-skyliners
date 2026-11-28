package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record HyperspaceSound(Part part, Vec3 at) implements CustomPacketPayload {
    public static final Type<HyperspaceSound> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "hyperspace_sound"));
    public static final StreamCodec<ByteBuf, HyperspaceSound> STREAM_CODEC = StreamCodec.of(HyperspaceSound::write, HyperspaceSound::read);
    public static final double HEARD_WITHIN = 640;

    public enum Part {
        CHARGE, WHUMP, RUSH, THUNDER;

        static Part of(int index) {
            Part[] parts = values();
            return parts[Mth.clamp(index, 0, parts.length - 1)];
        }

        public boolean bang() {
            return this == WHUMP || this == THUNDER;
        }
    }

    private static void write(ByteBuf buffer, HyperspaceSound sound) {
        buffer.writeByte(sound.part().ordinal());
        buffer.writeDouble(sound.at().x);
        buffer.writeDouble(sound.at().y);
        buffer.writeDouble(sound.at().z);
    }

    private static HyperspaceSound read(ByteBuf buffer) {
        Part part = Part.of(buffer.readByte());
        return new HyperspaceSound(part, new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
    }

    @Override
    public Type<HyperspaceSound> type() {
        return TYPE;
    }
}
