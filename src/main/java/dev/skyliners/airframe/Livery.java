package dev.skyliners.airframe;

import dev.skyliners.autopilot.Craft;
import it.unimi.dsi.fastutil.HashCommon;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public enum Livery {
    SILVER(0xD5D5D5, 0xD5D5D5),
    CREAM(0xF0E2C0, 0xD9C9A0),
    NAVY(0x8A939C, 0x6D7680),
    AIRLINE(0xF7F8FA, 0x2F5BC0) {
        @Override
        public int colour(Spot spot, boolean fabric) {
            return fabric || spot.alongFlank(CHEATLINE_FROM, CHEATLINE_TO) && spot.round() >= CHEATLINE_TOP && spot.round() <= CHEATLINE_BOTTOM
                ? fabric() : hull();
        }

        @Override
        public int rocketColour(RocketSpot spot, boolean fin) {
            double fromDiagonal = Math.abs(Math.floorMod(Math.round(spot.round()), (long) QUARTER_TURN) - QUARTER_TURN / 2);
            boolean onLine = fromDiagonal <= ROCKET_CHEATLINE_HALF && spot.height() <= RocketShape.NOSE_BASE / RocketShape.HEIGHT;
            return fin || onLine ? fabric() : hull();
        }
    },
    POLAR(0xCC3A2E, 0xF4F4F4),
    MIDNIGHT(0x26335E, 0x1C2548) {
        @Override
        public int colour(Spot spot, boolean fabric) {
            return !fabric && spot.round() <= STARS_DOWN_TO && star(spot.seed()) ? STAR : super.colour(spot, fabric);
        }

        @Override
        public int rocketColour(RocketSpot spot, boolean fin) {
            return !fin && !spot.window() && star(spot.seed()) ? STAR : super.rocketColour(spot, fin);
        }
    },
    FESTIVE(0xC9D3DC, 0x1F7A3A) {
        @Override
        public int colour(Spot spot, boolean fabric) {
            if (fabric) {
                return fabric();
            }
            if (spot.round() <= SNOW_DOWN_TO) {
                return SNOW;
            }
            double fromRing = spot.fromRing();
            if (fromRing <= BAND_HALF) {
                return fromRing > BAND_HALF - BAND_EDGE ? SNOW : BAND;
            }
            return hull();
        }

        @Override
        public String[] cellColours() {
            return FESTIVE_CELLS;
        }
    },
    CHECKER(0xCC2A24, 0xF4F4F4) {
        @Override
        public int rocketColour(RocketSpot spot, boolean fin) {
            long round = Math.round(spot.round() / CHECK_ROUND);
            return Math.floorMod(round + spot.band(), 2) == 0 ? hull() : fabric();
        }
    },
    ROLL(0xF4F4F4, 0x1A1A1A) {
        @Override
        public int rocketColour(RocketSpot spot, boolean fin) {
            boolean frontOrBack = Math.floorMod(Math.round(spot.round() / QUARTER_TURN), 2) == 0;
            boolean striped = spot.band() >= 0 && spot.band() % ROLL_EVERY == 0 && spot.band() < spot.stories();
            return fin || frontOrBack && striped ? fabric() : hull();
        }
    },
    RED_TRIM(0xD5D5D5, 0xCC2A24) {
        @Override
        public int rocketColour(RocketSpot spot, boolean fin) {
            return fin || spot.nose() ? fabric() : hull();
        }
    };

    public static final int SWATCH_ROWS = 2;
    public static final int SWATCH_COLUMNS = 3;
    private static final Livery[][] ZEPPELIN_SWATCHES = {{SILVER, CREAM, NAVY}, {AIRLINE, POLAR, MIDNIGHT}};
    private static final Livery[][] ROCKET_SWATCHES = {{CHECKER, ROLL, RED_TRIM}, {AIRLINE, POLAR, MIDNIGHT}};

    public static final int REPAINT_TICKS = 60 * 20;
    private static final double SWEEP_PAST = 30;
    private static final double CHEATLINE_TOP = 98;
    private static final double CHEATLINE_BOTTOM = 106;
    private static final double CHEATLINE_FROM = 0.06;
    private static final double CHEATLINE_TO = 0.8;
    private static final int STAR_ONE_IN = 89;
    private static final double STARS_DOWN_TO = 120;
    private static final int STAR = 0xFFD866;
    private static final double QUARTER_TURN = 90;
    private static final double ROCKET_CHEATLINE_HALF = 5;
    private static final double CHECK_ROUND = 45;
    private static final int ROLL_EVERY = 3;
    private static final double SNOW_DOWN_TO = 32;
    private static final double BAND_HALF = 3;
    private static final double BAND_EDGE = 1;
    private static final int SNOW = 0xFFFFFF;
    private static final int BAND = 0xC8202A;
    private static final String[] FESTIVE_CELLS = {"red", "green"};

    private final int hull;
    private final int fabric;

    Livery(int hull, int fabric) {
        this.hull = hull;
        this.fabric = fabric;
    }

    public int colour(Spot spot, boolean fabric) {
        return fabric ? this.fabric : hull;
    }

    public int rocketColour(RocketSpot spot, boolean fin) {
        return fin ? fabric : hull;
    }

    public static Livery[][] swatches(Craft craft) {
        return craft == Craft.ROCKET ? ROCKET_SWATCHES : ZEPPELIN_SWATCHES;
    }

    @Nullable
    public static Livery swatch(Craft craft, int place) {
        return place < 0 ? null : swatches(craft)[place / SWATCH_COLUMNS][place % SWATCH_COLUMNS];
    }

    public static int swatchPlace(Craft craft, @Nullable Livery livery) {
        for (int place = 0; place < SWATCH_ROWS * SWATCH_COLUMNS; place++) {
            if (livery != null && swatch(craft, place) == livery) {
                return place;
            }
        }
        return -1;
    }

    private static boolean star(long seed) {
        return Math.floorMod(HashCommon.mix(seed), (long) STAR_ONE_IN) == 0;
    }


    int hull() {
        return hull;
    }

    public String[] cellColours() {
        return ZeppelinLayout.CELL_COLOURS;
    }

    int fabric() {
        return fabric;
    }

    public static double sweep(ZeppelinSize size) {
        return size.length() + SWEEP_PAST;
    }

    public static Livery named(String name) {
        for (Livery livery : values()) {
            if (livery.name().equals(name)) {
                return livery;
            }
        }
        return SILVER;
    }

    public record RocketSpot(double height, double round, int band, int stories, boolean window, long seed) {
        private static final int BAND_ROWS = 9;

        public boolean nose() {
            return height >= RocketShape.NOSE_BASE / RocketShape.HEIGHT;
        }

        public static int band(int row, int[] floors) {
            int first = floors[0];
            int cockpit = floors[floors.length - 1];
            if (row < first) {
                return -1 - (first - 1 - row) / BAND_ROWS;
            }
            int band = 0;
            for (int story = 0; story + 1 < floors.length; story++) {
                int bands = bands(floors[story + 1] - floors[story]);
                if (row < floors[story + 1]) {
                    return band + Math.min((row - floors[story]) / BAND_ROWS, bands - 1);
                }
                band += bands;
            }
            return band + (row - cockpit) / BAND_ROWS;
        }

        private static int bands(int rows) {
            return Math.max(1, Math.round(rows / (float) BAND_ROWS));
        }
    }

    public record Spot(double along, double up, double across, long seed, ZeppelinSize size) {
        public static Spot of(BlockPos pos, BlockPos min, BlockPos max, Direction nose, ZeppelinSize size) {
            Direction starboard = nose.getClockWise();
            double tip = Math.max(project(min, nose), project(max, nose));
            double middle = (project(min, starboard) + project(max, starboard)) / 2;
            return new Spot(tip - project(pos, nose), pos.getY() + 0.5 - min.getY() - size.axis(), project(pos, starboard) - middle, pos.asLong(), size);
        }

        public double radius() {
            return size.radiusAt(along);
        }

        private static double project(BlockPos pos, Direction way) {
            return (pos.getX() + 0.5) * way.getStepX() + (pos.getZ() + 0.5) * way.getStepZ();
        }

        public double round() {
            return Math.toDegrees(Math.atan2(Math.abs(across), up));
        }

        public double fromRing() {
            double nearest = Double.MAX_VALUE;
            for (int ring = 0; ring < ZeppelinSize.rings(); ring++) {
                nearest = Math.min(nearest, Math.abs(along - size.ringAt(ring)));
            }
            return nearest;
        }

        public boolean alongFlank(double from, double to) {
            return along >= from * size.length() && along <= to * size.length();
        }
    }
}
