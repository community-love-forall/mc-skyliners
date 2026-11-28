package dev.skyliners.cabin;

import dev.skyliners.Aboard;
import dev.skyliners.FirstFlight;
import dev.skyliners.block.SeatbeltSwitchBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

public final class Seatbelts {
    private Seatbelts() {
    }

    public static boolean areOn(Entity entity) {
        for (SeatbeltSwitchBlockEntity seatbelts : SeatbeltSwitchBlockEntity.all(entity.level())) {
            if (seatbelts.isOn() && Aboard.isAboard(entity, seatbelts)) {
                return true;
            }
        }
        return false;
    }

    public static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityMounting() instanceof Player player && !player.level().isClientSide
            && player.isAlive() && player.isShiftKeyDown() && areOn(player)) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("message.skyliners.seatbelts.fastened"), true);
            if (player instanceof ServerPlayer buckled) {
                FirstFlight.BUCKLE_UP.award(buckled);
            }
        }
    }
}
