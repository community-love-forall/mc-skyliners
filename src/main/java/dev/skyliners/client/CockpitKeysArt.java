package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.airframe.OutsideCamera;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.Brightness;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.CockpitDisplayBlockEntity.Link;
import dev.skyliners.block.CockpitKeys;
import dev.skyliners.block.CockpitKeys.Function;
import dev.skyliners.block.CockpitKeys.Key;
import dev.skyliners.block.DropReleaseBlock;
import dev.skyliners.block.GearLeverBlock;
import dev.skyliners.block.JumpLightBlock;
import dev.skyliners.block.JumpSwitchBlock;
import dev.skyliners.block.LaserSwitchBlock;
import dev.skyliners.block.ParkingBrakeBlock;
import dev.skyliners.block.SeatbeltSwitchBlock;
import dev.skyliners.block.WindowShadesBlock;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.joml.Matrix4f;

final class CockpitKeysArt {
    private static final float LAYER = 0.002F;
    private static final float LIT_TINT = 0.3F;
    private static final double ON_LIGHT = 0.12;
    private static final double LIGHT_MARGIN = 0.03;
    private static final int RING_SEGMENTS = 20;

    private static final int KEY = AutopilotScreenRenderer.BUTTON;
    private static final int WHITE = AutopilotScreenRenderer.WHITE;
    private static final int GREY = AutopilotScreenRenderer.GREY;
    private static final int AMBER = AutopilotScreenRenderer.AMBER;
    private static final int GREEN = AutopilotScreenRenderer.GREEN;
    private static final int RED = PanelArt.RED;
    private static final int NIGHT_BLUE = 0xFF4A78E0;
    private static final int BRIGHT = 0xFFF2E3A0;
    private static final int LAMP_OFF = 0xFF2A2F37;
    private static final int TYRE = 0xFF15171B;
    private static final int PICTURE_ON = 0xFFFFFFFF;
    private static final int PICTURE_OFF = 0xFF8A8A8A;

    private static final ResourceLocation SEATBELTS = picture("seatbelts");
    private static final ResourceLocation SHADES_OPEN = picture("shades_open");
    private static final ResourceLocation SHADES_CLOSED = picture("shades_closed");
    private static final ResourceLocation LASER = picture("laser");
    private static final ResourceLocation DROP_SAFE = picture("drop_safe");
    private static final ResourceLocation DROP_ARMED = picture("drop_armed");
    private static final ResourceLocation[] CABIN_LIGHTS = {picture("cabin_lights_bright"), picture("cabin_lights_dim"), picture("cabin_lights_night")};
    private static final ResourceLocation[] JUMP_LIGHTS = {picture("jump_lights_off"), picture("jump_lights_red"), picture("jump_lights_green")};

    private record Face(ResourceLocation picture, int lit) {
    }

    private CockpitKeysArt() {
    }

    static void tiles(CockpitDisplayBlockEntity display, Level level, MultiBufferSource buffers, Matrix4f matrix,
                      @Nullable CockpitDisplayRenderer.Pointer pointer) {
        CockpitKeys.Keys keys = display.screenKeys();
        Key looked = CockpitDisplayRenderer.Pointer.key(pointer, false, keys);
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        for (Key key : keys.list()) {
            systemsTile(shapes, matrix, key, face(key.function(), state(display, level, key.function().link)).lit(), key.equals(looked));
        }
        for (Key key : keys.list()) {
            Face face = face(key.function(), state(display, level, key.function().link));
            picture(buffers, matrix, face.picture(), overLight(key.box()), 0.8, face.lit() != 0 ? PICTURE_ON : PICTURE_OFF);
        }
    }

    static void slope(CockpitDisplayBlockEntity display, Level level, MultiBufferSource buffers, Matrix4f matrix,
                      @Nullable CockpitDisplayRenderer.Pointer pointer) {
        CockpitKeys.Keys keys = display.slopeKeys();
        Key looked = CockpitDisplayRenderer.Pointer.key(pointer, true, keys);
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        for (Key key : keys.list()) {
            slopeKey(shapes, matrix, key, key.equals(looked), display, level);
        }
    }

