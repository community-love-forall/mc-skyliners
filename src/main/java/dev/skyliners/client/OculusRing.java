package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.RocketFlight;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

public final class OculusRing {
    private static final int FACES = 60;
    private static final int LAMPS = FACES / 2;
    private static final float[] COS = new float[FACES + 1];
    private static final float[] SIN = new float[FACES + 1];
    private static final float INSET = 0.05F;
    private static final float NARROWEST = 1;
    private static final float RISE = 0.1F;
    private static final float UNDER = 0.004F;
    private static final float LIP = 0.12F;
    private static final float FLANGE = 1.0F;
    private static final float BAND_LIGHT = 0.85F;
    private static final float UNDER_LIGHT = 0.7F;
    private static final float OVER_LIGHT = 0.95F;
    private static final float WINDOW_HEIGHT = 0.22F;
    private static final float WINDOW_SHARE = 0.5F;
    private static final float WINDOW_OFF = 0.003F;
    private static final float LIGHT_OFF = 0.006F;
    private static final float[] CYAN = {0.15F, 0.55F, 0.6F};
    private static final float[] RED = {1.0F, 0.12F, 0.08F};
    private static final float[] GREEN = {0.15F, 1.0F, 0.3F};
    private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
    private static final float[] BLUE = {0.25F, 0.5F, 1.0F};
    private static final float[] AMBER = {1.0F, 0.62F, 0.1F};
    private static final float IDLE = 0.4F;
    private static final float WAITING_BREATH = 60;
    private static final float SPACE_BREATH = 80;
    private static final float CHASE = 30;
    private static final float PULSE = 20;
    private static final float DIMMEST = 0.25F;
    private static final float TAIL = 0.35F;
    private static final float CHASE_FLOOR = 0.12F;
    private static final int COUNT_FROM = SkylinersRegistry.LAUNCH_COUNT.size();
    private static final int COUNT_HEARD_FOR = 30;
    private static int heardLeft = -1;
    private static long heardAt;

    static {
        for (int k = 0; k <= FACES; k++) {
            COS[k] = Mth.cos(Mth.TWO_PI * k / FACES);
            SIN[k] = Mth.sin(Mth.TWO_PI * k / FACES);
        }
    }

    private OculusRing() {
    }

    public static void heard(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (sound == null || level == null) {
            return;
        }
        for (int left = 1; left <= COUNT_FROM; left++) {
            if (SkylinersRegistry.LAUNCH_COUNT.get(left - 1).getId().equals(sound.getLocation())) {
                heardLeft = left;
                heardAt = level.getGameTime();
                return;
            }
        }
    }

    static boolean fits(OrreryDome dome) {
        return dome.oculus() >= NARROWEST;
    }

    static void draw(OrreryDome dome, OrreryBrush sheet) {
        float radius = dome.oculus() - INSET;
        float foot = dome.floor() - UNDER;
        float top = dome.floor() + 1 + RISE;
        for (int face = 0; face < FACES; face++) {
            band(sheet, face, radius, foot, foot + LIP, OrrerySheet.BRASS);
            band(sheet, face, radius, foot + LIP, top - LIP, OrrerySheet.GUNMETAL);
            band(sheet, face, radius, top - LIP, top, OrrerySheet.BRASS);
            flange(sheet, face, radius, foot, OrrerySheet.GUNMETAL, UNDER_LIGHT);
            flange(sheet, face, radius, top, OrrerySheet.BRASS, OVER_LIGHT);
        }
        float middle = (foot + top) / 2;
        for (int lamp = 0; lamp < LAMPS; lamp++) {
            window(sheet, 2 * lamp, radius, middle, WINDOW_OFF, OrrerySheet.LAMP_WINDOW, 1, 1, 1);
        }
    }

    private static void band(OrreryBrush sheet, int face, float radius, float low, float high, OrreryBrush.Patch patch) {
        float x0 = OrreryDome.AXIS + COS[face] * radius;
        float z0 = OrreryDome.AXIS + SIN[face] * radius;
        float x1 = OrreryDome.AXIS + COS[face + 1] * radius;
        float z1 = OrreryDome.AXIS + SIN[face + 1] * radius;
        sheet.vertex(x0, low, z0, patch.u(0), patch.v(1), BAND_LIGHT, BAND_LIGHT, BAND_LIGHT);
        sheet.vertex(x1, low, z1, patch.u(1), patch.v(1), BAND_LIGHT, BAND_LIGHT, BAND_LIGHT);
        sheet.vertex(x1, high, z1, patch.u(1), patch.v(0), BAND_LIGHT, BAND_LIGHT, BAND_LIGHT);
        sheet.vertex(x0, high, z0, patch.u(0), patch.v(0), BAND_LIGHT, BAND_LIGHT, BAND_LIGHT);
    }

