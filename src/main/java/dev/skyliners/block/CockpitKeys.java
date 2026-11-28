package dev.skyliners.block;

import dev.skyliners.airframe.OutsideCamera;
import dev.skyliners.autopilot.AutopilotBlockEntity.Button;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.CockpitDisplayBlockEntity.Desk;
import dev.skyliners.block.CockpitDisplayBlockEntity.Link;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;

public final class CockpitKeys {
    private static final double MARGIN = 0.05;
    private static final double GAP = 0.04;
    private static final int TILE_COLUMNS = 3;
    private static final List<Function> TILES = List.of(
        Function.CABIN_LIGHTS, Function.SEATBELTS, Function.SHADES, Function.JUMP_LIGHTS, Function.LASER, Function.DROP);
    private static final List<Function> CAMERAS = List.of(Function.TAIL_CAMERA, Function.WING_CAMERA, Function.NOSE_CAMERA, Function.FRONT_CAMERA);
    private static final int CAMERA_COLUMNS = 2;
    private static final List<Function> BRAKE_AND_GEAR = List.of(Function.BRAKE, Function.GEAR);
    private static final double ENGAGE_WIDTH = 0.24;
    private static final double SPEEDOMETER_WIDTH = 0.5;
    private static final double SKY_WIDTH = 0.4;
    private static final double TURN_ROW = 0.165;
    private static final double TURN_GUTTER = 0.03;
    private static final double DESK_WIDTH = 2.6;
    public static final List<Function> TURNS = List.of(Function.TIGHT_LEFT, Function.GENTLE_LEFT, Function.STRAIGHT, Function.GENTLE_RIGHT,
        Function.TIGHT_RIGHT);
    private static final double DIAL_MIDDLE = 0.3;
    private static final double DIAL_INSET = 0.05;
    private static final double DIAL_START = 225;
    private static final double DIAL_SWEEP = 270;
    private static final double FAN_INSET = 0.02;
    private static final double NOSE_WHEEL_UP = 0.11;
    private static final double TAXI_TOP = 0.03;
    private static final double TAXI_SPREAD = 38;
    private static final double TAXI_BEND_UP = 0.55;
    private static final double HARD_REACH = 0.85;
    private static final double SKY_INSET = 0.02;
    private static final double GROUND = 0.06;
    private static final double SKY_ROOM = 0.03;

    public enum Function {
        TILLER(Link.TILLER), BRAKE(Link.BRAKE), GEAR(Link.GEAR),
        CABIN_LIGHTS(Link.CABIN_LIGHTS), SEATBELTS(Link.SEATBELTS), JUMP_LIGHTS(Link.JUMP_LIGHTS), SHADES(Link.SHADES), LASER(Link.LASER),
        DROP(Link.DROP),
        ENGAGE(Button.ENGAGE), SPEED(Button.SPEED), HEADING(Button.HEADING), ALTITUDE(Button.ALTITUDE), TIGHT_LEFT(Button.TIGHT_LEFT),
        GENTLE_LEFT(Button.GENTLE_LEFT), STRAIGHT(Button.STRAIGHT), GENTLE_RIGHT(Button.GENTLE_RIGHT), TIGHT_RIGHT(Button.TIGHT_RIGHT),
        TAIL_CAMERA(OutsideCamera.TAIL), WING_CAMERA(OutsideCamera.WING), NOSE_CAMERA(OutsideCamera.NOSE), FRONT_CAMERA(OutsideCamera.FRONT);

        @Nullable
        public final Link link;
        @Nullable
        public final Button button;
        @Nullable
        public final OutsideCamera camera;

        Function(Link link) {
            this(link, null, null);
        }

        Function(Button button) {
            this(Link.AUTOPILOT, button, null);
        }

        Function(OutsideCamera camera) {
            this(null, null, camera);
        }

        Function(@Nullable Link link, @Nullable Button button, @Nullable OutsideCamera camera) {
            this.link = link;
            this.button = button;
            this.camera = camera;
        }
    }

