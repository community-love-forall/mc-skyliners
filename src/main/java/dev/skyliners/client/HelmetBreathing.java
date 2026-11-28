package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.EdgeOfSpace;
import dev.skyliners.item.SpaceHelmetItem;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class HelmetBreathing {
    private static final float VOLUME = 0.3F;
    private static final float FADE = 0.01F;

    @Nullable
    private static Breath breath;

    private HelmetBreathing() {
    }

    private static final class Breath extends AbstractTickableSoundInstance {
        private float wanted;

        Breath() {
            super(SkylinersRegistry.SPACE_HELMET_BREATH.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = volume < wanted ? Math.min(wanted, volume + FADE) : Math.max(wanted, volume - FADE);
            if (wanted <= 0 && volume <= 0) {
                stop();
            }
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean breathing = player != null && SkylinersClientConfig.HELMET_BREATHING.get() && SpaceHelmetItem.worn(player) && inSpace(player);
        if (breath != null && (breath.isStopped() || !minecraft.getSoundManager().isActive(breath))) {
            breath = null;
        }
        if (breathing && breath == null) {
            breath = new Breath();
            minecraft.getSoundManager().play(breath);
        }
        if (breath != null) {
            breath.wanted = breathing ? VOLUME : 0;
        }
    }

    private static boolean inSpace(LocalPlayer player) {
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(player.level())) {
            if ((autopilot.craft() == Craft.ROCKET || autopilot.craft() == Craft.FREIGHTER) && SableClient.isAboard(player, autopilot)) {
                return EdgeOfSpace.reached(SableClient.toWorld(player.level(), Vec3.atCenterOf(autopilot.getBlockPos())).y);
            }
        }
        return false;
    }
}