    private static void flange(OrreryBrush sheet, int face, float radius, float y, OrreryBrush.Patch patch, float light) {
        float out = radius + FLANGE;
        sheet.vertex(OrreryDome.AXIS + COS[face] * radius, y, OrreryDome.AXIS + SIN[face] * radius, patch.u(0), patch.v(0), light, light, light);
        sheet.vertex(OrreryDome.AXIS + COS[face + 1] * radius, y, OrreryDome.AXIS + SIN[face + 1] * radius, patch.u(1), patch.v(0), light, light, light);
        sheet.vertex(OrreryDome.AXIS + COS[face + 1] * out, y, OrreryDome.AXIS + SIN[face + 1] * out, patch.u(1), patch.v(1), light, light, light);
        sheet.vertex(OrreryDome.AXIS + COS[face] * out, y, OrreryDome.AXIS + SIN[face] * out, patch.u(0), patch.v(1), light, light, light);
    }

    private static void window(OrreryBrush brush, int face, float radius, float middle, float off, OrreryBrush.Patch patch, float r, float g,
                               float b) {
        float along = Mth.TWO_PI * (face + 0.5F) / FACES;
        float inX = -Mth.cos(along) * off;
        float inZ = -Mth.sin(along) * off;
        float from = (1 - WINDOW_SHARE) / 2;
        float to = 1 - from;
        float x0 = OrreryDome.AXIS + Mth.lerp(from, COS[face], COS[face + 1]) * radius + inX;
        float z0 = OrreryDome.AXIS + Mth.lerp(from, SIN[face], SIN[face + 1]) * radius + inZ;
        float x1 = OrreryDome.AXIS + Mth.lerp(to, COS[face], COS[face + 1]) * radius + inX;
        float z1 = OrreryDome.AXIS + Mth.lerp(to, SIN[face], SIN[face + 1]) * radius + inZ;
        float low = middle - WINDOW_HEIGHT / 2;
        float high = middle + WINDOW_HEIGHT / 2;
        brush.vertex(x0, low, z0, patch.u(0), patch.v(1), r, g, b);
        brush.vertex(x1, low, z1, patch.u(1), patch.v(1), r, g, b);
        brush.vertex(x1, high, z1, patch.u(1), patch.v(0), r, g, b);
        brush.vertex(x0, high, z0, patch.u(0), patch.v(0), r, g, b);
    }

    static void lamps(OrreryDome dome, OrreryBrush glow, @Nullable AutopilotBlockEntity autopilot, OrreryClock clock) {
        float radius = dome.oculus() - INSET;
        float middle = dome.floor() + (1 + RISE - UNDER) / 2;
        float[] colour = new float[3];
        for (int lamp = 0; lamp < LAMPS; lamp++) {
            lit(autopilot, lamp, clock, colour);
            window(glow, 2 * lamp, radius, middle, LIGHT_OFF, OrreryGlow.LAMP, colour[0], colour[1], colour[2]);
        }
    }

    private static void lit(@Nullable AutopilotBlockEntity autopilot, int lamp, OrreryClock clock, float[] colour) {
        AutopilotBlockEntity.Phase phase = autopilot == null ? AutopilotBlockEntity.Phase.OFF : autopilot.phase();
        switch (phase) {
            case OFF -> shade(colour, CYAN, IDLE);
            case TAKEOFF -> {
                if (RocketFlight.thrustOf(autopilot) > 0) {
                    shade(colour, WHITE, chased(lamp, clock));
                } else {
                    counting(lamp, clock, colour);
                }
            }
            case CLIMB -> shade(colour, WHITE, chased(lamp, clock));
            case CRUISE -> shade(colour, BLUE, breathing(clock, SPACE_BREATH));
            case DESCENT, LAND, ROLLOUT -> shade(colour, AMBER, breathing(clock, PULSE));
        }
    }

    private static void counting(int lamp, OrreryClock clock, float[] colour) {
        float since = clock.since(heardAt);
        if (heardLeft < 0 || since < 0 || since > COUNT_HEARD_FOR) {
            shade(colour, RED, breathing(clock, WAITING_BREATH));
            return;
        }
        float counted = COUNT_FROM - heardLeft + since / SharedConstants.TICKS_PER_SECOND;
        float tenth = (float) lamp * COUNT_FROM / LAMPS;
        float green = Mth.clamp(counted - tenth, 0, 1);
        for (int i = 0; i < 3; i++) {
            colour[i] = Mth.lerp(green, RED[i], GREEN[i]);
        }
    }

    private static float chased(int lamp, OrreryClock clock) {
        float head = clock.turned(CHASE) / Mth.TWO_PI * LAMPS;
        float behind = Mth.positiveModulo(head - lamp, LAMPS) / LAMPS;
        float tail = Math.max(0, 1 - behind / TAIL);
        return CHASE_FLOOR + (1 - CHASE_FLOOR) * tail * tail;
    }

    private static float breathing(OrreryClock clock, float period) {
        return Mth.lerp(0.5F + 0.5F * Mth.sin(clock.turned(period)), DIMMEST, 1);
    }

    private static void shade(float[] colour, float[] of, float brightness) {
        for (int i = 0; i < 3; i++) {
            colour[i] = of[i] * brightness;
        }
    }
}