    private static void slopeKey(VertexConsumer shapes, Matrix4f matrix, Key key, boolean looked, CockpitDisplayBlockEntity display, Level level) {
        OutsideCamera camera = key.function().camera;
        if (camera != null) {
            boolean shown = camera == display.camera();
            TailCameraDisplayRenderer.cameraButton(shapes, matrix, camera, key.tile(), new TouchPanelArt.Look(looked, shown, shown), LAYER);
            return;
        }
        boolean set = key.function() == Function.BRAKE && on(state(display, level, Link.BRAKE), ParkingBrakeBlock.SET);
        TouchPanelArt.tile(shapes, matrix, key.tile(), KEY, new TouchPanelArt.Look(looked, set, true), LAYER);
        drawn(shapes, matrix, key, display, level);
    }

    private static BlockState state(CockpitDisplayBlockEntity display, Level level, Link link) {
        BlockPos at = display.linked(link);
        return at == null ? Blocks.AIR.defaultBlockState() : level.getBlockState(at);
    }

    private static boolean on(BlockState state, Property<Boolean> property) {
        return state.hasProperty(property) && state.getValue(property);
    }

    private static Face face(Function function, BlockState state) {
        return switch (function) {
            case CABIN_LIGHTS -> cabinLights(state);
            case SEATBELTS -> new Face(SEATBELTS, on(state, SeatbeltSwitchBlock.ON) ? AMBER : 0);
            case JUMP_LIGHTS -> jumpLights(state);
            case SHADES -> on(state, WindowShadesBlock.SHADED) ? new Face(SHADES_CLOSED, AMBER) : new Face(SHADES_OPEN, 0);
            case LASER -> new Face(LASER, on(state, LaserSwitchBlock.ARMED) ? RED : 0);
            case DROP -> on(state, DropReleaseBlock.ARMED) ? new Face(DROP_ARMED, RED) : new Face(DROP_SAFE, 0);
            default -> new Face(SEATBELTS, 0);
        };
    }

    private static Face cabinLights(BlockState state) {
        Brightness brightness = state.hasProperty(Brightness.PROPERTY) ? state.getValue(Brightness.PROPERTY) : Brightness.BRIGHT;
        int lit = switch (brightness) {
            case BRIGHT -> BRIGHT;
            case DIM -> AMBER;
            case NIGHT -> NIGHT_BLUE;
        };
        return new Face(CABIN_LIGHTS[brightness.ordinal()], lit);
    }

    private static Face jumpLights(BlockState state) {
        JumpLightBlock.Signal signal = state.hasProperty(JumpSwitchBlock.SIGNAL) ? state.getValue(JumpSwitchBlock.SIGNAL) : JumpLightBlock.Signal.OFF;
        int lit = switch (signal) {
            case OFF -> 0;
            case RED -> RED;
            case GREEN -> GREEN;
        };
        return new Face(JUMP_LIGHTS[signal.ordinal()], lit);
    }

    private static void drawn(VertexConsumer shapes, Matrix4f matrix, Key key, CockpitDisplayBlockEntity display, Level level) {
        Box box = key.box();
        double cx = (box.x0() + box.x1()) / 2;
        double cy = (box.y0() + box.y1()) / 2;
        double size = Math.min(box.x1() - box.x0(), box.y1() - box.y0());
        switch (key.function()) {
            case BRAKE -> brake(shapes, matrix, cx, cy, size * 0.32, on(state(display, level, Link.BRAKE), ParkingBrakeBlock.SET));
            case GEAR -> gear(shapes, matrix, box, state(display, level, Link.GEAR));
            default -> {
            }
        }
    }

    private static void systemsTile(VertexConsumer shapes, Matrix4f matrix, Key key, int lit, boolean looked) {
        boolean on = lit != 0;
        TouchPanelArt.tile(shapes, matrix, key.tile(), on ? PanelArt.blend(KEY, lit, LIT_TINT) : KEY, new TouchPanelArt.Look(looked, on, true), LAYER);
        Box box = key.box();
        double light = (box.y1() - box.y0()) * ON_LIGHT;
        double inset = (box.x1() - box.x0()) * 0.25;
        double bottom = box.y0() + LIGHT_MARGIN + light * 0.4;
        ScreenDrawing.rect(shapes, matrix, box.x0() + inset, bottom, box.x1() - inset, bottom + light, 3 * LAYER, on ? lit : LAMP_OFF);
    }

    private static Box overLight(Box box) {
        double light = (box.y1() - box.y0()) * ON_LIGHT;
        return new Box(box.x0(), box.y0() + LIGHT_MARGIN + light * 1.6, box.x1(), box.y1());
    }

