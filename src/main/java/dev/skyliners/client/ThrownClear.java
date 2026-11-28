package dev.skyliners.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class ThrownClear {
    private static final int STOPPING_TICKS = 20;

    private static int ticksLeft;

    private ThrownClear() {
    }

    public static void thrown() {
        ticksLeft = STOPPING_TICKS;
    }

    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (ticksLeft <= 0 || player == null) {
            return;
        }
        ticksLeft--;
        SableClient.letGo(player);
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ticksLeft = 0;
    }
}
