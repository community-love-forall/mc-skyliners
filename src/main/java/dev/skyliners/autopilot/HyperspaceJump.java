package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public record HyperspaceJump(Stage stage, int ticks) implements CustomPacketPayload {
    public static final Type<HyperspaceJump> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "hyperspace_jump"));
    public static final StreamCodec<ByteBuf, HyperspaceJump> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT.map(Stage::of, Stage::ordinal), HyperspaceJump::stage,
        ByteBufCodecs.VAR_INT, HyperspaceJump::ticks,
        HyperspaceJump::new
    );

    public enum Stage {
        SPOOL, GO, ARRIVE, CANCEL;

        static Stage of(int index) {
            Stage[] stages = values();
            return stages[Mth.clamp(index, 0, stages.length - 1)];
        }
    }

    @Override
    public Type<HyperspaceJump> type() {
        return TYPE;
    }
}
