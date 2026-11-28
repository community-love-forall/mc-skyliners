package dev.skyliners.client;

import dev.skyliners.turret.GunnerTrigger;
import dev.skyliners.turret.LaserCannonBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GunnerControls {
    private static final int SAID_AGAIN = 5;

    private static boolean held;
    private static boolean rocketsHeld;
    private static boolean tapped;
    private static int sinceSaid;

    private GunnerControls() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        LaserCannonBlockEntity cannon = player == null || minecraft.screen != null ? null : cannon(player);
        boolean now = cannon != null && minecraft.options.keyAttack.isDown();
        boolean rockets = cannon != null && cannon.pods() && (minecraft.options.keyUse.isDown() || tapped);
        tapped = false;
        sinceSaid++;
        if (now != held || rockets != rocketsHeld || (now || rockets) && sinceSaid >= SAID_AGAIN) {
            held = now;
            rocketsHeld = rockets;
            sinceSaid = 0;
            PacketDistributor.sendToServer(new GunnerTrigger(now, rockets));
        }
    }

    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        LaserCannonBlockEntity cannon = player == null ? null : cannon(player);
        if (cannon == null) {
            return;
        }
        boolean onSomething = minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS;
        boolean rockets = event.isUseItem() && cannon.pods();
        if (!event.isUseItem() || onSomething || rockets) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
        tapped |= rockets;
    }

    @Nullable
    static LaserCannonBlockEntity cannon(LocalPlayer player) {
        if (!player.isPassenger()) {
            return null;
        }
        for (LaserCannonBlockEntity cannon : LaserCannonBlockEntity.loaded(player.level())) {
            Vec3 eye = SableClient.toPlot(player.level(), cannon.getBlockPos(), player.getEyePosition(), false);
            if (Vec3.atCenterOf(cannon.getBlockPos()).distanceTo(eye) <= LaserCannonBlockEntity.GUNNER_REACH) {
                return cannon;
            }
        }
        return null;
    }
}
