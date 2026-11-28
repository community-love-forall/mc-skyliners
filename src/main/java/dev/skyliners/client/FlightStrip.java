package dev.skyliners.client;

import dev.skyliners.radar.Contact;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

record FlightStrip(Contact contact, Component callsign, double distance, Phase phase) {
    private static final double OWN_STATION = 32;
    private static final float LEVEL = 0.5F;
    private static final float STILL = 1;
    private static final float TAXI = 15;
    private static final double TOWARD = 45;
    private static final double APPROACH = 1000;
    private static final int FIRST_NUMBER = 100;
    private static final int NUMBERS = 900;
    private static final String KEY = "screen.skyliners.flight_strips.";

    enum Phase {
        PARKED(0xFF8A93A0), TAXI(0xFFF2CF30), CLIMB(0xFF46E070), CRUISE(0xFFF2F2F2), DESCEND(0xFF46C8F0), INBOUND(0xFFE040E0),
        FIX(0xFF5A6370);

        private final int colour;

        Phase(int colour) {
            this.colour = colour;
        }

        int colour() {
            return colour;
        }

        Component title() {
            return Component.translatable(KEY + "phase." + name().toLowerCase(Locale.ROOT));
        }
    }

    static List<FlightStrip> around(Level level, Vec3 tower, double reach) {
        List<FlightStrip> strips = new ArrayList<>();
        for (Contact contact : RadarPicture.in(level)) {
            double distance = Math.hypot(contact.x() - tower.x, contact.z() - tower.z);
            boolean own = !contact.airborne() && distance < OWN_STATION;
            if (distance <= reach && !own) {
                strips.add(new FlightStrip(contact, callsign(contact), distance, phase(contact, tower, distance)));
            }
        }
        strips.sort(Comparator.comparing((FlightStrip strip) -> !strip.contact().airborne()).thenComparingDouble(FlightStrip::distance));
        return strips;
    }

    private static Component callsign(Contact contact) {
        long mixed = contact.block().asLong() * 0x9E3779B97F4A7C15L;
        int number = FIRST_NUMBER + Math.floorMod(Long.hashCode(mixed ^ mixed >>> 29), NUMBERS);
        Component prefix = Component.translatable(KEY + "callsign." + contact.icon().name().toLowerCase(Locale.ROOT));
        return Component.translatable(KEY + "callsign", prefix, number);
    }

    private static Phase phase(Contact contact, Vec3 tower, double distance) {
        if (!contact.airborne()) {
            return Phase.FIX;
        }
        float climb = RadarPicture.climb(contact);
        boolean toward = toward(contact, tower);
        if (climb > LEVEL) {
            return Phase.CLIMB;
        }
        if (climb < -LEVEL) {
            return toward ? Phase.INBOUND : Phase.DESCEND;
        }
        if (contact.speed() < STILL) {
            return Phase.PARKED;
        }
        if (contact.speed() < TAXI) {
            return Phase.TAXI;
        }
        return toward && distance < APPROACH ? Phase.INBOUND : Phase.CRUISE;
    }

    private static boolean toward(Contact contact, Vec3 tower) {
        if (Float.isNaN(contact.heading())) {
            return false;
        }
        double bearing = Math.toDegrees(Math.atan2(tower.x - contact.x(), contact.z() - tower.z));
        double off = Math.abs(Math.floorMod(Math.round(contact.heading() - bearing) + 180, 360L) - 180);
        return off < TOWARD;
    }
}
