package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.Craft;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.stream.Stream;

public interface CameraSpot {
    String name();

    Craft craft();

    int colour();

    double across();

    double up();

    double back();

    double yaw();

    double pitch();

    double fov();

    default double orbitRadius() {
        return 0;
    }

    default double orbitRise() {
        return 0;
    }

    default double orbitSeconds() {
        return 0;
    }

    default String label() {
        return "screen.skyliners.passenger_screen.camera." + name().toLowerCase(Locale.ROOT);
    }

    default List<CameraSpot> alongside() {
        return of(craft());
    }

    static List<CameraSpot> of(Craft craft) {
        return switch (craft) {
            case AIRLINER -> List.of(OutsideCamera.values());
            case ZEPPELIN -> List.of(ZeppelinCamera.values());
            case ROCKET -> List.of(RocketCamera.values());
            case FREIGHTER -> List.of(FreighterCamera.values());
        };
    }

    static List<double[][]> sideView(Craft craft) {
        return switch (craft) {
            case AIRLINER -> OutsideCamera.SIDE_VIEW;
            case ZEPPELIN -> ZeppelinCamera.SIDE_VIEW;
            case ROCKET -> RocketCamera.SIDE_VIEW;
            case FREIGHTER -> List.of();
        };
    }

    static CameraSpot named(String name, CameraSpot fallback) {
        return Stream.of(Craft.values()).flatMap(craft -> of(craft).stream()).filter(camera -> camera.name().equals(name)).findFirst()
            .orElse(fallback);
    }

    static OptionalInt feetUnderHead(Craft craft) {
        return craft == Craft.FREIGHTER ? OptionalInt.of(FreighterLayout.headOverFeet()) : OptionalInt.empty();
    }

    static double scale(Craft craft, ZeppelinSize size) {
        return switch (craft) {
            case ZEPPELIN -> size.scale();
            case FREIGHTER -> FreighterLayout.SCALE;
            case AIRLINER, ROCKET -> SkylinersConfig.SCALE.get();
        };
    }
}
