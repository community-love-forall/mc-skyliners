package dev.skyliners.fixtures;

import net.minecraft.client.Minecraft;

public final class CommonReachesClient {
    private CommonReachesClient() {
    }

    public static boolean paused(Minecraft minecraft) {
        return minecraft.isPaused();
    }
}
