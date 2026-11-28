package dev.skyliners.parachute;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SafetyCanopy {
    private static final double OPENS_AFTER = 4;
    private static final long ABOARD_A_MOMENT_AGO = 5 * 20;

    private static final Map<UUID, Long> LAST_ABOARD = new HashMap<>();
    private static final Set<UUID> SERVER_OPEN = new HashSet<>();
    private static final Set<UUID> CLIENT_OPEN = new HashSet<>();

    private SafetyCanopy() {
    }

    public static void aboard(List<ServerPlayer> players, long now) {
        for (ServerPlayer player : players) {
            LAST_ABOARD.put(player.getUUID(), now);
        }
    }

    public static void thrown(ServerPlayer player) {
        LAST_ABOARD.put(player.getUUID(), player.level().getGameTime());
    }

    public static boolean isOpen(Player player) {
        return (player.level().isClientSide ? CLIENT_OPEN : SERVER_OPEN).contains(player.getUUID());
    }

    static void tick(Player player) {
        boolean server = player instanceof ServerPlayer;
        if (!isOpen(player)) {
            if (server && falling((ServerPlayer) player)) {
                open((ServerPlayer) player);
            }
            return;
        }
        if (Parachute.landed(player)) {
            if (server) {
                tell((ServerPlayer) player, false);
            }
            return;
        }
        Parachute.glide(player);
    }

    private static boolean falling(ServerPlayer player) {
        Long seen = LAST_ABOARD.get(player.getUUID());
        if (seen == null || player.level().getGameTime() - seen > ABOARD_A_MOMENT_AGO || !SkylinersConfig.SAFETY_CANOPY.get()) {
            return false;
        }
        return player.fallDistance > OPENS_AFTER && !player.isCreative() && !player.isSpectator() && !Parachute.landed(player);
    }

    private static void open(ServerPlayer player) {
        tell(player, true);
        player.level().playSound(null, player.blockPosition(), SkylinersRegistry.CANOPY_OPEN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void tell(ServerPlayer player, boolean open) {
        if (open) {
            SERVER_OPEN.add(player.getUUID());
        } else {
            SERVER_OPEN.remove(player.getUUID());
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SafetyCanopyPayload(player.getUUID(), open));
    }

    public static void told(SafetyCanopyPayload payload) {
        if (payload.open()) {
            CLIENT_OPEN.add(payload.player());
        } else {
            CLIENT_OPEN.remove(payload.player());
        }
    }

    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_ABOARD.remove(event.getEntity().getUUID());
        SERVER_OPEN.remove(event.getEntity().getUUID());
    }

    public static void forget() {
        CLIENT_OPEN.clear();
    }
}
