package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

final class RocketPlumes {
    private static final double SMOKE_UNDER = 40;
    private static final double SMOKE_FROM = 0.8;
    private static final double SMOKE_OVER = 0.5;
    private static final double BLAZE_UNDER = 15;
    private static final int BLAZE_FLAMES = 90;
    private static final double BLAZE_SPREAD = 1.25;
    private static final double BLAZE_SPEED = 0.15;
    private static final int EMBERS = 6;
    private static final double GLOW_FROM = 500;
    private static final double GLOW_FALL = 20;
    private static final double FLAMES_CLEAR = 1;
    private static final double SEEN_WITHIN = 256;

    private RocketPlumes() {
    }

    static void tick(ServerLevel level, SableFlight.State flight, double radio, int footBelow, double thrust) {
        if (!SkylinersConfig.ROCKET_PLUMES.get()) {
            return;
        }
        Vec3 foot = flight.position().subtract(flight.up().scale(footBelow));
        if (thrust > 0 && radio < SMOKE_UNDER) {
            smoke(level, foot, footBelow);
        }
        if (thrust > 0 && radio < BLAZE_UNDER) {
            blaze(level, foot, footBelow);
        }
        if (flight.position().y > GLOW_FROM && flight.velocity().y < -GLOW_FALL) {
            flames(level, foot, footBelow);
        }
    }

    private static void smoke(ServerLevel level, Vec3 foot, int footBelow) {
        Vec3 under = ground(level, foot);
        double from = RocketSilhouette.body(RocketSilhouette.height() / 2) * RocketSilhouette.scaleOf(footBelow) * SMOKE_FROM;
        tell(level, under, new RocketPlume(under.x, under.y, under.z, (float) from, false));
    }

    private static void blaze(ServerLevel level, Vec3 foot, int footBelow) {
        Vec3 under = ground(level, foot);
        double spread = BLAZE_SPREAD * RocketSilhouette.scaleOf(footBelow);
        send(level, ParticleTypes.FLAME, under, BLAZE_FLAMES, spread, BLAZE_SPEED);
        send(level, ParticleTypes.LAVA, under, EMBERS, spread, 0);
    }

    private static Vec3 ground(ServerLevel level, Vec3 foot) {
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(foot.x), Mth.floor(foot.z));
        return new Vec3(foot.x, ground + SMOKE_OVER, foot.z);
    }

    private static void flames(ServerLevel level, Vec3 foot, int footBelow) {
        double out = (RocketSilhouette.body(RocketSilhouette.height() / 2) + FLAMES_CLEAR) * RocketSilhouette.scaleOf(footBelow);
        tell(level, foot, new RocketPlume(foot.x, foot.y, foot.z, (float) out, true));
    }

    static void tell(ServerLevel level, Vec3 at, CustomPacketPayload message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < SEEN_WITHIN * SEEN_WITHIN) {
                PacketDistributor.sendToPlayer(player, message);
            }
        }
    }

    static void send(ServerLevel level, ParticleOptions kind, Vec3 at, int count, double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < SEEN_WITHIN * SEEN_WITHIN) {
                level.sendParticles(player, kind, true, at.x, at.y, at.z, count, spread, spread / 4, spread, speed);
            }
        }
    }
}
