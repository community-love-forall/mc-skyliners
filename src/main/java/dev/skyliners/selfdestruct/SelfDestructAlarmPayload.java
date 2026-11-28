package dev.skyliners.selfdestruct;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SelfDestructAlarmPayload(int ticks) implements CustomPacketPayload {
    public static final SelfDestructAlarmPayload NONE = new SelfDestructAlarmPayload(0);
    public static final Type<SelfDestructAlarmPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "self_destruct_alarm"));
    public static final StreamCodec<ByteBuf, SelfDestructAlarmPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(SelfDestructAlarmPayload::new, SelfDestructAlarmPayload::ticks);

    @Override
    public Type<SelfDestructAlarmPayload> type() {
        return TYPE;
    }
}
