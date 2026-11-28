package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.HyperspaceSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class HyperspaceSounds {
    private static final double SOUND_SPEED = 17.15;
    private static final double FAR_FROM = 160;
    private static final float VOLUME = 1.0F;

    private HyperspaceSounds() {
    }

    public static void heard(HyperspaceSound sound) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 at = sound.at();
        double off = minecraft.gameRenderer.getMainCamera().getPosition().distanceTo(at);
        int late = (int) Math.round(off / SOUND_SPEED) + (sound.part().bang() ? HyperspaceWakes.SHOWN_LATER : 0);
        SimpleSoundInstance heard = new SimpleSoundInstance(of(sound.part(), off > FAR_FROM), SoundSource.BLOCKS, VOLUME, 1.0F, level.getRandom(),
            at.x, at.y, at.z);
        minecraft.getSoundManager().playDelayed(heard, late);
    }

    private static SoundEvent of(HyperspaceSound.Part part, boolean far) {
        return switch (part) {
            case CHARGE -> SkylinersRegistry.FREIGHTER_HYPERSPACE_CHARGE.get();
            case WHUMP -> far ? SkylinersRegistry.FREIGHTER_HYPERSPACE_OUT_FAR.get() : SkylinersRegistry.FREIGHTER_HYPERSPACE_OUT.get();
            case RUSH -> SkylinersRegistry.FREIGHTER_HYPERSPACE_RUSH.get();
            case THUNDER -> far ? SkylinersRegistry.FREIGHTER_HYPERSPACE_IN_FAR.get() : SkylinersRegistry.FREIGHTER_HYPERSPACE_IN.get();
        };
    }
}
