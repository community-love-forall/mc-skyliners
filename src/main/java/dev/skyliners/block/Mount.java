package dev.skyliners.block;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum Mount implements StringRepresentable {
    CEILING,
    WALL,
    FLOOR;

    public static EnumProperty<Mount> property(Mount... mounts) {
        return EnumProperty.create("mount", Mount.class, mounts);
    }

    public static Mount against(Direction toward) {
        return switch (toward) {
            case UP -> CEILING;
            case DOWN -> FLOOR;
            default -> WALL;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
