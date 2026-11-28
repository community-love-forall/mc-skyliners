package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.CockpitDisplayBlockEntity.Link;
import dev.skyliners.block.CockpitKeys;
import dev.skyliners.block.CockpitKeys.Function;
import dev.skyliners.block.CockpitKeys.Key;
import dev.skyliners.block.CockpitKeys.Taxi;
import dev.skyliners.block.TillerBlock;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

final class TillerArt {
    private static final float LAYER = 0.002F;
    private static final float TARMAC_LAYER = LAYER;
    private static final float GRASS_LAYER = 3 * LAYER;
    private static final float FAINT = 4 * LAYER;
    private static final float SET = 5 * LAYER;
    private static final float POINTED = 6 * LAYER;
    private static final float DASHES = 7 * LAYER;
    private static final float NOSE_LAYER = 8 * LAYER;
    private static final float TYRE_LAYER = 9 * LAYER;
    private static final double GRASS_WIDTH = 0.05;
    private static final double SET_WIDTH = 0.024;
    private static final double FAINT_WIDTH = 0.012;
    private static final double STRAIGHT_WIDTH = 0.016;
    private static final double FAINT_DASH = 0.035;
    private static final double FAINT_GAP = 0.025;
    private static final double RUN_DASH = 0.03;
    private static final double RUN_GAP = 0.05;
    private static final double RUN_SCALE = 0.02;
    private static final double ROLLING = 0.3;
    private static final double TAXI_FASTEST = 25;
    private static final double RUN_WIDTH = 0.5;
    private static final float PULSE_PERIOD = 1200;
    private static final double NOSE_HALF = 0.08;
    private static final double NOSE_TIP = 0.17;
    private static final double TYRE_HALF_WIDTH = 0.016;
    private static final double TYRE_HALF_LENGTH = 0.03;
    private static final double WHEEL_TURN = 0.6;
    private static final double HOME_DOT = 0.016;
    private static final double HOME_DOT_ALONG = 0.25;
    private static final int ROUND = 16;

    private static final int TARMAC = 0xFF2B2F35;
    private static final int GRASS = 0xFF3F7D3A;
    private static final int YELLOW = 0xFFF2C830;
    private static final int FAINT_YELLOW = 0x70F2C830;
    private static final int POINTED_YELLOW = 0xC0FFE680;
    private static final int RUNNING = 0xCCFFFFFF;
    private static final int NOSE = 0xFFE8ECF0;
    private static final int TYRE = 0xFF15171B;
    private static final int HOME = AutopilotScreenRenderer.GREEN;

    private TillerArt() {
    }

    static void draw(CockpitDisplayBlockEntity display, Level level, MultiBufferSource buffers, Matrix4f matrix, float partialTick,
                     @Nullable CockpitDisplayRenderer.Pointer pointer) {
        CockpitKeys.Keys keys = display.slopeKeys();
        Key key = keys.list().stream().filter(each -> each.function() == Function.TILLER).findFirst().orElse(null);
        if (key == null) {
            return;
        }
        Box box = key.box();
        Taxi taxi = Taxi.on(box);
        int steer = steer(display, level);
        boolean looked = key.equals(CockpitDisplayRenderer.Pointer.key(pointer, true, keys));
        Integer pointed = looked ? taxi.steer(pointer.across(), pointer.up()) : null;
        SableClient.Attitude attitude = SableClient.attitude(display, display.facing().getOpposite(), partialTick);
        double speed = attitude == null ? 0 : attitude.airspeed();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        TouchPanelArt.tile(shapes, matrix, key.tile(), TARMAC, new TouchPanelArt.Look(looked, false, true), TARMAC_LAYER);
        ScreenDrawing.rect(shapes, matrix, box.x0(), box.y0(), box.x0() + GRASS_WIDTH, box.y1(), GRASS_LAYER, GRASS);
        ScreenDrawing.rect(shapes, matrix, box.x1() - GRASS_WIDTH, box.y0(), box.x1(), box.y1(), GRASS_LAYER, GRASS);
        boolean rolling = Math.abs(speed) > ROLLING && Math.abs(speed) < TAXI_FASTEST;
        for (int each : TillerBlock.STEER.getPossibleValues()) {
            faint(shapes, matrix, taxi, each, steer, rolling);
        }
        line(shapes, matrix, taxi, steer, SET_WIDTH, SET, YELLOW);
        if (pointed != null && pointed != steer) {
            line(shapes, matrix, taxi, pointed, SET_WIDTH, POINTED, POINTED_YELLOW);
        }
        if (rolling) {
            running(shapes, matrix, taxi, steer, speed);
        }
        nose(shapes, matrix, taxi, box);
        tyre(shapes, matrix, taxi, steer);
        if (steer == TillerBlock.CENTRE) {
            double[] foot = taxi.point(TillerBlock.CENTRE, HOME_DOT_ALONG);
            ScreenDrawing.disc(shapes, matrix, foot[0], foot[1], HOME_DOT, ROUND, TYRE_LAYER, HOME);
        }
    }

