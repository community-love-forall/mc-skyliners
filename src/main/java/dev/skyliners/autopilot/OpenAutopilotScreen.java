package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenAutopilotScreen(BlockPos pos, AutopilotBlockEntity.Settings settings, boolean takeoff, boolean assembles, Limits limits,
                                  float gravity)
    implements CustomPacketPayload {
    public static final Type<OpenAutopilotScreen> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "open_autopilot_screen"));
    public static final StreamCodec<FriendlyByteBuf, OpenAutopilotScreen> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, OpenAutopilotScreen::pos,
        AutopilotBlockEntity.Settings.STREAM_CODEC, OpenAutopilotScreen::settings,
        ByteBufCodecs.BOOL, OpenAutopilotScreen::takeoff,
        ByteBufCodecs.BOOL, OpenAutopilotScreen::assembles,
        Limits.STREAM_CODEC, OpenAutopilotScreen::limits,
        ByteBufCodecs.FLOAT, OpenAutopilotScreen::gravity,
        OpenAutopilotScreen::new
    );

    public record Limits(int minAltitude, int maxAltitude, int minSpeed, int maxSpeed, int amberFrom, int redFrom) {
        public static final StreamCodec<FriendlyByteBuf, Limits> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Limits::minAltitude,
            ByteBufCodecs.VAR_INT, Limits::maxAltitude,
            ByteBufCodecs.VAR_INT, Limits::minSpeed,
            ByteBufCodecs.VAR_INT, Limits::maxSpeed,
            ByteBufCodecs.VAR_INT, Limits::amberFrom,
            ByteBufCodecs.VAR_INT, Limits::redFrom,
            Limits::new
        );
    }

    @Override
    public Type<OpenAutopilotScreen> type() {
        return TYPE;
    }
}
