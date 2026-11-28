package dev.skyliners.cabin;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class AirPockets {
    private static final double MIN_HEIGHT = 60;
    private static final double TOP_HEIGHT = 200;
    private static final double MIN_SPEED = 20;
    private static final double LOW_CHANCE = 1.0 / (4 * 60 * 20);
    private static final double HIGH_CHANCE = 1.0 / (60 * 20);
    private static final double RAIN_CHANCE = 1.5;
    private static final double STORM_CHANCE = 3;
    private static final double STORM_DEPTH = 1.5;
    private static final int DROP_TICKS = 12;
    private static final double SINK_PER_TICK = 0.6;
    private static final double FLOAT = 0.35;

    private int left;
    private double depth;

    public void tick(ServerLevel level, BlockEntity anchor, Vec3 middle, double height, double speed) {
        if (left > 0) {
            left--;
            SableFlight.jolt(anchor, new Vec3(0, -SINK_PER_TICK * depth, 0));
            return;
        }
        if (!SkylinersConfig.AIR_POCKETS.get() || height < MIN_HEIGHT || speed < MIN_SPEED) {
            return;
        }
        Weather weather = Weather.at(level, middle);
        if (level.getRandom().nextDouble() < chance(height, weather)) {
            drop(level, anchor, middle, weather);
        }
    }

    private static double chance(double height, Weather weather) {
        double high = Mth.clamp((height - MIN_HEIGHT) / (TOP_HEIGHT - MIN_HEIGHT), 0, 1);
        double clear = Mth.lerp(high, LOW_CHANCE, HIGH_CHANCE);
        return clear * switch (weather) {
            case CLEAR -> 1;
            case RAIN -> RAIN_CHANCE;
            case STORM -> STORM_CHANCE;
        };
    }

    private void drop(ServerLevel level, BlockEntity anchor, Vec3 middle, Weather weather) {
        RandomSource random = level.getRandom();
        depth = (weather == Weather.STORM ? STORM_DEPTH : 1) * (0.7 + 0.3 * random.nextDouble());
        left = DROP_TICKS;
        AirPocketPayload payload = new AirPocketPayload((float) depth);
        long seed = random.nextLong();
        for (ServerPlayer player : Aboard.players(anchor)) {
            PacketDistributor.sendToPlayer(player, payload);
            player.connection.send(new ClientboundSoundEntityPacket(SkylinersRegistry.AIR_POCKET, SoundSource.AMBIENT, player, 1.0F, 1.0F, seed));
        }
        for (Entity entity : Turbulence.loose(level, anchor, middle)) {
            entity.push(0, FLOAT * Math.min(depth, 1), 0);
            entity.hurtMarked = true;
        }
    }
}