    private static void arrow(VertexConsumer shapes, Matrix4f matrix, double x, double y, double size, double way, int colour) {
        double a = Math.toRadians(way);
        double tipX = x + Math.cos(a) * size;
        double tipY = y + Math.sin(a) * size;
        double backX = x - Math.cos(a) * size * 0.6;
        double backY = y - Math.sin(a) * size * 0.6;
        double sideX = -Math.sin(a) * size * 0.8;
        double sideY = Math.cos(a) * size * 0.8;
        float z = 3 * LAYER;
        ScreenDrawing.vertex(shapes, matrix, tipX, tipY, z, colour);
        ScreenDrawing.vertex(shapes, matrix, backX + sideX, backY + sideY, z, colour);
        ScreenDrawing.vertex(shapes, matrix, backX - sideX, backY - sideY, z, colour);
        ScreenDrawing.vertex(shapes, matrix, tipX, tipY, z, colour);
    }

    private static void ring(VertexConsumer shapes, Matrix4f matrix, double x, double y, double radius, float thickness, int colour) {
        for (int k = 0; k < RING_SEGMENTS; k++) {
            double a0 = 2 * Math.PI * k / RING_SEGMENTS;
            double a1 = 2 * Math.PI * (k + 1) / RING_SEGMENTS;
            ScreenDrawing.line(shapes, matrix, x + radius * Math.cos(a0), y + radius * Math.sin(a0), x + radius * Math.cos(a1), y + radius * Math.sin(a1),
                3 * LAYER, thickness, colour);
        }
    }

    private static void brake(VertexConsumer shapes, Matrix4f matrix, double x, double y, double radius, boolean set) {
        ring(shapes, matrix, x, y, radius, (float) (radius * 0.3), GREY);
        double padAt = set ? radius * 1.1 : radius * 1.45;
        int pad = set ? RED : GREY;
        ScreenDrawing.rect(shapes, matrix, x - padAt - radius * 0.2, y - radius * 0.5, x - padAt + radius * 0.1, y + radius * 0.5, 4 * LAYER, pad);
        ScreenDrawing.rect(shapes, matrix, x + padAt - radius * 0.1, y - radius * 0.5, x + padAt + radius * 0.2, y + radius * 0.5, 4 * LAYER, pad);
    }

    private static void gear(VertexConsumer shapes, Matrix4f matrix, Box box, BlockState lever) {
        double width = box.x1() - box.x0();
        double height = box.y1() - box.y0();
        double radius = Math.min(width * 0.18, height * 0.3);
        double wheelX = box.x0() + width * 0.3;
        double wheelY = box.y0() + height * 0.42;
        ScreenDrawing.disc(shapes, matrix, wheelX, wheelY, radius, 14, 3 * LAYER, TYRE);
        ring(shapes, matrix, wheelX, wheelY, radius, (float) (radius * 0.25), GREY);
        ScreenDrawing.disc(shapes, matrix, wheelX, wheelY, radius * 0.35, 10, 4 * LAYER, GREY);
        boolean down = !lever.hasProperty(GearLeverBlock.DOWN) || lever.getValue(GearLeverBlock.DOWN);
        arrow(shapes, matrix, wheelX, box.y0() + height * 0.85, radius * 0.45, down ? 270 : 90, WHITE);
        int lamp = lampColour(lever);
        double lampX = box.x0() + width * 0.72;
        for (int k = 0; k < 3; k++) {
            ScreenDrawing.disc(shapes, matrix, lampX, box.y0() + height * (0.25 + 0.25 * k), radius * 0.38, 10, 3 * LAYER, lamp);
        }
    }

    private static int lampColour(BlockState lever) {
        GearLeverBlock.Lamps lamps = lever.hasProperty(GearLeverBlock.LAMPS) ? lever.getValue(GearLeverBlock.LAMPS) : GearLeverBlock.Lamps.OFF;
        return switch (lamps) {
            case GREEN -> GREEN;
            case RED -> RED;
            case OFF -> LAMP_OFF;
        };
    }

    private static void picture(MultiBufferSource buffers, Matrix4f matrix, ResourceLocation texture, Box box, double share, int tint) {
        double half = Math.min(box.x1() - box.x0(), box.y1() - box.y0()) * share / 2;
        ScreenDrawing.picture(buffers, matrix, texture, (box.x0() + box.x1()) / 2, (box.y0() + box.y1()) / 2, half, 3 * LAYER, tint);
    }

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/cockpit/" + name + ".png");
    }
}
