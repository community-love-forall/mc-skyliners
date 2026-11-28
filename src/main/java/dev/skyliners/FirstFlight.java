package dev.skyliners;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public enum FirstFlight {
    BUCKLE_UP,
    CLEARED_FOR_TAKEOFF,
    BUTTER_LANDING,
    SWISH,
    PERFECT_JUMP,
    SPECIAL_DELIVERY,
    FREQUENT_FLYER,
    AIR_MAIL,
    DUTY_FREE,
    CANNONBALL,
    LOST_AND_FOUND,
    BLUE_ICE,
    DUCK_HUNT,
    BARISTA,
    ON_THE_NUMBERS,
    EDGE_OF_SPACE;

    public void award(ServerPlayer player) {
        award(player, "done");
    }

    public boolean award(ServerPlayer player, String criterion) {
        AdvancementHolder advancement = advancement(player);
        return advancement != null && player.getAdvancements().award(advancement, criterion);
    }

    public int progress(ServerPlayer player) {
        AdvancementHolder advancement = advancement(player);
        int done = 0;
        if (advancement != null) {
            for (String ignored : player.getAdvancements().getOrStartProgress(advancement).getCompletedCriteria()) {
                done++;
            }
        }
        return done;
    }

    @Nullable
    private AdvancementHolder advancement(ServerPlayer player) {
        return player.server.getAdvancements().get(id());
    }

    public ResourceLocation id() {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "first_flight/" + name().toLowerCase(Locale.ROOT));
    }
}