    public record Key(Function function, TouchPanel.Tile tile) {
        public Box box() {
            return new Box(tile.left(), tile.bottom(), tile.right(), tile.top());
        }
    }

    public record Keys(List<Key> list, TouchPanel.Layout layout) {
        public static final Keys NONE = of(List.of());

        public Keys {
            list = List.copyOf(list);
        }

        public static Keys of(List<Key> keys) {
            return new Keys(keys, new TouchPanel.Layout(keys.stream().map(Key::tile).toList()));
        }

        @Nullable
        public Key at(double across, double up) {
            int key = layout.at(across, up);
            return key < 0 ? null : list.get(key);
        }
    }

    public record Dial(double x, double y, double radius) {
        public static Dial on(Box box) {
            return new Dial((box.x0() + box.x1()) / 2, box.y0() + DIAL_MIDDLE, (box.x1() - box.x0()) / 2 - DIAL_INSET);
        }

        public double angle(double share) {
            return Math.toRadians(DIAL_START - share * DIAL_SWEEP);
        }

        public double share(double across, double up) {
            double degrees = Math.toDegrees(Math.atan2(up - y, across - x));
            double fromStart = ((DIAL_START - degrees) % 360 + 360) % 360;
            if (fromStart > DIAL_SWEEP) {
                return fromStart > DIAL_SWEEP + (360 - DIAL_SWEEP) / 2 ? 0 : 1;
            }
            return fromStart / DIAL_SWEEP;
        }
    }

    public record Fan(double x, double y, double radius) {
        public static Fan on(Box box) {
            return new Fan((box.x0() + box.x1()) / 2, box.y0(), Math.min((box.x1() - box.x0()) / 2, box.y1() - box.y0()) - FAN_INSET);
        }

        public double turn(double across, double up) {
            return Math.max(-90, Math.min(90, Math.toDegrees(Math.atan2(across - x, Math.max(0, up - y)))));
        }
    }

    public record Taxi(double x, double y, double radius) {
        public static final int PIECES = 24;

        public static Taxi on(Box box) {
            return new Taxi((box.x0() + box.x1()) / 2, box.y0() + NOSE_WHEEL_UP, box.y1() - box.y0() - NOSE_WHEEL_UP - TAXI_TOP);
        }

        public static double bend(int steer) {
            return (steer - TillerBlock.CENTRE) * TAXI_SPREAD;
        }

        public double[] point(int steer, double t) {
            double bend = Math.toRadians(bend(steer));
            double reach = Math.abs(steer - TillerBlock.CENTRE) == 2 ? radius * HARD_REACH : radius;
            double endX = x + Math.sin(bend) * reach;
            double endY = y + Math.cos(bend) * reach;
            return new double[]{curve(x, x, endX, t), curve(y, y + reach * TAXI_BEND_UP, endY, t)};
        }

        public int steer(double across, double up) {
            int nearest = TillerBlock.CENTRE;
            double nearestDistance = Double.MAX_VALUE;
            for (int steer : TillerBlock.STEER.getPossibleValues()) {
                double distance = distance(steer, across, up);
                if (distance < nearestDistance) {
                    nearest = steer;
                    nearestDistance = distance;
                }
            }
            return nearest;
        }

        private double distance(int steer, double across, double up) {
            double nearest = Double.MAX_VALUE;
            double[] from = point(steer, 0);
            for (int k = 1; k <= PIECES; k++) {
                double[] to = point(steer, (double) k / PIECES);
                nearest = Math.min(nearest, toPiece(across, up, from, to));
                from = to;
            }
            return nearest;
        }

        private static double toPiece(double across, double up, double[] from, double[] to) {
            double dx = to[0] - from[0];
            double dy = to[1] - from[1];
            double lengthSquared = dx * dx + dy * dy;
            double share = lengthSquared == 0 ? 0 : Math.clamp(((across - from[0]) * dx + (up - from[1]) * dy) / lengthSquared, 0.0, 1.0);
            return Math.hypot(across - from[0] - share * dx, up - from[1] - share * dy);
        }
    }

