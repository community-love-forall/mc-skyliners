package dev.skyliners.console;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

public enum ConsoleKind implements StringRepresentable {
    READOUTS(5),
    SCANNER(3),
    ENGINES(4),
    SWITCHES(5),
    BOOST(1),
    JUMP(1),
    CLIMB(1),
    SLAM(1),
    SPIN(1);

    private final int controls;

    ConsoleKind(int controls) {
        this.controls = controls;
    }

    public int controls() {
        return controls;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
