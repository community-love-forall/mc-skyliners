package dev.skyliners.client;

import dev.skyliners.block.BallastValveBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class UpShipScene {
    private static final double SEEN = 160;
    private static final int DROPS = 10;
    private static final double DROP_SPREAD = 0.5;
    private static final int SPRAY = 2;

    private UpShipScene() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            return;
        }
        long now = level.getGameTime();
        for (BallastValveBlockEntity valve : BallastValveBlockEntity.loaded(level)) {
            long since = valve.since(now);
            if (since >= BallastValveBlockEntity.POUR_FROM && since < BallastValveBlockEntity.POUR_TO && valve.outlet() != null) {
                pour(level, player, SableClient.toWorld(level, Vec3.atCenterOf(valve.getBlockPos().offset(valve.outlet()))));
            }
        }
    }

    private static void pour(ClientLevel level, LocalPlayer player, Vec3 outlet) {
        if (outlet.distanceTo(player.position()) > SEEN) {
            return;
        }
        for (int drop = 0; drop < DROPS; drop++) {
            level.addAlwaysVisibleParticle(ParticleTypes.FALLING_WATER, true, outlet.x + level.random.nextGaussian() * DROP_SPREAD, outlet.y,
                outlet.z + level.random.nextGaussian() * DROP_SPREAD, 0, 0, 0);
        }
        for (int puff = 0; puff < SPRAY; puff++) {
            level.addAlwaysVisibleParticle(ParticleTypes.SPLASH, true, outlet.x + level.random.nextGaussian() * DROP_SPREAD, outlet.y,
                outlet.z + level.random.nextGaussian() * DROP_SPREAD, 0, 0, 0);
        }
    }
}
