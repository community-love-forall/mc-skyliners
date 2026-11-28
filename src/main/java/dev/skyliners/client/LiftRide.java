package dev.skyliners.client;

import dev.skyliners.entity.LiftCar;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class LiftRide {
    private static final int JOINING = 600;

    private LiftRide() {
    }

    public static void onLevelTick(LevelTickEvent.Pre event) {
        if (event.getLevel().isClientSide) {
            LiftCar.clientTick();
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player.isPassenger() || player.isSpectator()) {
            return;
        }
        if (waitingForGround(player)) {
            player.setDeltaMovement(Vec3.ZERO);
            return;
        }
        for (LiftCar car : LiftCar.cars(player.level())) {
            carry(player, car);
        }
    }

    private static boolean waitingForGround(LocalPlayer player) {
        return player.tickCount < JOINING && player.level().getChunk(player.getBlockX() >> 4, player.getBlockZ() >> 4, ChunkStatus.FULL, false) == null;
    }

    private static void carry(LocalPlayer player, LiftCar car) {
        Level level = player.level();
        Vec3 feet = SableClient.toPlot(level, car.machine(), player.position(), true);
        double stand = car.standing(feet);
        if (Double.isNaN(stand) || stand == feet.y) {
            return;
        }
        Vec3 along = SableClient.toWorld(level, new Vec3(feet.x, stand, feet.z)).subtract(SableClient.toWorld(level, feet));
        player.setPos(player.position().add(along));
        if (stand > feet.y + car.rose()) {
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, Math.max(0, motion.y), motion.z);
            player.resetFallDistance();
        }
    }
}
