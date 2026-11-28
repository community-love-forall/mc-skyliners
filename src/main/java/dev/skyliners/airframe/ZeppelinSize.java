package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import java.util.Set;

public enum ZeppelinSize {
    HALF(1, new ZeppelinShape.CellFill(1, 13.5, 7.5, 0.55), new EngineCarShape(2.4, 7, 3, 6, 4.5F, 1 / 3.0)),
    FULL(2, ZeppelinShape.CELLS_FILL, new EngineCarShape(3.2, 9, 4, 8, 6, 1));

    private static final Set<String> LEGACY_SMALL = Set.of("THIRD", "TWO_THIRDS");
    private final double scale;
    private final ZeppelinShape.CellFill cells;
    private final EngineCarShape engineCars;

    ZeppelinSize(double scale, ZeppelinShape.CellFill cells, EngineCarShape engineCars) {
        this.scale = scale;
        this.cells = cells;
        this.engineCars = engineCars;
    }

    public record EngineCarShape(double radius, int halfLength, double nose, double standoff, float propellerReach, double thrust) {
    }

    public static boolean fullAllowed() {
        return SkylinersConfig.SPEC.isLoaded() && SkylinersConfig.ZEPPELIN_FULL_SIZE.get();
    }

    public static ZeppelinSize buildable(ZeppelinSize wanted) {
        return wanted == FULL && !fullAllowed() ? HALF : wanted;
    }

    ZeppelinShape.CellFill cells() {
        return cells;
    }

    public EngineCarShape engineCars() {
        return engineCars;
    }

    public double scale() {
        return scale;
    }

    public double length() {
        return ZeppelinShape.LENGTH * scale;
    }

    public int axis() {
        int carBack = (int) Math.round(ZeppelinShape.CAR_FRONT * scale) + ZeppelinLayout.CAR_ROWS;
        double clear = ZeppelinLayout.CAR_ROOF + 1 + ZeppelinShape.radius(carBack / scale) * scale;
        return Math.max((int) Math.round(ZeppelinShape.AXIS_HEIGHT * scale), (int) Math.ceil(clear));
    }

    public double radiusAt(double along) {
        return ZeppelinShape.radius(along / scale) * scale;
    }

    public double ringAt(int ring) {
        return ZeppelinShape.ringAt(ring) * scale;
    }

    public static int rings() {
        return ZeppelinShape.CELLS + 1;
    }

    public static ZeppelinSize named(String name) {
        for (ZeppelinSize size : values()) {
            if (size.name().equals(name)) {
                return size;
            }
        }
        return LEGACY_SMALL.contains(name) ? HALF : FULL;
    }
}
