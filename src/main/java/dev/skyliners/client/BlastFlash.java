package dev.skyliners.client;

import java.lang.ref.WeakReference;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

public final class BlastFlash {
    private static final int FLASH_TICKS = 45;
    private static final int SECOND_FROM = 22;
    private static final int SECOND_TICKS = 30;
    private static final float SECOND_SHARE = 0.6F;
    private static final float FAINTEST = 0.5F;
    private static final float BRIGHTEST = 0.9F;

    private static long started;
    private static float strength;
    private static WeakReference<ClientLevel> shownIn = new WeakReference<>(null);

    private BlastFlash() {
    }

    public static void blast(float shake, float flash) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        shownIn = new WeakReference<>(level);
        started = DrawingClock.wholeTicks();
        strength = Mth.clamp(flash, 0, 1);
        CameraShake.blast(Mth.clamp(shake, 0, 1));
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != shownIn.get() || strength <= 0) {
            return;
        }
        float t = (float) (DrawingClock.ticks(deltaTracker.getGameTimeDeltaPartialTick(false)) - started);
        float whiteness = whiteness(t);
        if (whiteness > 0) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Math.round(whiteness * 255) << 24 | 0xFFFFFF);
        }
    }

    private static float whiteness(float t) {
        float peak = Mth.lerp(strength, FAINTEST, BRIGHTEST);
        float whiteness = 0;
        if (t >= 0 && t < FLASH_TICKS) {
            float fade = 1 - t / FLASH_TICKS;
            whiteness = peak * fade * Mth.sqrt(fade);
        }
        if (t >= SECOND_FROM && t < SECOND_FROM + SECOND_TICKS) {
            float pulse = Mth.sin((t - SECOND_FROM) / SECOND_TICKS * Mth.PI);
            whiteness = Math.max(whiteness, peak * SECOND_SHARE * pulse * pulse);
        }
        return whiteness;
    }
}
