package dev.skyliners.rover;

import dev.skyliners.Skyliners;
import dev.skyliners.entity.Rover;
import dev.skyliners.item.RoverRemoteItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DriveRover(int rover, float forward, float turn, boolean honk) implements CustomPacketPayload {
    public static final Type<DriveRover> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "drive_rover"));
    public static final StreamCodec<FriendlyByteBuf, DriveRover> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, DriveRover::rover,
        ByteBufCodecs.FLOAT, DriveRover::forward,
        ByteBufCodecs.FLOAT, DriveRover::turn,
        ByteBufCodecs.BOOL, DriveRover::honk,
        DriveRover::new
    );

    @Override
    public Type<DriveRover> type() {
        return TYPE;
    }

    public static void handle(DriveRover payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        if (!(player.serverLevel().getEntity(payload.rover()) instanceof Rover rover) || rover.isRemoved() || !RoverRemoteItem.inHand(player, rover.getUUID())
            || !rover.withinReach(player)) {
            return;
        }
        rover.drive(player, held(payload.forward()), held(payload.turn()), payload.honk());
        if (rover.state() == Rover.State.OUT || rover.state() == Rover.State.LOWERING) {
            RoverDrivers.heard(player);
        }
    }

    private static float held(float input) {
        return Float.isFinite(input) ? Mth.clamp(input, -1, 1) : 0;
    }
}