    public static double curve(double start, double bend, double end, double t) {
        return (1 - t) * (1 - t) * start + 2 * (1 - t) * t * bend + t * t * end;
    }

    public record Sky(double x0, double x1, double ground, double top, double lowest, double highest) {
        public static Sky on(Box box) {
            double ground = box.y0() + SKY_INSET + GROUND;
            double top = box.y1() - SKY_INSET;
            return new Sky(box.x0() + SKY_INSET, box.x1() - SKY_INSET, ground, top, ground + SKY_ROOM, top - SKY_ROOM);
        }

        public double up(double share) {
            return lowest + share * (highest - lowest);
        }

        public double share(double up) {
            return Math.max(0, Math.min(1, (up - lowest) / (highest - lowest)));
        }
    }

    private CockpitKeys() {
    }

    public static Keys systems(double width, double height, Set<Link> linked) {
        List<Key> tiles = grid(TILES, TILE_COLUMNS, new TouchPanel.Tile(MARGIN, MARGIN, width - MARGIN, height - MARGIN));
        return Keys.of(tiles.stream().filter(tile -> linked.contains(tile.function().link)).toList());
    }

    public static Keys desk(Desk desk, double left, double right, double length) {
        TouchPanel.Tile area = new TouchPanel.Tile(left + MARGIN, MARGIN, right - MARGIN, length - MARGIN);
        return switch (desk) {
            case NONE -> Keys.NONE;
            case TILLER -> Keys.of(grid(List.of(Function.TILLER), 1, area));
            case GROUND -> Keys.of(grid(BRAKE_AND_GEAR, BRAKE_AND_GEAR.size(), area));
            case AUTOPILOT -> Keys.of(autopilot(left, right - left, length));
            case CAMERA -> Keys.of(grid(CAMERAS, CAMERA_COLUMNS, area));
        };
    }

    private static List<Key> grid(List<Function> functions, int columns, TouchPanel.Tile area) {
        double half = GAP / 2;
        TouchPanel.Tile grown = new TouchPanel.Tile(area.left() - half, area.bottom() - half, area.right() + half, area.top() + half);
        TouchPanel.Layout cells = TouchPanel.Layout.grid(functions.size(), columns, grown, true);
        List<Key> keys = new ArrayList<>();
        for (int key = 0; key < functions.size(); key++) {
            keys.add(new Key(functions.get(key), cells.get(key).inset(half)));
        }
        return keys;
    }

    private static List<Key> autopilot(double left, double width, double length) {
        double y0 = MARGIN;
        double y1 = length - MARGIN;
        double shrink = Math.min(1, width / DESK_WIDTH);
        double engage = ENGAGE_WIDTH * shrink;
        double speedometer = SPEEDOMETER_WIDTH * shrink;
        double sky = SKY_WIDTH * shrink;
        double x = left + MARGIN;
        List<Key> keys = new ArrayList<>();
        keys.add(new Key(Function.ENGAGE, new TouchPanel.Tile(x, y0, x + engage, y1)));
        x += engage + GAP;
        keys.add(new Key(Function.SPEED, new TouchPanel.Tile(x, y0, x + speedometer, y1)));
        x += speedometer + GAP;
        double steering = left + width - MARGIN - sky - GAP - x;
        keys.add(new Key(Function.HEADING, new TouchPanel.Tile(x, y0 + TURN_ROW + TURN_GUTTER, x + steering, y1)));
        keys.addAll(grid(TURNS, TURNS.size(), new TouchPanel.Tile(x, y0, x + steering, y0 + TURN_ROW)));
        x += steering + GAP;
        keys.add(new Key(Function.ALTITUDE, new TouchPanel.Tile(x, y0, x + sky, y1)));
        return keys;
    }

    public static double along(Key key, double across, double up) {
        return switch (key.function()) {
            case SPEED -> Dial.on(key.box()).share(across, up);
            case ALTITUDE -> Sky.on(key.box()).share(up);
            case HEADING -> Fan.on(key.box()).turn(across, up);
            case TILLER -> Taxi.on(key.box()).steer(across, up);
            default -> 0;
        };
    }
}