    private static int steer(CockpitDisplayBlockEntity display, Level level) {
        BlockPos at = display.linked(Link.TILLER);
        BlockState tiller = at == null ? null : level.getBlockState(at);
        return tiller != null && tiller.hasProperty(TillerBlock.STEER) ? tiller.getValue(TillerBlock.STEER) : TillerBlock.CENTRE;
    }

    private static void faint(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, int line, int steer, boolean rolling) {
        if (line == steer) {
            return;
        }
        boolean straight = line == TillerBlock.CENTRE;
        int colour = FAINT_YELLOW;
        if (straight && rolling) {
            colour = PanelArt.blend(FAINT_YELLOW, YELLOW, PanelArt.pulse(PULSE_PERIOD));
        }
        dashed(shapes, matrix, taxi, line, 0, FAINT_DASH, FAINT_GAP, straight ? STRAIGHT_WIDTH : FAINT_WIDTH, FAINT, colour);
    }

    private static void line(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, int line, double width, float z, int colour) {
        for (int k = 0; k < Taxi.PIECES; k++) {
            double[] from = taxi.point(line, (double) k / Taxi.PIECES);
            double[] to = taxi.point(line, (double) (k + 1) / Taxi.PIECES);
            ScreenDrawing.line(shapes, matrix, from[0], from[1], to[0], to[1], z, (float) width, colour);
        }
    }

    private static void running(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, int steer, double speed) {
        double travelled = Util.getMillis() / 1000.0 * speed * RUN_SCALE;
        dashed(shapes, matrix, taxi, steer, travelled, RUN_DASH, RUN_GAP, SET_WIDTH * RUN_WIDTH, DASHES, RUNNING);
    }

    private static void dashed(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, int line, double offset, double dash, double gap, double width, float z,
                               int colour) {
        double period = dash + gap;
        double along = 0;
        double[] from = taxi.point(line, 0);
        for (int k = 1; k <= Taxi.PIECES; k++) {
            double[] to = taxi.point(line, (double) k / Taxi.PIECES);
            double length = Math.hypot(to[0] - from[0], to[1] - from[1]);
            if (Mth.positiveModulo(along + length / 2 - offset, period) < dash) {
                ScreenDrawing.line(shapes, matrix, from[0], from[1], to[0], to[1], z, (float) width, colour);
            }
            along += length;
            from = to;
        }
    }

    private static void nose(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, Box box) {
        double tipY = box.y0() + NOSE_TIP;
        double roundY = tipY - NOSE_HALF;
        ScreenDrawing.rect(shapes, matrix, taxi.x() - NOSE_HALF, box.y0(), taxi.x() + NOSE_HALF, roundY, NOSE_LAYER, NOSE);
        for (int k = 0; k < ROUND; k++) {
            double a0 = Math.PI * k / ROUND;
            double a1 = Math.PI * (k + 1) / ROUND;
            triangle(shapes, matrix, taxi.x(), roundY, taxi.x() + Math.cos(a0) * NOSE_HALF, roundY + Math.sin(a0) * NOSE_HALF,
                taxi.x() + Math.cos(a1) * NOSE_HALF, roundY + Math.sin(a1) * NOSE_HALF, NOSE_LAYER, NOSE);
        }
    }

    private static void tyre(VertexConsumer shapes, Matrix4f matrix, Taxi taxi, int steer) {
        double turn = Math.toRadians(Taxi.bend(steer) * WHEEL_TURN);
        double alongX = Math.sin(turn) * TYRE_HALF_LENGTH;
        double alongY = Math.cos(turn) * TYRE_HALF_LENGTH;
        double acrossX = Math.cos(turn) * TYRE_HALF_WIDTH;
        double acrossY = -Math.sin(turn) * TYRE_HALF_WIDTH;
        double x = taxi.x();
        double y = taxi.y();
        ScreenDrawing.vertex(shapes, matrix, x - alongX - acrossX, y - alongY - acrossY, TYRE_LAYER, TYRE);
        ScreenDrawing.vertex(shapes, matrix, x - alongX + acrossX, y - alongY + acrossY, TYRE_LAYER, TYRE);
        ScreenDrawing.vertex(shapes, matrix, x + alongX + acrossX, y + alongY + acrossY, TYRE_LAYER, TYRE);
        ScreenDrawing.vertex(shapes, matrix, x + alongX - acrossX, y + alongY - acrossY, TYRE_LAYER, TYRE);
    }

    private static void triangle(VertexConsumer shapes, Matrix4f matrix, double ax, double ay, double bx, double by, double cx, double cy, float z, int colour) {
        ScreenDrawing.vertex(shapes, matrix, ax, ay, z, colour);
        ScreenDrawing.vertex(shapes, matrix, bx, by, z, colour);
        ScreenDrawing.vertex(shapes, matrix, cx, cy, z, colour);
        ScreenDrawing.vertex(shapes, matrix, cx, cy, z, colour);
    }
}
