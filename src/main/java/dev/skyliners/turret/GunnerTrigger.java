package dev.skyliners.turret;

import dev.skyliners.Skyliners;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record GunnerTrigger(boolean held, boolean rockets) implements CustomPacketPayload {
    public static final Type<GunnerTrigger> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "gunner_trigger"));
    public static final StreamCodec<ByteBuf, GunnerTrigger> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.BOOL, GunnerTrigger::held, ByteBufCodecs.BOOL, GunnerTrigger::rockets, GunnerTrigger::new);

    @Override
    public Type<GunnerTrigger> type() {
        return TYPE;
    }

    public static void handle(GunnerTrigger payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            LaserCannonBlockEntity.trigger(player, payload.held(), payload.rockets());
        }
    }
}
