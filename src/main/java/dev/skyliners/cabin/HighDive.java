package dev.skyliners.cabin;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.FirstFlight;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class HighDive {
    private static final int AFTER_BOUNCE = 60;
    private static final float DIVE_FALL = 3;
    private static final double AIRBORNE_METRES = 15;
    private static final int DROPS = 60;
    private static final double SPREAD = 0.8;
    private static final double SPREAD_UP = 0.3;
    private static final double DROP_SPEED = 0.4;
    private static final float SPLASH_VOLUME = 1.5F;
    private static final float SPLASH_PITCH = 0.7F;

    private record Fall(float distance, boolean inWater) {
    }

    private static final Map<ServerPlayer, Fall> LAST_TICK = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> BOUNCED = new WeakHashMap<>();

    private HighDive() {
    }

    public static void bounced(ServerPlayer player) {
        BOUNCED.put(player, player.level().getGameTime());
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Fall last = LAST_TICK.put(player, new Fall(player.fallDistance, player.isInWater()));
        if (last == null || last.inWater() || !player.isInWater()) {
            return;
        }
        Long bounce = BOUNCED.remove(player);
        boolean offBoard = bounce != null && player.level().getGameTime() - bounce <= AFTER_BOUNCE;
        if (!offBoard && last.distance() < DIVE_FALL) {
            return;
        }
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, SPLASH_VOLUME, SPLASH_PITCH);
        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.5, player.getZ(), DROPS, SPREAD, SPREAD_UP, SPREAD, DROP_SPEED);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(player.getX()), Mth.floor(player.getZ()));
        if (player.getY() - ground > AIRBORNE_METRES * SkylinersConfig.SCALE.get()) {
            FirstFlight.CANNONBALL.award(player);
        }
    }
}
