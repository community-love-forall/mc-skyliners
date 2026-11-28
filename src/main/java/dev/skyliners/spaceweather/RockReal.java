package dev.skyliners.spaceweather;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RockReal(long startedAt, int id, UUID body, Stage stage, float size) implements CustomPacketPayload {
    public static final Type<RockReal> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "rock_real"));
    public static final StreamCodec<ByteBuf, RockReal> STREAM_CODEC = StreamCodec.of(RockReal::write, RockReal::read);

    public enum Stage {
        BODY, DRAWN, GONE;

        static Stage of(int index) {
            Stage[] stages = values();
            return index >= 0 && index < stages.length ? stages[index] : GONE;
        }
    }

    private static void write(ByteBuf buffer, RockReal told) {
        buffer.writeLong(told.startedAt());
        buffer.writeInt(told.id());
        UUIDUtil.STREAM_CODEC.encode(buffer, told.body());
        buffer.writeByte(told.stage().ordinal());
        buffer.writeFloat(told.size());
    }

    private static RockReal read(ByteBuf buffer) {
        long startedAt = buffer.readLong();
        int id = buffer.readInt();
        UUID body = UUIDUtil.STREAM_CODEC.decode(buffer);
        Stage stage = Stage.of(buffer.readByte());
        return new RockReal(startedAt, id, body, stage, buffer.readFloat());
    }

    @Override
    public Type<RockReal> type() {
        return TYPE;
    }
}
