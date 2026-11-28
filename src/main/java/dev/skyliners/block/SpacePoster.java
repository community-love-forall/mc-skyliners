package dev.skyliners.block;

import java.util.Arrays;
import net.minecraft.util.StringRepresentable;

public enum SpacePoster implements StringRepresentable {
    BLACK_HOLE("black_hole", 4, 3),
    SOLAR_SYSTEM("solar_system", 5, 2),
    QUASAR("quasar", 3, 4),
    EARTHRISE("earthrise", 4, 3),
    AIRLINER("airliner", 5, 3),
    ZEPPELIN("zeppelin", 5, 3),
    ROCKET("rocket", 5, 3),
    FREIGHTER("freighter", 5, 3);

    private final String name;
    private final int columns;
    private final int rows;

    SpacePoster(String name, int columns, int rows) {
        this.name = name;
        this.columns = columns;
        this.rows = rows;
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public int rowsUnderMiddle() {
        return rows - 1 - rows / 2;
    }

    static int mostColumns() {
        return Arrays.stream(values()).mapToInt(SpacePoster::columns).max().orElse(1);
    }

    static int mostRows() {
        return Arrays.stream(values()).mapToInt(SpacePoster::rows).max().orElse(1);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
