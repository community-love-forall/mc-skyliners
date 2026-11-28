package dev.skyliners.block;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum Brightness implements StringRepresentable {
    BRIGHT, DIM, NIGHT;

    public static final EnumProperty<Brightness> PROPERTY = EnumProperty.create("brightness", Brightness.class);
    public static final BooleanProperty ALARM = BooleanProperty.create("alarm");
    private static final int NIGHT_GLOW = 2;

    public int light(int full) {
        return switch (this) {
            case BRIGHT -> full;
            case DIM -> full / 2;
            case NIGHT -> Math.min(full, NIGHT_GLOW);
        };
    }

    public static int light(BlockState state, int full) {
        return alarm(state) ? full : state.getValue(PROPERTY).light(full);
    }

    public static boolean alarm(BlockState state) {
        return state.hasProperty(ALARM) && state.getValue(ALARM);
    }

    public Brightness next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
