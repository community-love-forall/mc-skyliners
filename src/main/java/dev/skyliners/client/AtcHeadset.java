package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyliners.Skyliners;
import dev.skyliners.client.PanelArt.Icon;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

public final class AtcHeadset {
    private static final String SOUND_PREFIX = "atc_";
    private static final Icon RADIO = Icon.of("autopilot/radio");
    private static final int MARGIN = 4;
    private static final int PADDING = 2;
    private static final float FADE_IN_MILLIS = 150;
    private static final float FADE_OUT_MILLIS = 400;
    private static final float PULSE_HZ = 1.5F;
    private static final float PULSE_LOW = 0.7F;
    private static final float CASING_OPACITY = 0.85F;

    @Nullable
    private static SoundInstance transmission;
    private static long startedAt;
    private static long endedAt = -1;

    private AtcHeadset() {
    }

    public static void heard(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound != null && sound.getLocation().getNamespace().equals(Skyliners.MOD_ID) && sound.getLocation().getPath().startsWith(SOUND_PREFIX)) {
            transmission = sound;
            startedAt = Util.getMillis();
            endedAt = -1;
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        transmission = null;
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        SoundInstance heard = transmission;
        if (heard == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        boolean talking = minecraft.getSoundManager().isActive(heard);
        if (!talking && endedAt < 0) {
            endedAt = now;
        }
        float shown = talking ? Math.min(1, (now - startedAt) / FADE_IN_MILLIS) : 1 - (now - endedAt) / FADE_OUT_MILLIS;
        if (shown <= 0) {
            transmission = null;
            return;
        }
        if (minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        int size = Icon.SIZE + 2 * PADDING;
        graphics.fill(MARGIN, MARGIN, MARGIN + size, MARGIN + size, faded(AutopilotScreenRenderer.BUTTON_EDGE, shown * CASING_OPACITY));
        graphics.fill(MARGIN + 1, MARGIN + 1, MARGIN + size - 1, MARGIN + size - 1, faded(AutopilotScreenRenderer.CASING, shown * CASING_OPACITY));
        float pulse = talking ? PULSE_LOW + (1 - PULSE_LOW) * (0.5F + 0.5F * Mth.sin(now / 1000F * Mth.TWO_PI * PULSE_HZ)) : 1;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(1F, 1F, 1F, shown * pulse);
        graphics.blit(RADIO.texture(), MARGIN + PADDING, MARGIN + PADDING, 0, 0, Icon.SIZE, Icon.SIZE, Icon.SIZE, Icon.SIZE);
        graphics.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    private static int faded(int colour, float share) {
        return Math.round((colour >>> 24) * Mth.clamp(share, 0, 1)) << 24 | colour & 0xFFFFFF;
    }
}
