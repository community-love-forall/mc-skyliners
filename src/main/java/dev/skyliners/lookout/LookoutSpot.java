package dev.skyliners.lookout;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.SetAutopilot;
import dev.skyliners.block.LookoutGlassBlockEntity;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record LookoutSpot(BlockPos glass, int x, int z) implements CustomPacketPayload {
    public static final int RANGE = 256;
    private static final double AIM_SLACK = 15;
    private static final float BELL_VOLUME = 1.5F;

    public static final Type<LookoutSpot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "lookout_spot"));
    public static final StreamCodec<FriendlyByteBuf, LookoutSpot> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, LookoutSpot::glass,
        ByteBufCodecs.VAR_INT, LookoutSpot::x,
        ByteBufCodecs.VAR_INT, LookoutSpot::z,
        LookoutSpot::new
    );

    @Override
    public Type<LookoutSpot> type() {
        return TYPE;
    }

    public static void handle(LookoutSpot payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator() || !SkylinersConfig.LOOKOUT.get()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.glass();
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof LookoutGlassBlockEntity glass) || !Container.stillValidBlockEntity(glass, player)) {
            return;
        }
        long now = level.getGameTime();
        Vec3 spot = ground(level, payload.x(), payload.z());
        if (spot == null || !glass.ready(now) || !seen(player, spot)) {
            return;
        }
        glass.spot(player, payload.x(), payload.z(), now);
        level.playSound(null, pos, SkylinersRegistry.LOOKOUT_BELL.get(), SoundSource.BLOCKS, BELL_VOLUME, 1);
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, pos);
        if (autopilot != null) {
            pinIfAlone(level, player, glass, autopilot, new BlockPos(payload.x(), 0, payload.z()));
        }
    }

    @Nullable
    private static Vec3 ground(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null || !level.getWorldBorder().isWithinBounds(x, z)) {
            return null;
        }
        return new Vec3(x + 0.5, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1, z + 0.5);
    }

    private static boolean seen(ServerPlayer player, Vec3 spot) {
        Vec3 toward = spot.subtract(player.getEyePosition());
        if (toward.length() > RANGE + 1 || toward.lengthSqr() < 1) {
            return false;
        }
        double cosine = toward.normalize().dot(player.getLookAngle());
        return cosine >= Math.cos(Math.toRadians(AIM_SLACK));
    }

    private static void pinIfAlone(ServerLevel level, ServerPlayer lookout, LookoutGlassBlockEntity glass, AutopilotBlockEntity autopilot, BlockPos spot) {
        if (autopilot.phase() == AutopilotBlockEntity.Phase.OFF || autopilot.phase() == AutopilotBlockEntity.Phase.ROLLOUT || autopilot.comingIn()) {
            return;
        }
        for (ServerPlayer other : level.players()) {
            if (other != lookout && Boolean.TRUE.equals(SableFlight.rides(other, glass))) {
                return;
            }
        }
        AutopilotBlockEntity.Settings now = autopilot.offered();
        AutopilotBlockEntity.Settings pinned = new AutopilotBlockEntity.Settings(now.speed(), now.altitude(), now.heading(),
            AutopilotBlockEntity.Lateral.DESTINATION, now.circle(), spot, now.landAtPin());
        lookout.displayClientMessage(autopilot.set(SetAutopilot.Action.FLY, pinned), false);
    }
}
