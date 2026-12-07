package dev.skyliners.client;

import dev.skyliners.cabin.DecompressionPush;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class DecompressionPull {
    @Nullable
    private static Vec3 newest;

    private DecompressionPull() {
    }

    public static void told(DecompressionPush push) {
        newest = new Vec3(push.x(), push.y(), push.z());
    }

    public static void tick(ClientTickEvent.Pre event) {
        Vec3 push = newest;
        newest = null;
        LocalPlayer player = Minecraft.getInstance().player;
        if (push != null && player != null && player.isAlive() && !player.isSpectator()) {
            player.push(push);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        newest = null;
    }
}
