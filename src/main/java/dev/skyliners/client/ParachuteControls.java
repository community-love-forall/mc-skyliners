package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.parachute.OpenParachute;
import dev.skyliners.parachute.Parachute;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ParachuteControls {
    private static boolean wasJumping;

    private ParachuteControls() {
    }

    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean jumping = player != null && Minecraft.getInstance().options.keyJump.isDown();
        if (jumping && !wasJumping && Parachute.canOpen(player)) {
            PacketDistributor.sendToServer(OpenParachute.INSTANCE);
            Parachute.worn(player).set(SkylinersRegistry.PARACHUTE_OPEN.get(), true);
        }
        wasJumping = jumping;
    }
}
