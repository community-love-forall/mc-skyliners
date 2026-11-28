package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.autopilot.FreighterClimbBoost;
import dev.skyliners.autopilot.FreighterFlight;
import dev.skyliners.autopilot.FreighterSlam;
import dev.skyliners.autopilot.FreighterSpin;
import dev.skyliners.console.ConsoleBlockEntity;
import dev.skyliners.console.ConsoleKind;
import dev.skyliners.spaceweather.SpaceWeather;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

final class ConsoleArt {
    private static final RenderType SHAPES = RenderType.create(Skyliners.MOD_ID + "_console_shapes", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(RenderStateShard.NO_TEXTURE)
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false));
    private static final RenderType CONTROLS = RenderType.create(Skyliners.MOD_ID + "_console_controls", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, true, false, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(FlatQuads.WHITE, false, false))
            .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setOverlayState(RenderStateShard.OVERLAY)
            .createCompositeState(true));
    private static final float LAYER = 0.002F;
    private static final double FIGURE_SHARE = 0.3;
    private static final double FONT_HEIGHT = 8;
    private static final int GLASS = 0xFF050D0A;
    private static final int GLASS_EDGE = 0xFF0E2219;
    private static final int GREEN = 0xFF4CF08A;
    private static final int GREEN_DIM = 0xFF17402A;
    private static final int AMBER = 0xFFFFB238;
    private static final int RED = 0xFFFF4A3A;
    private static final int CYAN = 0xFF56D8FF;
    private static final int ORANGE = 0xFFFF8A1E;
    private static final int UNLIT = 0xFF20262B;
    private static final int[] LAMP_COLOURS = {GREEN, AMBER, CYAN, RED, GREEN, AMBER, CYAN};
    private static final int LAMPS = 7;
    private static final double LAMP_IN = 0.05;
    private static final double LAMP = 0.018;
    private static final int BLINK = 9;
    private static final int STANDBY_BLINK = 30;
    private static final int HELD_FLASH = 10;
    private static final int STANDBY_PULSE = 60;
    private static final float SWEEP_PER_TICK = 6;
    private static final int TRAIL = 24;
    private static final float TRAIL_STEP = 3;
    static final double SCOPE_NEAR = 48;
    private static final float FAULT_FLASH = 6;
    private static final double SCOPE_FAR = 2000;
    private static final int PING_TICKS = 20;
    private static final int PRESSED_TICKS = 6;
    private static final float PUSH = 0.03F;
    private static final double SPEED_FULL = 40;
    private static final double CLIMB_FULL = 6;
    private static final double HEIGHT_FULL = 320;
    private static final double SEA = 62;
    private static final float BAT_LENGTH = 0.09F;
    private static final float BAT_HALF = 0.012F;
    private static final float BAT_LEAN = 32;
    private static final int CHROME = 0xFFB4BCC4;
    private static final int PLATE = 0xFF1B1E22;
    private static final int KNOB = 0xFF26292D;
    private static final int KNOB_MARK = 0xFFE8ECEF;
    private static final int HAZARD_YELLOW = 0xFFF2C01A;
    private static final int HAZARD_BLACK = 0xFF1C1D20;
    private static final int BUTTON_SIDES = 20;
    private static final int JUMP_WHITE = 0xFFEAF6FF;
    private static final int JUMP_BLUE = 0xFF1C4CA8;
    private static final int JUMP_DARK = 0xFF233040;
    private static final int JUMP_STREAKS = 16;
    private static final float JUMP_STREAK_SPEED = 0.06F;
    private static final int CLIMB_DARK = 0xFF3A2C20;
    private static final int CLIMB_DASHES = 6;
    private static final float CLIMB_DASH_SPEED = 0.08F;
    private static final int SLAM_DARK = 0xFF3A2222;
    private static final int VIOLET = 0xFFB46CF0;
    private static final int SPIN_DARK = 0xFF2E2440;
    private static final int SPIN_SEGMENTS = 12;
    private static final int SPIN_LIT = 4;
    private static final float SPIN_CHASE_SPEED = 0.6F;

    private ConsoleArt() {
    }

    record Readings(boolean powered, double speed, double height, double climb, double heading, double lift, double mains,
                    FreighterFlight.BoostShown boost, FreighterFlight.JumpShown jump, FreighterClimbBoost.Shown climbBoost,
                    FreighterSlam.Stage slam, FreighterSpin.Stage spin, boolean freighter, float ticks,
                    float sinceTouched, int toggles,
                    List<Blip> blips, @Nullable String heldBy) {
    }

    record Blip(double bearing, double distance, Mark mark) {
    }

    enum Mark {
        SOMEONE, PIN, FAULT
    }

    static void screen(ConsoleKind kind, PoseStack pose, MultiBufferSource buffers, double width, double height, Readings readings) {
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = shapes(buffers);
        double half = width / 2;
        ScreenDrawing.rect(shapes, matrix, -half, 0, half, height, LAYER, GLASS_EDGE);
        ScreenDrawing.rect(shapes, matrix, -half + LAYER, LAYER, half - LAYER, height - LAYER, 2 * LAYER, GLASS);
        if (!readings.powered() && kind != ConsoleKind.SCANNER && kind != ConsoleKind.SWITCHES) {
            standby(buffers, matrix, height, readings);
            return;
        }
        if (kind == ConsoleKind.SCANNER && readings.heldBy() != null) {
            held(buffers, matrix, height, readings);
            return;
        }
        if (readings.freighter() && SpaceWeatherHud.screensFlicker()) {
            return;
        }
        SpaceWeather.Kind weather = readings.freighter() ? SpaceWeatherSky.blowing() : null;
        if (kind == ConsoleKind.SCANNER && weather != null) {
            spaceWeather(buffers, matrix, height, readings, weather);
            return;
        }
        switch (kind) {
            case READOUTS -> readouts(pose, buffers, width, height, readings);
            case SCANNER -> scope(buffers, matrix, width, height, readings);
            case ENGINES -> gauges(buffers, matrix, width, height, readings);
            case SWITCHES -> annunciators(buffers, matrix, width, height, readings);
            case BOOST -> boostScreen(buffers, matrix, width, height, readings);
            case JUMP -> jumpScreen(buffers, matrix, width, height, readings);
            case CLIMB -> climbScreen(buffers, matrix, width, height, readings);
            case SLAM -> slamScreen(buffers, matrix, width, height, readings);
            case SPIN -> spinScreen(buffers, matrix, width, height, readings);
        }
    }

    private static void held(MultiBufferSource buffers, Matrix4f matrix, double height, Readings readings) {
        boolean lit = (int) (readings.ticks() / HELD_FLASH) % 2 == 0;
        ScreenDrawing.picture(buffers, matrix, icon("held_" + readings.heldBy()), 0, height / 2, height * 0.4, 3 * LAYER, lit ? AMBER : fade(AMBER, 0.35F));
    }

    private static void spaceWeather(MultiBufferSource buffers, Matrix4f matrix, double height, Readings readings, SpaceWeather.Kind weather) {
        boolean lit = (int) (readings.ticks() / HELD_FLASH) % 2 == 0;
        int colour = SpaceWeatherHud.colour(weather);
        ScreenDrawing.picture(buffers, matrix, icon(SpaceWeatherHud.picture(weather)), 0, height / 2, height * 0.4, 3 * LAYER, lit ? colour : fade(colour, 0.35F));
    }

    private static void standby(MultiBufferSource buffers, Matrix4f matrix, double height, Readings readings) {
        float pulse = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * (readings.ticks() % STANDBY_PULSE) / STANDBY_PULSE);
        ScreenDrawing.picture(buffers, matrix, icon("power"), 0, height / 2, height * 0.3, 3 * LAYER, fade(AMBER, 0.3F + 0.6F * pulse));
    }

    private static void readouts(PoseStack pose, MultiBufferSource buffers, double width, double height, Readings readings) {
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = shapes(buffers);
        double cellW = width / 2;
        double cellH = height / 2;
        bar(shapes, matrix, -cellW, cellH, cellW, cellH, readings.speed() / SPEED_FULL, GREEN);
        bar(shapes, matrix, 0, cellH, cellW, cellH, (readings.height() - SEA) / HEIGHT_FULL, CYAN);
        double climb = readings.climb() / CLIMB_FULL;
        bar(shapes, matrix, -cellW, 0, cellW, cellH, Math.abs(climb), climb >= 0 ? GREEN : AMBER);
        compass(shapes, matrix, cellW / 2, cellH * 0.55, Math.min(cellW, cellH) * 0.32, readings.heading());
        double icon = cellH * 0.22;
        ScreenDrawing.picture(buffers, matrix, icon("speed"), -cellW * 0.72, cellH * 1.62, icon, 3 * LAYER, GREEN);
        ScreenDrawing.picture(buffers, matrix, icon("height"), cellW * 0.28, cellH * 1.62, icon, 3 * LAYER, CYAN);
        climbArrow(buffers, pose, -cellW * 0.72, cellH * 0.62, icon, climb);
        Font font = Minecraft.getInstance().font;
        float size = (float) (cellH * FIGURE_SHARE / FONT_HEIGHT);
        ScreenDrawing.text(font, pose, buffers, figure(readings.speed()), -cellW * 0.12, cellH * 1.62, 4 * LAYER, size, GREEN, ScreenDrawing.Align.RIGHT);
        ScreenDrawing.text(font, pose, buffers, figure(readings.height()), cellW * 0.88, cellH * 1.62, 4 * LAYER, size, CYAN, ScreenDrawing.Align.RIGHT);
        ScreenDrawing.text(font, pose, buffers, figure(readings.climb()), -cellW * 0.12, cellH * 0.62, 4 * LAYER, size, climb >= 0 ? GREEN : AMBER,
            ScreenDrawing.Align.RIGHT);
    }

    private static void bar(VertexConsumer shapes, Matrix4f matrix, double left, double bottom, double cellW, double cellH, double share, int colour) {
        double inset = cellW * 0.12;
        double barBottom = bottom + cellH * 0.14;
        double barTop = bottom + cellH * 0.26;
        double length = cellW - 2 * inset;
        ScreenDrawing.rect(shapes, matrix, left + inset, barBottom, left + inset + length, barTop, 3 * LAYER, GREEN_DIM);
        double filled = length * Mth.clamp(share, 0, 1);
        ScreenDrawing.rect(shapes, matrix, left + inset, barBottom, left + inset + filled, barTop, 4 * LAYER, colour);
    }

    private static void compass(VertexConsumer shapes, Matrix4f matrix, double x, double y, double radius, double heading) {
        ScreenDrawing.disc(shapes, matrix, x, y, radius, BUTTON_SIDES, 3 * LAYER, GREEN_DIM);
        ScreenDrawing.disc(shapes, matrix, x, y, radius * 0.82, BUTTON_SIDES, 4 * LAYER, GLASS);
        double north = Math.toRadians(-heading);
        ScreenDrawing.disc(shapes, matrix, x + Math.sin(north) * radius * 0.9, y + Math.cos(north) * radius * 0.9, radius * 0.16, 8, 5 * LAYER, RED);
        ScreenDrawing.line(shapes, matrix, x, y, x, y + radius * 0.75, 5 * LAYER, (float) (radius * 0.14), GREEN);
    }

    private static void climbArrow(MultiBufferSource buffers, PoseStack pose, double x, double y, double half, double climb) {
        pose.pushPose();
        pose.translate(x, y, 0);
        if (climb < 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(180));
        }
        ScreenDrawing.picture(buffers, pose.last().pose(), icon("climb"), 0, 0, half, 3 * LAYER, climb >= 0 ? GREEN : AMBER);
        pose.popPose();
    }

    private static Component figure(double value) {
        return Component.literal(String.format(Locale.ROOT, "%d", Math.round(value)));
    }

    private static void scope(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        double radius = Math.min(width, height) / 2 * 0.9;
        double y = height / 2;
        ScreenDrawing.disc(shapes, matrix, 0, y, radius, 32, 3 * LAYER, GREEN_DIM);
        ScreenDrawing.disc(shapes, matrix, 0, y, radius * 0.95, 32, 4 * LAYER, GLASS);
        ScreenDrawing.disc(shapes, matrix, 0, y, radius * 0.67, 32, 5 * LAYER, GREEN_DIM);
        ScreenDrawing.disc(shapes, matrix, 0, y, radius * 0.64, 32, 6 * LAYER, GLASS);
        ScreenDrawing.disc(shapes, matrix, 0, y, radius * 0.34, 32, 7 * LAYER, GREEN_DIM);
        ScreenDrawing.disc(shapes, matrix, 0, y, radius * 0.31, 32, 8 * LAYER, GLASS);
        float line = (float) (radius * 0.02);
        ScreenDrawing.line(shapes, matrix, -radius, y, radius, y, 9 * LAYER, line, GREEN_DIM);
        ScreenDrawing.line(shapes, matrix, 0, y - radius, 0, y + radius, 9 * LAYER, line, GREEN_DIM);
        float beam = (readings.ticks() * SWEEP_PER_TICK) % 360;
        for (int step = TRAIL; step >= 0; step--) {
            double angle = Math.toRadians(beam - step * TRAIL_STEP);
            int colour = fade(GREEN, 1 - (float) step / TRAIL);
            ScreenDrawing.line(shapes, matrix, 0, y, Math.sin(angle) * radius * 0.95, y + Math.cos(angle) * radius * 0.95, 10 * LAYER,
                (float) (radius * 0.05), colour);
        }
        for (Blip blip : readings.blips()) {
            blip(shapes, matrix, y, radius, beam, blip, readings.ticks());
        }
        if (readings.blips().stream().anyMatch(blip -> blip.mark() == Mark.FAULT) && faultLit(readings.ticks())) {
            warning(shapes, matrix, -width / 2 + height * 0.16, height * 0.82, height * 0.11);
        }
        ping(shapes, matrix, y, radius, readings.sinceTouched());
    }

    private static void blip(VertexConsumer shapes, Matrix4f matrix, double y, double radius, float beam, Blip blip, float ticks) {
        boolean pin = blip.mark() == Mark.PIN;
        double out = pin ? Math.min(1, Math.log1p(blip.distance()) / Math.log1p(SCOPE_FAR)) : Math.min(1, blip.distance() / SCOPE_NEAR);
        double angle = Math.toRadians(blip.bearing());
        double x = Math.sin(angle) * out * radius * 0.92;
        double up = y + Math.cos(angle) * out * radius * 0.92;
        if (blip.mark() == Mark.FAULT) {
            if (faultLit(ticks)) {
                warning(shapes, matrix, x, up, radius * 0.13);
            }
            return;
        }
        if (pin) {
            float pulse = 0.6F + 0.4F * Mth.sin(ticks * 0.3F);
            ScreenDrawing.disc(shapes, matrix, x, up, radius * 0.09, 4, 12 * LAYER, fade(AMBER, pulse));
            return;
        }
        float since = (float) Mth.positiveModulo(beam - blip.bearing(), 360) / 360;
        ScreenDrawing.disc(shapes, matrix, x, up, radius * 0.05, 8, 11 * LAYER, fade(GREEN, 1 - since * 0.8F));
    }

    private static boolean faultLit(float ticks) {
        return (int) (ticks / FAULT_FLASH) % 2 == 0;
    }

    private static void warning(VertexConsumer shapes, Matrix4f matrix, double x, double y, double size) {
        double bottom = y - size * 0.8;
        ScreenDrawing.vertex(shapes, matrix, x - size, bottom, 14 * LAYER, RED);
        ScreenDrawing.vertex(shapes, matrix, x + size, bottom, 14 * LAYER, RED);
        ScreenDrawing.vertex(shapes, matrix, x, y + size, 14 * LAYER, RED);
        ScreenDrawing.vertex(shapes, matrix, x, y + size, 14 * LAYER, RED);
        ScreenDrawing.rect(shapes, matrix, x - size * 0.1, y - size * 0.25, x + size * 0.1, y + size * 0.5, 15 * LAYER, AMBER);
        ScreenDrawing.rect(shapes, matrix, x - size * 0.1, y - size * 0.6, x + size * 0.1, y - size * 0.4, 15 * LAYER, AMBER);
    }

    private static void ping(VertexConsumer shapes, Matrix4f matrix, double y, double radius, float since) {
        if (since < 0 || since > PING_TICKS) {
            return;
        }
        double reach = radius * since / PING_TICKS;
        int colour = fade(GREEN, 1 - since / PING_TICKS);
        int pieces = 32;
        for (int piece = 0; piece < pieces; piece++) {
            double a = Mth.TWO_PI * piece / pieces;
            double b = Mth.TWO_PI * (piece + 1) / pieces;
            ScreenDrawing.line(shapes, matrix, Math.sin(a) * reach, y + Math.cos(a) * reach, Math.sin(b) * reach, y + Math.cos(b) * reach,
                13 * LAYER, (float) (radius * 0.04), colour);
        }
    }

    private static void gauges(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        double slot = width / 3;
        FreighterFlight.BoostShown boost = readings.boost();
        double boostFill = switch (boost.stage()) {
            case READY -> 1;
            case FIRING -> boost.left();
            case RESTING -> 1 - boost.left();
        };
        int boostColour = switch (boost.stage()) {
            case READY -> GREEN;
            case FIRING -> fade(ORANGE, 0.6F + 0.4F * Mth.sin(readings.ticks()));
            case RESTING -> RED;
        };
        gauge(shapes, matrix, -slot, height, slot, readings.lift(), CYAN);
        gauge(shapes, matrix, 0, height, slot, readings.mains(), AMBER);
        gauge(shapes, matrix, slot, height, slot, readings.freighter() ? boostFill : 0, boostColour);
        double icon = height * 0.13;
        ScreenDrawing.picture(buffers, matrix, icon("lift"), -slot, height * 0.15, icon, 3 * LAYER, CYAN);
        ScreenDrawing.picture(buffers, matrix, icon("mains"), 0, height * 0.15, icon, 3 * LAYER, AMBER);
        ScreenDrawing.picture(buffers, matrix, icon("boost"), slot, height * 0.15, icon, 3 * LAYER, boostColour);
    }

    private static void gauge(VertexConsumer shapes, Matrix4f matrix, double x, double height, double slot, double share, int colour) {
        double half = slot * 0.18;
        double bottom = height * 0.32;
        double top = height * 0.92;
        ScreenDrawing.rect(shapes, matrix, x - half, bottom, x + half, top, 3 * LAYER, GREEN_DIM);
        ScreenDrawing.rect(shapes, matrix, x - half, bottom, x + half, bottom + (top - bottom) * Mth.clamp(share, 0, 1), 4 * LAYER, colour);
        for (int tick = 1; tick < 4; tick++) {
            double at = bottom + (top - bottom) * tick / 4;
            ScreenDrawing.rect(shapes, matrix, x + half, at - half * 0.1, x + half * 1.6, at + half * 0.1, 3 * LAYER, GREEN_DIM);
        }
    }

    private static void annunciators(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        int columns = ConsoleKind.SWITCHES.controls();
        double cellW = width / columns;
        for (int column = 0; column < columns; column++) {
            double left = -width / 2 + column * cellW;
            boolean up = (readings.toggles() & 1 << column) != 0;
            square(shapes, matrix, left, height * 0.55, cellW, height * 0.38, up ? LAMP_COLOURS[column] : UNLIT);
            boolean blinking = readings.powered() && ((int) (readings.ticks() / (BLINK + column * 3)) + column) % 2 == 0;
            square(shapes, matrix, left, height * 0.1, cellW, height * 0.38, blinking ? LAMP_COLOURS[(column + 2) % LAMP_COLOURS.length] : UNLIT);
        }
    }

    private static void square(VertexConsumer shapes, Matrix4f matrix, double left, double bottom, double cellW, double cellH, int colour) {
        double inset = cellW * 0.12;
        ScreenDrawing.rect(shapes, matrix, left + inset, bottom, left + cellW - inset, bottom + cellH, 3 * LAYER, colour);
    }

    private static void boostScreen(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        FreighterFlight.BoostShown boost = readings.boost();
        double size = Math.min(width, height) * 0.3;
        double y = height * 0.55;
        int colour = switch (boost.stage()) {
            case READY -> fade(GREEN, 0.75F + 0.25F * Mth.sin(readings.ticks() * 0.1F));
            case FIRING -> (int) readings.ticks() % 4 < 2 ? ORANGE : AMBER;
            case RESTING -> RED;
        };
        if (!readings.freighter()) {
            colour = UNLIT;
        }
        if (boost.stage() == FreighterFlight.BoostStage.FIRING) {
            double length = width * 0.7 * boost.left();
            ScreenDrawing.rect(shapes, matrix, -length / 2, height * 0.1, length / 2, height * 0.17, 3 * LAYER, ORANGE);
        }
        if (boost.stage() == FreighterFlight.BoostStage.RESTING) {
            restRing(shapes, matrix, y, size * 1.35, 1 - boost.left());
        }
        ScreenDrawing.picture(buffers, matrix, icon("boost"), 0, y, size, 5 * LAYER, colour);
    }

    private static void jumpScreen(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        FreighterFlight.JumpShown jump = readings.jump();
        double size = Math.min(width, height) * 0.28;
        double y = height * 0.5;
        int colour = switch (jump.stage()) {
            case UNAVAILABLE -> UNLIT;
            case READY -> fade(CYAN, 0.7F + 0.3F * Mth.sin(readings.ticks() * 0.15F));
            case SPOOLING -> JUMP_WHITE;
        };
        if (jump.stage() == FreighterFlight.JumpStage.SPOOLING) {
            streaks(shapes, matrix, y, size, jump.spooled(), readings.ticks());
            spoolRing(shapes, matrix, y, size * 1.5, jump.spooled());
        }
        ScreenDrawing.picture(buffers, matrix, icon("jump"), 0, y, size, 5 * LAYER, colour);
    }

    private static void climbScreen(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        FreighterClimbBoost.Shown climb = readings.climbBoost();
        double size = Math.min(width, height) * 0.3;
        double y = height * 0.55;
        if (climb.stage() == FreighterClimbBoost.Stage.FIRING) {
            dashes(shapes, matrix, width, height, readings.ticks(), false);
        }
        if (climb.stage() == FreighterClimbBoost.Stage.RESTING) {
            restRing(shapes, matrix, y, size * 1.35, 1 - climb.left());
        }
        ScreenDrawing.picture(buffers, matrix, icon("climb_boost"), 0, y, size, 5 * LAYER, climbColour(readings));
    }

    private static void slamScreen(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        if (readings.slam() == FreighterSlam.Stage.FIRING) {
            dashes(ScreenDrawing.shapes(buffers), matrix, width, height, readings.ticks(), true);
        }
        double size = Math.min(width, height) * 0.3;
        ScreenDrawing.picture(buffers, matrix, icon("slam_landing"), 0, height * 0.55, size, 5 * LAYER, slamColour(readings));
    }

    private static void spinScreen(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        double size = Math.min(width, height) * 0.28;
        double y = height * 0.5;
        if (readings.spin() == FreighterSpin.Stage.ROLLING) {
            chaseRing(ScreenDrawing.shapes(buffers), matrix, y, size * 1.4, readings.ticks());
        }
        ScreenDrawing.picture(buffers, matrix, icon("spin"), 0, y, size, 5 * LAYER, spinColour(readings));
    }

    private static int spinColour(Readings readings) {
        if (!readings.freighter()) {
            return UNLIT;
        }
        return switch (readings.spin()) {
            case UNAVAILABLE -> SPIN_DARK;
            case READY -> fade(VIOLET, 0.75F + 0.25F * Mth.sin(readings.ticks() * 0.12F)) | 0xFF000000;
            case ROLLING -> (int) readings.ticks() % 4 < 2 ? VIOLET : JUMP_WHITE;
        };
    }

    private static void chaseRing(VertexConsumer shapes, Matrix4f matrix, double y, double radius, float ticks) {
        int lead = (int) (ticks * SPIN_CHASE_SPEED) % SPIN_SEGMENTS;
        for (int segment = 0; segment < SPIN_SEGMENTS; segment++) {
            double a = Mth.TWO_PI * (segment + 0.15) / SPIN_SEGMENTS;
            double b = Mth.TWO_PI * (segment + 0.85) / SPIN_SEGMENTS;
            int behind = Math.floorMod(lead - segment, SPIN_SEGMENTS);
            int colour = behind < SPIN_LIT ? fade(VIOLET, 1 - (float) behind / SPIN_LIT) | 0xFF000000 : UNLIT;
            ScreenDrawing.line(shapes, matrix, Math.sin(a) * radius, y + Math.cos(a) * radius, Math.sin(b) * radius, y + Math.cos(b) * radius,
                4 * LAYER, (float) (radius * 0.1), colour);
        }
    }

    private static int slamColour(Readings readings) {
        if (!readings.freighter()) {
            return UNLIT;
        }
        return switch (readings.slam()) {
            case UNAVAILABLE -> SLAM_DARK;
            case READY -> fade(RED, 0.75F + 0.25F * Mth.sin(readings.ticks() * 0.12F)) | 0xFF000000;
            case FIRING -> (int) readings.ticks() % 4 < 2 ? RED : AMBER;
        };
    }

    private static void dashes(VertexConsumer shapes, Matrix4f matrix, double width, double height, float ticks, boolean down) {
        double length = height * 0.12;
        for (int dash = 0; dash < CLIMB_DASHES; dash++) {
            double side = (dash % 2 == 0 ? -1 : 1) * width * (0.3 + 0.05 * (dash % 3));
            double run = (ticks * CLIMB_DASH_SPEED + dash * 0.29) % 1;
            double bottom = height * 0.1 + (down ? 1 - run : run) * (height * 0.8 - length);
            ScreenDrawing.line(shapes, matrix, side, bottom, side, bottom + length, 4 * LAYER, (float) (width * 0.015), AMBER);
        }
    }

    private static int climbColour(Readings readings) {
        if (!readings.freighter()) {
            return UNLIT;
        }
        return switch (readings.climbBoost().stage()) {
            case UNAVAILABLE -> CLIMB_DARK;
            case READY -> fade(ORANGE, 0.75F + 0.25F * Mth.sin(readings.ticks() * 0.12F)) | 0xFF000000;
            case FIRING -> (int) readings.ticks() % 4 < 2 ? ORANGE : AMBER;
            case RESTING -> RED;
        };
    }

    private static void streaks(VertexConsumer shapes, Matrix4f matrix, double y, double size, double spooled, float ticks) {
        for (int streak = 0; streak < JUMP_STREAKS; streak++) {
            double angle = Mth.TWO_PI * streak / JUMP_STREAKS;
            double run = ((ticks * JUMP_STREAK_SPEED + streak * 0.37) % 1);
            double from = size * (0.9 + run * 0.6);
            double to = from + size * (0.1 + spooled * 0.8);
            ScreenDrawing.line(shapes, matrix, Math.sin(angle) * from, y + Math.cos(angle) * from, Math.sin(angle) * to, y + Math.cos(angle) * to,
                3 * LAYER, (float) (size * 0.05), fade(CYAN, (float) (1 - run)));
        }
    }

    private static void spoolRing(VertexConsumer shapes, Matrix4f matrix, double y, double radius, double spooled) {
        int segments = 12;
        for (int segment = 0; segment < segments; segment++) {
            double a = Mth.TWO_PI * (segment + 0.15) / segments;
            double b = Mth.TWO_PI * (segment + 0.85) / segments;
            int colour = segment < spooled * segments ? CYAN : UNLIT;
            ScreenDrawing.line(shapes, matrix, Math.sin(a) * radius, y + Math.cos(a) * radius, Math.sin(b) * radius, y + Math.cos(b) * radius,
                4 * LAYER, (float) (radius * 0.08), colour);
        }
    }

    private static void restRing(VertexConsumer shapes, Matrix4f matrix, double y, double radius, double rested) {
        int segments = 8;
        for (int segment = 0; segment < segments; segment++) {
            double a = Mth.TWO_PI * (segment + 0.15) / segments;
            double b = Mth.TWO_PI * (segment + 0.85) / segments;
            int colour = segment < rested * segments ? RED : UNLIT;
            ScreenDrawing.line(shapes, matrix, Math.sin(a) * radius, y + Math.cos(a) * radius, Math.sin(b) * radius, y + Math.cos(b) * radius,
                4 * LAYER, (float) (radius * 0.12), colour);
        }
    }

    static void controls(ConsoleKind kind, PoseStack pose, MultiBufferSource buffers, double width, double height, int light, Readings readings,
                         ConsoleBlockEntity console) {
        VertexConsumer solid = buffers.getBuffer(CONTROLS);
        int count = kind.controls();
        double slot = width / count;
        for (int control = 0; control < count; control++) {
            double x = -width / 2 + slot * (control + 0.5);
            control(kind, solid, pose, x, height * 0.42, slot, light, readings, console, control);
        }
        lamps(buffers, pose.last().pose(), width, height, readings);
    }

    private static void control(ConsoleKind kind, VertexConsumer solid, PoseStack pose, double x, double y, double slot, int light, Readings readings,
                                ConsoleBlockEntity console, int index) {
        switch (kind) {
            case SWITCHES -> toggle(solid, pose, x, y, light, console.toggleUp(index));
            case SCANNER -> knob(solid, pose, x, y, slot, light, (index * 97 + readings.ticks() * (readings.powered() ? 0.4F : 0)) % 270 - 135);
            case ENGINES -> lever(solid, pose, x, y, slot, light, index == 0 ? readings.lift() : index == 1 ? readings.mains() : index == 2
                ? readings.speed() / SPEED_FULL : readings.climb() / CLIMB_FULL * 0.5 + 0.5);
            case BOOST -> bigButton(solid, pose, y, slot, light, readings.sinceTouched() >= 0 && readings.sinceTouched() < PRESSED_TICKS,
                readings.freighter() ? RED : UNLIT, HAZARD_YELLOW, HAZARD_BLACK);
            case JUMP -> bigButton(solid, pose, y, slot, light, readings.sinceTouched() >= 0 && readings.sinceTouched() < PRESSED_TICKS,
                jumpCap(readings), JUMP_WHITE, JUMP_BLUE);
            case CLIMB -> bigButton(solid, pose, y, slot, light, readings.sinceTouched() >= 0 && readings.sinceTouched() < PRESSED_TICKS,
                climbColour(readings), ORANGE, HAZARD_BLACK);
            case SLAM -> bigButton(solid, pose, y, slot, light, readings.sinceTouched() >= 0 && readings.sinceTouched() < PRESSED_TICKS,
                slamColour(readings), RED, HAZARD_BLACK);
            case SPIN -> bigButton(solid, pose, y, slot, light, readings.sinceTouched() >= 0 && readings.sinceTouched() < PRESSED_TICKS,
                spinColour(readings), VIOLET, HAZARD_BLACK);
            default -> pushButton(solid, pose, x, y, slot, light, LAMP_COLOURS[index % LAMP_COLOURS.length]);
        }
    }

    private static void toggle(VertexConsumer solid, PoseStack pose, double x, double y, int light, boolean up) {
        FlatQuads.box(solid, pose.last(), light, PLATE, (float) x - 0.035F, (float) y - 0.05F, 0, (float) x + 0.035F, (float) y + 0.05F, 0.012F);
        pose.pushPose();
        pose.translate(x, y, 0.012);
        pose.mulPose(Axis.XP.rotationDegrees(up ? -BAT_LEAN : BAT_LEAN));
        FlatQuads.box(solid, pose.last(), light, CHROME, -BAT_HALF, -BAT_HALF, 0, BAT_HALF, BAT_HALF, BAT_LENGTH);
        pose.popPose();
    }

    private static void knob(VertexConsumer solid, PoseStack pose, double x, double y, double slot, int light, float turned) {
        float radius = (float) Math.min(slot * 0.28, 0.05);
        prism(solid, pose, x, y, radius, 0.03F, light, KNOB);
        pose.pushPose();
        pose.translate(x, y, 0.031);
        pose.mulPose(Axis.ZP.rotationDegrees(-turned));
        FlatQuads.box(solid, pose.last(), light, KNOB_MARK, -0.005F, 0, 0, 0.005F, radius * 0.9F, 0.002F);
        pose.popPose();
    }

    private static void lever(VertexConsumer solid, PoseStack pose, double x, double y, double slot, int light, double share) {
        float half = (float) Math.min(slot * 0.08, 0.012);
        float bottom = (float) y - 0.07F;
        float top = (float) y + 0.07F;
        FlatQuads.box(solid, pose.last(), light, PLATE, (float) x - half, bottom, 0, (float) x + half, top, 0.004F);
        float at = (float) (bottom + (top - bottom) * Mth.clamp(share, 0, 1));
        FlatQuads.box(solid, pose.last(), light, CHROME, (float) x - half * 3, at - 0.012F, 0, (float) x + half * 3, at + 0.012F, 0.035F);
    }

    private static void pushButton(VertexConsumer solid, PoseStack pose, double x, double y, double slot, int light, int colour) {
        float half = (float) Math.min(slot * 0.25, 0.035);
        FlatQuads.box(solid, pose.last(), light, PLATE, (float) x - half * 1.3F, (float) y - half * 1.3F, 0, (float) x + half * 1.3F,
            (float) y + half * 1.3F, 0.008F);
        FlatQuads.box(solid, pose.last(), light, colour, (float) x - half, (float) y - half, 0.008F, (float) x + half, (float) y + half, 0.02F);
    }

    private static int jumpCap(Readings readings) {
        return switch (readings.jump().stage()) {
            case UNAVAILABLE -> JUMP_DARK;
            case READY -> fade(CYAN, 0.75F + 0.25F * Mth.sin(readings.ticks() * 0.15F)) | 0xFF000000;
            case SPOOLING -> (int) readings.ticks() % 6 < 3 ? JUMP_WHITE : CYAN;
        };
    }

    private static void bigButton(VertexConsumer solid, PoseStack pose, double y, double slot, int light, boolean pressed, int colour, int stripes,
                                  int between) {
        float radius = (float) Math.min(slot * 0.22, 0.13);
        for (int stripe = 0; stripe < BUTTON_SIDES; stripe++) {
            wedge(solid, pose, y, radius * 1.15F, radius * 1.55F, stripe, light, stripe % 2 == 0 ? stripes : between);
        }
        prism(solid, pose, 0, y, radius * 1.1F, 0.02F, light, PLATE);
        prism(solid, pose, 0, y, radius, pressed ? 0.06F - PUSH : 0.06F, LightTexture.FULL_BRIGHT, colour);
    }

    private static void wedge(VertexConsumer solid, PoseStack pose, double y, float inner, float outer, int stripe, int light, int colour) {
        double a = Mth.TWO_PI * stripe / BUTTON_SIDES;
        double b = Mth.TWO_PI * (stripe + 1) / BUTTON_SIDES;
        FlatQuads.quad(solid, pose.last(), light, colour, 0, 0, 1,
            (float) (Math.sin(a) * inner), (float) (y + Math.cos(a) * inner), 0.003F, (float) (Math.sin(a) * outer), (float) (y + Math.cos(a) * outer), 0.003F,
            (float) (Math.sin(b) * outer), (float) (y + Math.cos(b) * outer), 0.003F, (float) (Math.sin(b) * inner), (float) (y + Math.cos(b) * inner), 0.003F);
    }

    private static void prism(VertexConsumer solid, PoseStack pose, double x, double y, float radius, float tall, int light, int colour) {
        int darker = fade(colour, 0.7F) | 0xFF000000;
        for (int side = 0; side < BUTTON_SIDES; side++) {
            double a = Mth.TWO_PI * side / BUTTON_SIDES;
            double b = Mth.TWO_PI * (side + 1) / BUTTON_SIDES;
            float ax = (float) (x + Math.sin(a) * radius);
            float ay = (float) (y + Math.cos(a) * radius);
            float bx = (float) (x + Math.sin(b) * radius);
            float by = (float) (y + Math.cos(b) * radius);
            FlatQuads.quad(solid, pose.last(), light, colour, 0, 0, 1, (float) x, (float) y, tall, bx, by, tall, ax, ay, tall, (float) x, (float) y, tall);
            float nx = (float) Math.sin((a + b) / 2);
            float ny = (float) Math.cos((a + b) / 2);
            FlatQuads.quad(solid, pose.last(), light, darker, nx, ny, 0, ax, ay, 0, ax, ay, tall, bx, by, tall, bx, by, 0);
        }
    }

    private static void lamps(MultiBufferSource buffers, Matrix4f matrix, double width, double height, Readings readings) {
        VertexConsumer shapes = shapes(buffers);
        double y = height - LAMP_IN;
        boolean testing = readings.sinceTouched() >= 0 && readings.sinceTouched() < PING_TICKS;
        for (int lamp = 0; lamp < LAMPS; lamp++) {
            double x = -width / 2 + width * (lamp + 0.5) / LAMPS;
            ScreenDrawing.disc(shapes, matrix, x, y, LAMP * 1.4, 10, LAYER, PLATE);
            ScreenDrawing.disc(shapes, matrix, x, y, LAMP, 10, 2 * LAYER, lampColour(lamp, readings, testing));
        }
    }

    private static int lampColour(int lamp, Readings readings, boolean testing) {
        if (testing) {
            return LAMP_COLOURS[lamp % LAMP_COLOURS.length];
        }
        if (!readings.powered()) {
            return lamp == 0 && (int) (readings.ticks() / STANDBY_BLINK) % 2 == 0 ? GREEN : UNLIT;
        }
        boolean lit = lamp % 3 == 0 || ((int) (readings.ticks() / (BLINK + lamp * 2)) + lamp) % 3 != 0;
        return lit ? LAMP_COLOURS[lamp % LAMP_COLOURS.length] : UNLIT;
    }

    private static VertexConsumer shapes(MultiBufferSource buffers) {
        return buffers.getBuffer(SHAPES);
    }

    static void registerBuffers(RegisterRenderBuffersEvent event) {
        BatchedBuffers.register(event, SHAPES, CONTROLS);
    }

    static void drawBatched(RenderLevelStageEvent event) {
        BatchedBuffers.draw(event, SHAPES, CONTROLS);
    }

    private static int fade(int colour, float share) {
        float kept = Mth.clamp(share, 0, 1);
        int r = Math.round((colour >> 16 & 0xFF) * kept);
        int g = Math.round((colour >> 8 & 0xFF) * kept);
        int b = Math.round((colour & 0xFF) * kept);
        return colour & 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static ResourceLocation icon(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/console/" + name + ".png");
    }
}
