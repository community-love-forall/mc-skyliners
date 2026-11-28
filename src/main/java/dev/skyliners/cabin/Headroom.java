package dev.skyliners.cabin;

import dev.skyliners.compat.SableFlight;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class Headroom {
    private Headroom() {
    }

    public static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Pose pose = player.getPose();
        if (pose != Pose.STANDING && pose != Pose.CROUCHING && pose != Pose.SWIMMING || player.level().isClientSide && !player.isLocalPlayer()) {
            return;
        }
        if (player.isSpectator() || player.isPassenger() || player.isSwimming() || player.isFallFlying() || player.isSleeping()
            || player.isAutoSpinAttack()) {
            return;
        }
        Pose wanted = player.isShiftKeyDown() && !player.getAbilities().flying ? Pose.CROUCHING : Pose.STANDING;
        if (pose == wanted) {
            return;
        }
        if (fits(player, wanted)) {
            player.setPose(wanted);
        } else if (pose == Pose.SWIMMING && fits(player, Pose.CROUCHING)) {
            player.setPose(Pose.CROUCHING);
        }
    }

    private static boolean fits(Player player, Pose pose) {
        AABB room = player.getDimensions(pose).makeBoundingBox(player.position()).deflate(1.0E-7);
        return player.level().noCollision(player, room) && SableFlight.fitsAboard(player, room);
    }
}
