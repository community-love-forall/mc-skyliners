package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UnstickAirliner(BlockPos pos) implements CustomPacketPayload {
    public static final Type<UnstickAirliner> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "unstick_airliner"));
    public static final StreamCodec<FriendlyByteBuf, UnstickAirliner> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, UnstickAirliner::pos,
        UnstickAirliner::new
    );

    @Override
    public Type<UnstickAirliner> type() {
        return TYPE;
    }

    public static void handle(UnstickAirliner payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            AutopilotBlockEntity autopilot = AutopilotBlockEntity.workedBy(player, payload.pos());
            Component said = autopilot != null ? autopilot.unstick() : null;
            if (said != null) {
                player.displayClientMessage(said, true);
            }
        }
    }
}
