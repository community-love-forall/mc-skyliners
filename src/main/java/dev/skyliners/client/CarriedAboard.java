package dev.skyliners.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class CarriedAboard {
    private static boolean jumpsUnsettled;

    private CarriedAboard() {
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            SableClient.keepAboard(player);
        }
    }

    public static void onClientTick(ClientTickEvent.Pre event) {
        jumpsUnsettled = true;
    }

    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide || !jumpsUnsettled) {
            return;
        }
        jumpsUnsettled = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            SableClient.settleJumps(player);
        }
    }
}
