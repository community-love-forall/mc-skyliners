package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.AutopilotBlockEntity.CircleSize;
import dev.skyliners.autopilot.AutopilotBlockEntity.Lateral;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.CockpitKeys;
import dev.skyliners.block.CockpitKeys.Dial;
import dev.skyliners.block.CockpitKeys.Fan;
import dev.skyliners.block.CockpitKeys.Function;
import dev.skyliners.block.CockpitKeys.Key;
import dev.skyliners.block.CockpitKeys.Sky;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.client.PanelArt.Pictures;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class AutopilotDeskArt {
    private static final float LAYER = 0.002F;
    private static final float KEY_LAYER = LAYER;
    private static final float GLASS_LAYER = 3 * LAYER;
    private static final float SCALE = 4 * LAYER;
    private static final float MARKS = 5 * LAYER;
    private static final float LINES = 6 * LAYER;
    private static final float WINDOW = 7 * LAYER;
    private static final float BUGS = 9 * LAYER;
    private static final float GHOSTS = 10 * LAYER;
    private static final float PICTURES = 11 * LAYER;
    private static final float NUMBERS = 14 * LAYER;
    private static final float LIT_TINT = 0.25F;
    private static final float PULSE_PERIOD = 1400;
    private static final float PULSE_TINT = 0.35F;
    private static final int ROUND = 48;
    private static final int PATH_PIECES = 12;
    static final int AMBER_FROM = Craft.AIRLINER.amberFrom;
    static final int RED_FROM = Craft.AIRLINER.redFrom;
    static final int SPEED_TICK = 10;
    static final int SPEED_NUMBER = 30;
    private static final double DIAL_GLASS = 1.08;
    private static final double BAND = 0.14;
    private static final double LONG_TICK = 0.3;
    private static final double SHORT_TICK = 0.18;
    private static final double TICK_WIDTH = 0.02;
    private static final double SPEED_NUMBERS_IN = 0.44;
    private static final double BUG = 0.16;
    private static final double NEEDLE = 0.05;
    private static final double NEEDLE_SHORT = 0.05;
    private static final double HUB = 0.1;
    static final int FAN_TICK = 15;
    static final int FAN_LONG_TICK = 45;
    private static final double FAN_RIM = 0.03;
    private static final double FAN_LONG = 0.15;
    private static final double FAN_SHORT = 0.08;
    private static final double FAN_TICK_WIDTH = 0.012;
    private static final double NORTH_AT = 0.8;
    private static final double NORTH_SIZE = 0.07;
    private static final double FAN_BUG = 0.07;
    private static final double PATH_WIDTH = 0.035;
    private static final double PATH_END = 0.93;
    private static final double FAN_AIRLINER = 0.4;
    private static final double PATH_BEND = 0.7;
    private static final double TURN_PICTURE = 0.92;
    static final int HEIGHT_TICK = 10;
    static final int HEIGHT_NUMBER = 50;
    private static final double SKY_AIRLINER = 0.42;
    private static final double SKY_AIRLINER_AT = 0.4;
    private static final double HEIGHT_LONG = 0.035;
    private static final double HEIGHT_SHORT = 0.02;
    private static final double GRASS_DEPTH = 0.012;
    private static final double NUMBER_GAP = 0.045;
    private static final double CLIMB_DRAWN = 0.05;
    private static final double CLIMB_GAP = 0.03;
    private static final double ARROW_SHORT = 0.025;
    private static final double ARROW_LENGTH = 0.022;
    private static final double ARROW_HALF = 0.016;
    private static final double SPEED_WINDOW = 0.9;
    private static final double HEIGHT_WINDOW_AT = 0.32;
    private static final double HEIGHT_WINDOW = 0.36;
    private static final double HEIGHT_WINDOW_DOWN = 0.75;
    private static final double ENGAGE_PICTURE = 0.8;
    private static final double FAN_AIRLINER_LIFT = 0.01;
    private static final double SKY_AIRLINER_LIFT = 0.25;
    private static final double PIN_LAMP = 0.2;
    private static final double HEADING_WINDOW = 0.42;
    private static final double CORNER_INSET = 0.03;
    private static final float NUMBER = 0.0045F;
    private static final float SMALL_NUMBER = 0.0034F;
    private static final double WINDOW_HEIGHT = 0.056;
    private static final double WINDOW_FRAME = 0.006;
    private static final double DOTS = 0.024;
    private static final double DOT = 0.55;
    private static final double DOT_WIDTH = 0.006;

    private static final int KEY = AutopilotScreenRenderer.BUTTON;
    private static final int GLASS = AutopilotScreenRenderer.GLASS;
    private static final int WHITE = AutopilotScreenRenderer.WHITE;
    private static final int GREY = AutopilotScreenRenderer.GREY;
    private static final int GREEN = AutopilotScreenRenderer.GREEN;
    private static final int AMBER = AutopilotScreenRenderer.AMBER;
    private static final int CYAN = AutopilotScreenRenderer.TRACK;
    private static final int MAGENTA = AutopilotScreenRenderer.TARGET;
    private static final int RED = PanelArt.RED;
    private static final int OFF = PanelArt.OFF;
    static final int GHOST = 0x80FFFFFF;
    static final int RIM_IDLE = 0xFF3D5560;
    private static final int WINDOW_EDGE = 0xFF30363F;
    private static final int WINDOW_GLASS = 0xFF0B1418;
    static final int NORTH = 0x99E8382C;
    static final int SKY_LOW = 0xFF2A6FA8;
    static final int SKY_HIGH = 0xFF0A1A33;
    static final int EARTH = 0xFF5B4A2E;
    static final int GRASS = 0xFF3F7D3A;
    static final int HEIGHT_TICKS = 0x99F2F2F2;
    static final int HEIGHT_NUMBERS = 0xBFF2F2F2;
    private static final int PICTURE_ON = 0xFFFFFFFF;
    private static final int PICTURE_OFF = 0xFF8A8A8A;
    private static final int PIN_UNLIT = 0x40FFFFFF;

    private static final Icon ENGAGE = Pictures.AIRLINER.cruise();
    private static final Icon AIRLINER = Pictures.AIRLINER.fromAbove();
    private static final Icon AIRLINER_SIDE = Pictures.AIRLINER.fromTheSide();
    private static final Icon PIN = Icon.of("autopilot/destination");
    private static final Set<Function> SET_ALONG = EnumSet.of(Function.SPEED, Function.HEADING, Function.ALTITUDE);

    private record Desk(Map<Function, Key> keys, @Nullable Function looked) {
        static Desk of(CockpitKeys.Keys keys, @Nullable CockpitDisplayRenderer.Pointer pointer) {
            Map<Function, Key> controls = new EnumMap<>(Function.class);
            keys.list().forEach(key -> controls.put(key.function(), key));
            Key looked = CockpitDisplayRenderer.Pointer.key(pointer, true, keys);
            return new Desk(controls, looked == null ? null : looked.function());
        }

        Box at(Function function) {
            return keys.get(function).box();
        }

        void key(VertexConsumer shapes, Matrix4f matrix, Function function, int colour, boolean picked, boolean works) {
            boolean lit = function == looked && !SET_ALONG.contains(function);
            TouchPanelArt.tile(shapes, matrix, keys.get(function).tile(), colour, new TouchPanelArt.Look(lit, picked, works), KEY_LAYER);
        }

        boolean complete() {
            boolean controls = keys.containsKey(Function.ENGAGE) && keys.containsKey(Function.SPEED) && keys.containsKey(Function.HEADING)
                && keys.containsKey(Function.ALTITUDE);
            return controls && keys.keySet().containsAll(CockpitKeys.TURNS);
        }
    }

    private record Flight(boolean on, double speed, double altitude, double bearing, Lateral lateral, CircleSize circle, double speedNow,
                          double altitudeNow, double bearingNow, double runway, double highest) {
        static Flight of(CockpitDisplayBlockEntity display, Level level, @Nullable AutopilotBlockEntity autopilot, float partialTick) {
            SableClient.Attitude attitude = SableClient.attitude(display, display.facing().getOpposite(), partialTick);
            boolean on = AutopilotScreenRenderer.engaged(autopilot);
            double highest = AutopilotBlockEntity.highestAltitude(level);
            if (autopilot == null) {
                return new Flight(false, 0, 0, 0, Lateral.HEADING, CircleSize.TIGHT, Double.NaN, Double.NaN, Double.NaN, highest, highest);
            }
            double altitudeNow = attitude == null ? Double.NaN : SableClient.toWorld(level, Vec3.atCenterOf(autopilot.getBlockPos())).y;
            return new Flight(on, autopilot.targetSpeed(), autopilot.targetAltitude(), AutopilotBlockEntity.bearing(autopilot.targetHeading()),
                autopilot.lateral(), autopilot.circle(), attitude == null ? Double.NaN : attitude.airspeed(), altitudeNow,
                attitude == null ? Double.NaN : attitude.heading(), autopilot.runwayAltitude(), highest);
        }

        double lowest() {
            return AutopilotBlockEntity.lowestAltitude(runway);
        }

        boolean assembled() {
            return !Double.isNaN(bearingNow);
        }

        static double speedShare(double speed) {
            return Mth.clamp((speed - AutopilotBlockEntity.MIN_SPEED) / (AutopilotBlockEntity.MAX_SPEED - AutopilotBlockEntity.MIN_SPEED), 0, 1);
        }

        double heightShare(double height) {
            return highest > lowest() ? Mth.clamp((height - lowest()) / (highest - lowest()), 0, 1) : 0;
        }

        double turnTo(double to) {
            return assembled() ? Mth.wrapDegrees(to - bearingNow) : 0;
        }

        boolean flies(Function turn) {
            return on && turn.button != null && turn.button.flies(lateral, circle);
        }

        boolean settable() {
            return on && assembled();
        }
    }

    private record Ghost(Function function, double value) {
        @Nullable
        static Ghost at(Desk desk, Flight flight, @Nullable CockpitDisplayRenderer.Pointer pointer) {
            Function looked = desk.looked();
            if (pointer == null || !flight.settable() || !SET_ALONG.contains(looked)) {
                return null;
            }
            return new Ghost(looked, value(desk.keys().get(looked), flight, pointer));
        }

        private static double value(Key key, Flight flight, CockpitDisplayRenderer.Pointer pointer) {
            double along = CockpitKeys.along(key, pointer.across(), pointer.up());
            return switch (key.function()) {
                case SPEED -> AutopilotBlockEntity.touchedSpeed(along);
                case ALTITUDE -> AutopilotBlockEntity.touchedAltitude(along, flight.runway(), flight.highest());
                default -> AutopilotBlockEntity.touchedBearing((int) Math.round(flight.bearingNow()), along);
            };
        }
    }

    private record Window(double x, double y, double width) {
        static Window heading(Box box) {
            double width = (box.y1() - box.y0()) * HEADING_WINDOW;
            return new Window(box.x1() - width / 2 - CORNER_INSET, box.y1() - WINDOW_HEIGHT / 2 - CORNER_INSET, width);
        }

        static Window speed(Box box) {
            Dial dial = Dial.on(box);
            return new Window(dial.x(), box.y0() + WINDOW_HEIGHT, dial.radius() * SPEED_WINDOW);
        }

        static Window height(Sky sky) {
            double width = sky.x1() - sky.x0();
            return new Window(sky.x0() + width * HEIGHT_WINDOW_AT, sky.top() - WINDOW_HEIGHT * HEIGHT_WINDOW_DOWN, width * HEIGHT_WINDOW);
        }
    }

    private AutopilotDeskArt() {
    }

    static void draw(CockpitDisplayBlockEntity display, Level level, MultiBufferSource buffers, PoseStack pose, float partialTick,
                     @Nullable CockpitDisplayRenderer.Pointer pointer) {
        Desk desk = Desk.of(display.slopeKeys(), pointer);
        if (!desk.complete()) {
            return;
        }
        Flight flight = Flight.of(display, level, display.autopilot(), partialTick);
        Ghost ghost = Ghost.at(desk, flight, pointer);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        keys(shapes, matrix, desk, flight);
        speedometer(shapes, matrix, desk.at(Function.SPEED), flight, ghost);
        fan(shapes, matrix, desk.at(Function.HEADING), flight, ghost);
        sky(shapes, matrix, desk.at(Function.ALTITUDE), flight);
        pictures(buffers, matrix, desk, flight, ghost);
        numbers(pose, buffers, desk, flight, ghost);
    }

    private static void keys(VertexConsumer shapes, Matrix4f matrix, Desk desk, Flight flight) {
        float green = flight.on() ? LIT_TINT : PULSE_TINT * PanelArt.pulse(PULSE_PERIOD);
        desk.key(shapes, matrix, Function.ENGAGE, PanelArt.blend(KEY, GREEN, green), flight.on(), true);
        for (Function control : SET_ALONG) {
            desk.key(shapes, matrix, control, KEY, false, flight.settable());
        }
        for (Function turn : CockpitKeys.TURNS) {
            int colour = turn == Function.STRAIGHT ? CYAN : MAGENTA;
            boolean flown = flight.flies(turn);
            desk.key(shapes, matrix, turn, flown ? PanelArt.blend(GLASS, colour, LIT_TINT) : GLASS, flown, flight.settable());
        }
    }

    private static void speedometer(VertexConsumer shapes, Matrix4f matrix, Box box, Flight flight, @Nullable Ghost ghost) {
        Dial dial = Dial.on(box);
        ScreenDrawing.disc(shapes, matrix, dial.x(), dial.y(), dial.radius() * DIAL_GLASS, ROUND, GLASS_LAYER, GLASS);
        double band = dial.radius() * (1 - BAND / 2);
        arc(shapes, matrix, dial, band, AutopilotBlockEntity.MIN_SPEED, AMBER_FROM, flight.on() ? GREEN : OFF);
        arc(shapes, matrix, dial, band, AMBER_FROM, RED_FROM, flight.on() ? AMBER : OFF);
        arc(shapes, matrix, dial, band, RED_FROM, AutopilotBlockEntity.MAX_SPEED, flight.on() ? RED : OFF);
        for (int speed = AutopilotBlockEntity.MIN_SPEED; speed <= AutopilotBlockEntity.MAX_SPEED; speed += SPEED_TICK) {
            double length = speed % SPEED_NUMBER == 0 ? LONG_TICK : SHORT_TICK;
            spoke(shapes, matrix, dial, Flight.speedShare(speed), 1 - BAND - length, 1 - BAND, MARKS, TICK_WIDTH, WHITE);
        }
        Window speed = Window.speed(box);
        window(shapes, matrix, speed);
        if (flight.on()) {
            bug(shapes, matrix, dial, Flight.speedShare(flight.speed()), BUGS, MAGENTA);
        }
        if (ghost != null && ghost.function() == Function.SPEED) {
            bug(shapes, matrix, dial, Flight.speedShare(ghost.value()), GHOSTS, GHOST & MAGENTA);
        }
        if (flight.assembled()) {
            spoke(shapes, matrix, dial, Flight.speedShare(flight.speedNow()), 0, 1 - BAND - NEEDLE_SHORT, LINES, NEEDLE, WHITE);
        }
        ScreenDrawing.disc(shapes, matrix, dial.x(), dial.y(), dial.radius() * HUB, ROUND / 3, BUGS, GREY);
    }

    private static void fan(VertexConsumer shapes, Matrix4f matrix, Box box, Flight flight, @Nullable Ghost ghost) {
        Fan fan = Fan.on(box);
        halfDisc(shapes, matrix, fan, GLASS);
        boolean steering = flight.flies(Function.STRAIGHT);
        int rim = steering ? CYAN : RIM_IDLE;
        for (int k = 0; k < ROUND / 2; k++) {
            double a0 = Math.PI * k / (ROUND / 2);
            double a1 = Math.PI * (k + 1) / (ROUND / 2);
            ScreenDrawing.line(shapes, matrix, fan.x() + Math.cos(a0) * fan.radius(), fan.y() + Math.sin(a0) * fan.radius(),
                fan.x() + Math.cos(a1) * fan.radius(), fan.y() + Math.sin(a1) * fan.radius(), SCALE, (float) (fan.radius() * FAN_RIM), rim);
        }
        for (int turn = -90; turn <= 90; turn += FAN_TICK) {
            double inner = 1 - (turn % FAN_LONG_TICK == 0 ? FAN_LONG : FAN_SHORT);
            fanLine(shapes, matrix, fan, turn, inner, 1, FAN_TICK_WIDTH, rim);
        }
        double north = flight.turnTo(0);
        if (flight.assembled() && Math.abs(north) <= 90) {
            fanMark(shapes, matrix, fan, north, NORTH_AT, NORTH_SIZE, NORTH);
        }
        if (steering) {
            double turn = Mth.clamp(flight.turnTo(flight.bearing()), -90, 90);
            path(shapes, matrix, fan, turn);
            fanBug(shapes, matrix, fan, turn, BUGS, MAGENTA);
        }
        if (ghost != null && ghost.function() == Function.HEADING) {
            fanBug(shapes, matrix, fan, Mth.clamp(flight.turnTo(ghost.value()), -90, 90), GHOSTS, GHOST & MAGENTA);
        }
        window(shapes, matrix, Window.heading(box));
    }

    private static void sky(VertexConsumer shapes, Matrix4f matrix, Box box, Flight flight) {
        Sky sky = Sky.on(box);
        gradient(shapes, matrix, sky.x0(), sky.ground(), sky.x1(), sky.top(), GLASS_LAYER, SKY_LOW, SKY_HIGH);
        ScreenDrawing.rect(shapes, matrix, sky.x0(), box.y0() + (sky.ground() - box.y0()) / 3, sky.x1(), sky.ground(), GLASS_LAYER, EARTH);
        ScreenDrawing.rect(shapes, matrix, sky.x0(), sky.ground() - GRASS_DEPTH, sky.x1(), sky.ground(), SCALE, GRASS);
        double first = Math.ceil(flight.lowest() / HEIGHT_TICK) * HEIGHT_TICK;
        for (double height = first; height <= flight.highest(); height += HEIGHT_TICK) {
            double y = sky.up(flight.heightShare(height));
            double length = height % HEIGHT_NUMBER == 0 ? HEIGHT_LONG : HEIGHT_SHORT;
            ScreenDrawing.rect(shapes, matrix, sky.x1() - length, y - DOT_WIDTH / 3, sky.x1(), y + DOT_WIDTH / 3, SCALE, HEIGHT_TICKS);
        }
        window(shapes, matrix, Window.height(sky));
        if (!flight.on()) {
            return;
        }
        double set = sky.up(flight.heightShare(flight.altitude()));
        dotted(shapes, matrix, sky.x0(), set, sky.x1() - NUMBER_GAP, set, GREEN);
        if (!flight.assembled()) {
            return;
        }
        double now = sky.up(flight.heightShare(flight.altitudeNow()));
        double x = skyAirlinerX(sky);
        if (Math.abs(set - now) > CLIMB_DRAWN) {
            double way = Math.signum(set - now);
            double base = set - way * (ARROW_SHORT + ARROW_LENGTH);
            dotted(shapes, matrix, x, now + way * CLIMB_GAP, x, base, GHOST & WHITE);
            triangle(shapes, matrix, x, set - way * ARROW_SHORT, x - way * ARROW_HALF, base, x + way * ARROW_HALF, base, LINES, WHITE);
        }
    }

    private static double skyAirlinerX(Sky sky) {
        return sky.x0() + (sky.x1() - sky.x0()) * SKY_AIRLINER_AT;
    }

    private static void pictures(MultiBufferSource buffers, Matrix4f matrix, Desk desk, Flight flight, @Nullable Ghost ghost) {
        Box engage = desk.at(Function.ENGAGE);
        double side = Math.min(engage.x1() - engage.x0(), engage.y1() - engage.y0()) * ENGAGE_PICTURE / 2;
        ScreenDrawing.picture(buffers, matrix, ENGAGE.texture(), (engage.x0() + engage.x1()) / 2, (engage.y0() + engage.y1()) / 2, side, PICTURES, PICTURE_ON);
        int tint = flight.on() ? PICTURE_ON : PICTURE_OFF;
        for (Function turn : CockpitKeys.TURNS) {
            Box box = desk.at(turn);
            double half = (box.y1() - box.y0()) * TURN_PICTURE / 2;
            ScreenDrawing.picture(buffers, matrix, turnIcon(turn).texture(), (box.x0() + box.x1()) / 2, (box.y0() + box.y1()) / 2, half, PICTURES, tint);
        }
        Fan fan = Fan.on(desk.at(Function.HEADING));
        double plane = fan.radius() * FAN_AIRLINER / 2;
        ScreenDrawing.picture(buffers, matrix, AIRLINER.texture(), fan.x(), fan.y() + plane + FAN_AIRLINER_LIFT, plane, PICTURES, tint);
        Box steering = desk.at(Function.HEADING);
        double lamp = (steering.y1() - steering.y0()) * PIN_LAMP / 2;
        int pin = flight.on() && flight.lateral() == Lateral.DESTINATION ? PICTURE_ON : PIN_UNLIT;
        ScreenDrawing.picture(buffers, matrix, PIN.texture(), steering.x0() + lamp + CORNER_INSET, steering.y1() - lamp - CORNER_INSET, lamp, PICTURES, pin);
        skyAirliners(buffers, matrix, Sky.on(desk.at(Function.ALTITUDE)), flight, ghost);
    }

    private static void skyAirliners(MultiBufferSource buffers, Matrix4f matrix, Sky sky, Flight flight, @Nullable Ghost ghost) {
        double half = (sky.x1() - sky.x0()) * SKY_AIRLINER / 2;
        double x = skyAirlinerX(sky);
        double lift = half * SKY_AIRLINER_LIFT;
        if (flight.assembled()) {
            double now = sky.up(flight.heightShare(flight.altitudeNow())) + lift;
            ScreenDrawing.picture(buffers, matrix, AIRLINER_SIDE.texture(), x, now, half, PICTURES, GHOST & WHITE);
        }
        if (flight.on()) {
            double set = sky.up(flight.heightShare(flight.altitude())) + lift;
            ScreenDrawing.picture(buffers, matrix, AIRLINER_SIDE.texture(), x, set, half, PICTURES + LAYER, GREEN);
        }
        if (ghost != null && ghost.function() == Function.ALTITUDE) {
            double there = sky.up(flight.heightShare(ghost.value())) + lift;
            ScreenDrawing.picture(buffers, matrix, AIRLINER_SIDE.texture(), x, there, half, PICTURES + 2 * LAYER, GHOST & GREEN);
        }
    }

    private static Icon turnIcon(Function turn) {
        return switch (turn) {
            case TIGHT_LEFT -> Pictures.AIRLINER.tightLeft();
            case GENTLE_LEFT -> Pictures.AIRLINER.gentleLeft();
            case GENTLE_RIGHT -> Pictures.AIRLINER.gentleRight();
            case TIGHT_RIGHT -> Pictures.AIRLINER.tightRight();
            default -> Pictures.AIRLINER.straightOn();
        };
    }

    private static void numbers(PoseStack pose, MultiBufferSource buffers, Desk desk, Flight flight, @Nullable Ghost ghost) {
        Font font = Minecraft.getInstance().font;
        Box speed = desk.at(Function.SPEED);
        Dial dial = Dial.on(speed);
        for (int each = AutopilotBlockEntity.MIN_SPEED; each <= AutopilotBlockEntity.MAX_SPEED; each += SPEED_NUMBER) {
            double angle = dial.angle(Flight.speedShare(each));
            double at = dial.radius() * (1 - BAND - SPEED_NUMBERS_IN);
            text(font, pose, buffers, String.valueOf(each), dial.x() + Math.cos(angle) * at, dial.y() + Math.sin(angle) * at, SMALL_NUMBER, GREY,
                ScreenDrawing.Align.CENTRE);
        }
        Sky sky = Sky.on(desk.at(Function.ALTITUDE));
        double first = Math.ceil(flight.lowest() / HEIGHT_NUMBER) * HEIGHT_NUMBER;
        for (double height = first; height <= flight.highest(); height += HEIGHT_NUMBER) {
            text(font, pose, buffers, String.valueOf(Math.round(height)), sky.x1() - NUMBER_GAP, sky.up(flight.heightShare(height)), SMALL_NUMBER,
                HEIGHT_NUMBERS, ScreenDrawing.Align.RIGHT);
        }
        if (!flight.on()) {
            return;
        }
        boolean speedGhost = ghost != null && ghost.function() == Function.SPEED;
        boolean headingGhost = ghost != null && ghost.function() == Function.HEADING;
        boolean heightGhost = ghost != null && ghost.function() == Function.ALTITUDE;
        Window speedWindow = Window.speed(speed);
        double speedShown = speedGhost ? ghost.value() : flight.speed();
        text(font, pose, buffers, String.valueOf(Math.round(speedShown)), speedWindow.x(), speedWindow.y(), NUMBER, speedGhost ? WHITE : MAGENTA,
            ScreenDrawing.Align.CENTRE);
        Window heading = Window.heading(desk.at(Function.HEADING));
        int steering = headingGhost ? WHITE : flight.lateral() == Lateral.HEADING ? CYAN : GREY;
        text(font, pose, buffers, bearing(headingGhost ? ghost.value() : flight.bearing()), heading.x(), heading.y(), NUMBER, steering,
            ScreenDrawing.Align.CENTRE);
        Window height = Window.height(sky);
        double heightShown = heightGhost ? ghost.value() : flight.altitude();
        text(font, pose, buffers, String.valueOf(Math.round(heightShown)), height.x(), height.y(), NUMBER, heightGhost ? WHITE : GREEN,
            ScreenDrawing.Align.CENTRE);
    }

    private static String bearing(double bearing) {
        return String.format(Locale.ROOT, "%03d°", Math.round(bearing));
    }

    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, String text, double x, double y, float size, int colour,
                             ScreenDrawing.Align align) {
        ScreenDrawing.text(font, pose, buffers, Component.literal(text), x, y, NUMBERS, size, colour, align);
    }

    private static void window(VertexConsumer shapes, Matrix4f matrix, Window window) {
        double half = WINDOW_HEIGHT / 2;
        double x0 = window.x() - window.width() / 2;
        double x1 = window.x() + window.width() / 2;
        ScreenDrawing.rect(shapes, matrix, x0 - WINDOW_FRAME, window.y() - half - WINDOW_FRAME, x1 + WINDOW_FRAME, window.y() + half + WINDOW_FRAME, WINDOW,
            WINDOW_EDGE);
        ScreenDrawing.rect(shapes, matrix, x0, window.y() - half, x1, window.y() + half, WINDOW + LAYER, WINDOW_GLASS);
    }

    private static void arc(VertexConsumer shapes, Matrix4f matrix, Dial dial, double radius, int from, int to, int colour) {
        int pieces = Math.max(2, (to - from) / 2);
        for (int k = 0; k < pieces; k++) {
            double a0 = dial.angle(Flight.speedShare(from + (double) (to - from) * k / pieces));
            double a1 = dial.angle(Flight.speedShare(from + (double) (to - from) * (k + 1) / pieces));
            ScreenDrawing.line(shapes, matrix, dial.x() + Math.cos(a0) * radius, dial.y() + Math.sin(a0) * radius, dial.x() + Math.cos(a1) * radius,
                dial.y() + Math.sin(a1) * radius, SCALE, (float) (dial.radius() * BAND), colour);
        }
    }

    private static void spoke(VertexConsumer shapes, Matrix4f matrix, Dial dial, double share, double from, double to, float z, double width, int colour) {
        double angle = dial.angle(share);
        double r = dial.radius();
        ScreenDrawing.line(shapes, matrix, dial.x() + Math.cos(angle) * r * from, dial.y() + Math.sin(angle) * r * from, dial.x() + Math.cos(angle) * r * to,
            dial.y() + Math.sin(angle) * r * to, z, (float) (r * width), colour);
    }

    private static void bug(VertexConsumer shapes, Matrix4f matrix, Dial dial, double share, float z, int colour) {
        double angle = dial.angle(share);
        double r = dial.radius();
        double tipX = dial.x() + Math.cos(angle) * r;
        double tipY = dial.y() + Math.sin(angle) * r;
        double outX = dial.x() + Math.cos(angle) * r * (1 + BUG);
        double outY = dial.y() + Math.sin(angle) * r * (1 + BUG);
        double sideX = -Math.sin(angle) * r * BUG * 0.7;
        double sideY = Math.cos(angle) * r * BUG * 0.7;
        triangle(shapes, matrix, tipX, tipY, outX - sideX, outY - sideY, outX + sideX, outY + sideY, z, colour);
    }

    private static void halfDisc(VertexConsumer shapes, Matrix4f matrix, Fan fan, int colour) {
        for (int k = 0; k < ROUND / 2; k++) {
            double a0 = Math.PI * k / (ROUND / 2);
            double a1 = Math.PI * (k + 1) / (ROUND / 2);
            triangle(shapes, matrix, fan.x(), fan.y(), fan.x() + Math.cos(a0) * fan.radius(), fan.y() + Math.sin(a0) * fan.radius(),
                fan.x() + Math.cos(a1) * fan.radius(), fan.y() + Math.sin(a1) * fan.radius(), GLASS_LAYER, colour);
        }
    }

    private static void fanLine(VertexConsumer shapes, Matrix4f matrix, Fan fan, double turn, double from, double to, double width, int colour) {
        double r = fan.radius();
        ScreenDrawing.line(shapes, matrix, fan.x() + sin(turn) * r * from, fan.y() + cos(turn) * r * from, fan.x() + sin(turn) * r * to,
            fan.y() + cos(turn) * r * to, MARKS, (float) width, colour);
    }

    private static void fanMark(VertexConsumer shapes, Matrix4f matrix, Fan fan, double turn, double at, double size, int colour) {
        double r = fan.radius();
        double x = fan.x() + sin(turn) * r * at;
        double y = fan.y() + cos(turn) * r * at;
        double s = r * size;
        triangle(shapes, matrix, x + sin(turn) * s, y + cos(turn) * s, x - cos(turn) * s * 0.5, y + sin(turn) * s * 0.5, x + cos(turn) * s * 0.5,
            y - sin(turn) * s * 0.5, LINES, colour);
    }

    private static void fanBug(VertexConsumer shapes, Matrix4f matrix, Fan fan, double turn, float z, int colour) {
        ScreenDrawing.disc(shapes, matrix, fan.x() + sin(turn) * fan.radius(), fan.y() + cos(turn) * fan.radius(), fan.radius() * FAN_BUG, ROUND / 3, z,
            colour);
    }

    private static void path(VertexConsumer shapes, Matrix4f matrix, Fan fan, double turn) {
        double r = fan.radius();
        double startY = fan.y() + r * FAN_AIRLINER;
        double bendY = fan.y() + r * PATH_BEND;
        double endX = fan.x() + sin(turn) * r * PATH_END;
        double endY = fan.y() + cos(turn) * r * PATH_END;
        for (int k = 0; k < PATH_PIECES; k++) {
            double t0 = (double) k / PATH_PIECES;
            double t1 = (double) (k + 1) / PATH_PIECES;
            ScreenDrawing.line(shapes, matrix, CockpitKeys.curve(fan.x(), fan.x(), endX, t0), CockpitKeys.curve(startY, bendY, endY, t0), CockpitKeys.curve(fan.x(), fan.x(), endX, t1),
                CockpitKeys.curve(startY, bendY, endY, t1), LINES, (float) (r * PATH_WIDTH), MAGENTA);
        }
    }

    private static void dotted(VertexConsumer shapes, Matrix4f matrix, double x0, double y0, double x1, double y1, int colour) {
        double length = Math.hypot(x1 - x0, y1 - y0);
        int dots = (int) (length / DOTS);
        for (int k = 0; k < dots; k++) {
            double t0 = k * DOTS / length;
            double t1 = (k + DOT) * DOTS / length;
            ScreenDrawing.line(shapes, matrix, Mth.lerp(t0, x0, x1), Mth.lerp(t0, y0, y1), Mth.lerp(t1, x0, x1), Mth.lerp(t1, y0, y1), MARKS,
                (float) DOT_WIDTH, colour);
        }
    }

    private static void gradient(VertexConsumer shapes, Matrix4f matrix, double x0, double y0, double x1, double y1, float z, int bottom, int top) {
        ScreenDrawing.vertex(shapes, matrix, x0, y0, z, bottom);
        ScreenDrawing.vertex(shapes, matrix, x1, y0, z, bottom);
        ScreenDrawing.vertex(shapes, matrix, x1, y1, z, top);
        ScreenDrawing.vertex(shapes, matrix, x0, y1, z, top);
    }

    private static void triangle(VertexConsumer shapes, Matrix4f matrix, double ax, double ay, double bx, double by, double cx, double cy, float z, int colour) {
        ScreenDrawing.vertex(shapes, matrix, ax, ay, z, colour);
        ScreenDrawing.vertex(shapes, matrix, bx, by, z, colour);
        ScreenDrawing.vertex(shapes, matrix, cx, cy, z, colour);
        ScreenDrawing.vertex(shapes, matrix, cx, cy, z, colour);
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    private static double cos(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }
}
