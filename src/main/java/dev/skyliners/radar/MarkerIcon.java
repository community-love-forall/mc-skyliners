package dev.skyliners.radar;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum MarkerIcon {
    TOWER, AIRLINER, HOUSE, STAR, FLAG, HEART, GEM, TREE, ANCHOR, PICKAXE, AIRSHIP,
    ROCKET, FREIGHTER, FIGHTER, STATION, SATELLITE, PLANET, UFO, ASTEROID;

    public String texture() {
        return "marker/" + name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("marker.skyliners.icon." + name().toLowerCase(Locale.ROOT));
    }

    public static MarkerIcon of(int ordinal) {
        MarkerIcon[] icons = values();
        return ordinal >= 0 && ordinal < icons.length ? icons[ordinal] : icons[0];
    }

    public static MarkerIcon named(String saved, MarkerIcon fallback) {
        for (MarkerIcon icon : values()) {
            if (icon.name().equals(saved)) {
                return icon;
            }
        }
        return fallback;
    }
}
