package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SetAutopilot(BlockPos pos, Action action, AutopilotBlockEntity.Settings settings) implements CustomPacketPayload {
    public enum Action {
        FLY, LAND, OFF
    }

    public static final Type<SetAutopilot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "set_autopilot"));
    public static final StreamCodec<FriendlyByteBuf, SetAutopilot> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetAutopilot::pos,
        NeoForgeStreamCodecs.enumCodec(Action.class), SetAutopilot::action,
        AutopilotBlockEntity.Settings.STREAM_CODEC, SetAutopilot::settings,
        SetAutopilot::new
    );

    @Override
    public Type<SetAutopilot> type() {
        return TYPE;
    }

    public static void handle(SetAutopilot payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.workedBy(player, payload.pos());
        if (autopilot == null) {
            return;
        }
        Component assembling = payload.action() == Action.FLY ? autopilot.assembleToFly(player, payload.settings()) : null;
        if (assembling != null && !autopilot.assembling()) {
            PacketDistributor.sendToPlayer(player, new AssemblyFailed(payload.pos()));
        }
        player.displayClientMessage(assembling != null ? assembling : autopilot.set(payload.action(), payload.settings()), false);
        player.level().playSound(null, payload.pos(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 1.4F);
    }
}
