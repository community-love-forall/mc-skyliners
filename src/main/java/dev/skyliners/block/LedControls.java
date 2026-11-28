package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

public final class LedControls {
    public sealed interface Control permits Swatch, Glow, Mode, Story, WholeRocket, Windows {
    }

    public record Swatch(LedColour colour) implements Control {
    }

    public record Glow(int brightness) implements Control {
    }

    public record Mode(LedMode mode) implements Control {
    }

    public record Story(int story) implements Control {
    }

    public record WholeRocket() implements Control {
    }

    public record Windows(int dim) implements Control {
    }

    private static final int SWATCHES = LedColour.values().length;
    private static final int GLOWS = LedStripBlock.BRIGHTEST + 1;
    private static final int MODES = LedMode.values().length;
    private static final int CONTROLS = SWATCHES + GLOWS + MODES;
    public static final int WHOLE_ROCKET_TILE = CONTROLS;
    private static final int WINDOW_STEPS = OvalWindowPieceBlock.DARKEST + 1;
    public static final double INSET = 0.015;

    public enum Face {
        PANEL(1, new TouchPanel.Tile(0.07, 0.55, 0.93, 0.93), 5, new TouchPanel.Tile(0.07, 0.30, 0.93, 0.49),
            new TouchPanel.Tile(0.07, 0.06, 0.93, 0.25)),
        CONSOLE(2, new TouchPanel.Tile(0.05, 0.29, 1.95, 0.47), 10, new TouchPanel.Tile(0.05, 0.05, 0.64, 0.23),
            new TouchPanel.Tile(0.71, 0.05, 1.29, 0.23));

        private final double width;
        private final TouchPanel.Layout controls;

        Face(double width, TouchPanel.Tile swatches, int swatchColumns, TouchPanel.Tile glows, TouchPanel.Tile modes) {
            this.width = width;
            List<TouchPanel.Tile> tiles = new ArrayList<>(TouchPanel.Layout.grid(SWATCHES, swatchColumns, swatches.inset(-INSET), true).tiles());
            tiles.addAll(TouchPanel.Layout.row(GLOWS, glows.inset(-INSET)).tiles());
            tiles.addAll(TouchPanel.Layout.row(MODES, modes.inset(-INSET)).tiles());
            this.controls = new TouchPanel.Layout(tiles);
        }

        public double width() {
            return width;
        }

        public TouchPanel.Layout controls() {
            return controls;
        }
    }

    public static final TouchPanel.Tile PICTURE = new TouchPanel.Tile(0.05, 0.53, 1.63, 0.95);
    public static final TouchPanel.Tile WHOLE_ROCKET = new TouchPanel.Tile(1.69, 0.53, 1.95, 0.95);
    public static final TouchPanel.Tile WINDOWS = new TouchPanel.Tile(1.36, 0.05, 1.95, 0.23);
    public static final double STORIES_FROM = 0.12;
    public static final double STORIES_TO = 0.8;
    private static final int[] SWATCH_NOTES = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21};
    private static final float LOWEST_NOTE = 0.5F;
    private static final float CLICK_PITCH = 0.7F;
    private static final float CLICK_STEP = 0.2F;
    private static final float VOLUME = 0.5F;

    private LedControls() {
    }

    public static int swatch(LedColour colour) {
        return colour.ordinal();
    }

    public static int glow(int brightness) {
        return SWATCHES + brightness;
    }

    public static int mode(LedMode mode) {
        return SWATCHES + GLOWS + mode.ordinal();
    }

    public static int window(int dim) {
        return WHOLE_ROCKET_TILE + 1 + dim;
    }

    public static int story(int story) {
        return window(WINDOW_STEPS) + story;
    }

    @Nullable
    public static Control control(int tile) {
        if (tile < 0 || tile >= CONTROLS) {
            return null;
        }
        if (tile < SWATCHES) {
            return new Swatch(LedColour.values()[tile]);
        }
        return tile < SWATCHES + GLOWS ? new Glow(tile - SWATCHES) : new Mode(LedMode.values()[tile - SWATCHES - GLOWS]);
    }

    @Nullable
    public static Control onConsole(int tile) {
        if (tile == WHOLE_ROCKET_TILE) {
            return new WholeRocket();
        }
        if (tile >= story(0)) {
            return new Story(tile - story(0));
        }
        return tile > WHOLE_ROCKET_TILE ? new Windows(tile - window(0)) : control(tile);
    }

    public static TouchPanel.Layout console(int[] spans, int stories) {
        List<TouchPanel.Tile> tiles = new ArrayList<>(Face.CONSOLE.controls().tiles());
        tiles.add(WHOLE_ROCKET);
        tiles.addAll(TouchPanel.Layout.row(WINDOW_STEPS, WINDOWS.inset(-INSET)).tiles());
        for (int story = 0; story < stories; story++) {
            tiles.add(band(spans, story));
        }
        return new TouchPanel.Layout(tiles);
    }

    private static TouchPanel.Tile band(int[] spans, int story) {
        double first = spans[0];
        double span = Math.max(1, spans[spans.length - 1] - first);
        double from = STORIES_FROM + (STORIES_TO - STORIES_FROM) * (spans[2 * story] - first) / span;
        double to = STORIES_FROM + (STORIES_TO - STORIES_FROM) * (spans[2 * story + 1] - first) / span;
        return new TouchPanel.Tile(PICTURE.left() + PICTURE.width() * from, PICTURE.bottom(), PICTURE.left() + PICTURE.width() * to,
            PICTURE.top());
    }

    static void sound(Level level, BlockPos pos, Control control) {
        switch (control) {
            case Swatch swatch -> level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, VOLUME,
                LOWEST_NOTE * (float) Math.pow(2, SWATCH_NOTES[swatch.colour().ordinal()] / 12.0));
            case Glow glow -> level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, VOLUME,
                CLICK_PITCH + CLICK_STEP * glow.brightness());
            case Mode mode -> level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, VOLUME,
                1 + CLICK_STEP * mode.mode().ordinal());
            case Story story -> level.playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, VOLUME, 1);
            case WholeRocket whole -> level.playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, VOLUME, 1.5F);
            case Windows windows -> OvalWindowPieceBlock.chime(level, pos, windows.dim());
        }
    }

    static LedSetting changed(LedSetting setting, Control control) {
        return switch (control) {
            case Swatch swatch -> setting.withColour(swatch.colour());
            case Glow glow -> setting.withBrightness(glow.brightness());
            case Mode mode -> setting.withMode(mode.mode());
            case Story story -> setting;
            case WholeRocket whole -> setting;
            case Windows windows -> setting;
        };
    }
}
