package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.CabinAnnouncements;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

public enum Announcement {
    WELCOME(SkylinersRegistry.ANNOUNCEMENT_WELCOME, null, null),
    TAKEOFF(SkylinersRegistry.ANNOUNCEMENT_TAKEOFF, true, null),
    TURBULENCE(SkylinersRegistry.ANNOUNCEMENT_TURBULENCE, true, null),
    SNACKS(SkylinersRegistry.ANNOUNCEMENT_SNACKS, null, null),
    WINDOW(SkylinersRegistry.ANNOUNCEMENT_WINDOW, null, null),
    PLAYTIME(SkylinersRegistry.ANNOUNCEMENT_PLAYTIME, false, null),
    SLEEP(SkylinersRegistry.ANNOUNCEMENT_SLEEP, null, Brightness.NIGHT),
    LANDING(SkylinersRegistry.ANNOUNCEMENT_LANDING, true, null),
    ARRIVAL(SkylinersRegistry.ANNOUNCEMENT_ARRIVAL, false, null);

    public enum Standing {
        READY, ON_AIR, WAITING, HUSHED, RESTING
    }

    public final Holder<SoundEvent> sound;
    @Nullable
    public final Boolean seatbelts;
    @Nullable
    public final Brightness lights;

    Announcement(Holder<SoundEvent> sound, @Nullable Boolean seatbelts, @Nullable Brightness lights) {
        this.sound = sound;
        this.seatbelts = seatbelts;
        this.lights = lights;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
