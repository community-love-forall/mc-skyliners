package dev.skyliners.rover;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class RoverDrivers {
    private static final int DRIVING = 10;
    private static final Map<UUID, Long> HEARD = new HashMap<>();

    private RoverDrivers() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RoverDrivers::onFall);
        NeoForge.EVENT_BUS.addListener(RoverDrivers::onTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> HEARD.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> HEARD.clear());
    }

    static void heard(ServerPlayer player) {
        if (player.onGround() || driving(player)) {
            HEARD.put(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    public static boolean driving(Player player) {
        Long heard = HEARD.get(player.getUUID());
        return heard != null && player.level().getGameTime() - heard <= DRIVING;
    }

    private static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && driving(player)) {
            event.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && driving(player)) {
            player.fallDistance = 0;
        }
    }
}
