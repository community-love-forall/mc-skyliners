package dev.skyliners.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

public final class Earshot {
    private Earshot() {
    }

    public static void heard(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || minecraft.level == null || !playsOnce(sound) || sound.resolve(minecraft.getSoundManager()) == null) {
            return;
        }
        double reach = Math.max(sound.getVolume(), 1F) * sound.getSound().getAttenuationDistance();
        Vec3 at = SableClient.toWorld(minecraft.level, new Vec3(sound.getX(), sound.getY(), sound.getZ()));
        if (at.distanceToSqr(minecraft.gameRenderer.getMainCamera().getPosition()) > reach * reach) {
            event.setSound(null);
        }
    }

    private static boolean playsOnce(SoundInstance sound) {
        return !sound.isRelative() && !sound.isLooping() && sound.getAttenuation() == SoundInstance.Attenuation.LINEAR;
    }
}
