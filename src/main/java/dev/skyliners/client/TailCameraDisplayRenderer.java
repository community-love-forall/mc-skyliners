package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.airframe.CameraSpot;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.CameraButtons;
import dev.skyliners.block.CameraScreen;
import dev.skyliners.block.TailCameraDisplayBlock;
import dev.skyliners.block.TailCameraDisplayBlockEntity;
import dev.skyliners.block.TouchPanel;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class TailCameraDisplayRenderer implements BlockEntityRenderer<TailCameraDisplayBlockEntity> {
    private static final double BEZEL = 0.05;
    static final double ASPECT = pictureAspect(TailCameraDisplayBlock.COLUMNS, WideScreenFace.TILTED_HEIGHT);
    private static final double LABEL_MARGIN = 0.03;
    private static final double LABEL_HEIGHT = 0.075;
    private static final double LABEL_PAD = 0.015;
    private static final double LABEL_GAP = 0.015;
    private static final double RECORDING_LIGHT = 0.03;
    private static final int BLINK_TICKS = 10;
    private static final double CAMERA_BODY_WIDTH = 0.055;
    private static final double CAMERA_BODY_HEIGHT = 0.035;
    private static final double CAMERA_LENS_LENGTH = 0.02;
    private static final double CAMERA_LENS_NARROW = 0.008;
    private static final double CAMERA_LENS_WIDE = 0.016;
    private static final double BUTTON_PAD = 0.008;
    private static final double CAMERA_DOT = 0.2;
    private static final double DOT_RING = 1.3;
    private static final int DOT_RING_COLOUR = 0xFF0A0C0F;
    private static final int DOT_PIECES = 20;
    private static final Map<Craft, Outline> OUTLINES = outlines();
    private static final double BARS = 2 / 3.0;
    private static final double STANDBY_PICTURE = 0.4;
    private static final double STANDBY_GAP = 0.03;
    private static final double BADGE = 0.75;
    private static final double BADGE_SHAPE = 1.3;
    private static final float LAYER = 0.001F;
    private static final float TEXT_LIFT = 0.004F;
    private static final float BUTTON_ART = 3 * LAYER;
    private static final float TEXT = 1 / 220F;
    private static final String KEY = "screen.skyliners.tail_camera_display.";

    private static final int CASING = 0xFF15171B;
    private static final int BAND = 0xFF101418;
    private static final int BADGE_BACKING = 0xF0101820;
    private static final int LABEL_BACKING = 0x90000000;
    private static final int RECORDING = 0xFFE03030;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int BUTTON = AutopilotScreenRenderer.BUTTON;
    private static final int AIRFRAME_DIM = 0xFF8A949E;
    private static final int[] COLOUR_BARS = {0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0};

    private static final Map<Craft, double[][]> BADGES = Map.of(
        Craft.AIRLINER, new double[][]{
            {-0.55, -0.20, 0.55, -0.14},
            {-0.26, -0.08, 0.26, -0.04},
            {-0.11, -0.30, 0.11, 0.02},
            {-0.025, 0.02, 0.025, 0.30},
            {-0.44, -0.29, -0.36, -0.20},
            {-0.26, -0.29, -0.18, -0.20},
            {0.18, -0.29, 0.26, -0.20},
            {0.36, -0.29, 0.44, -0.20},
        },
        Craft.ZEPPELIN, new double[][]{
            {-0.24, -0.08, 0.24, 0.08},
            {-0.20, -0.16, 0.20, 0.16},
            {-0.12, -0.22, 0.12, 0.22},
            {-0.42, -0.02, 0.42, 0.02},
            {-0.02, -0.42, 0.02, 0.42},
        },
        Craft.ROCKET, new double[][]{
            {-0.09, -0.28, 0.09, 0.18},
            {-0.065, 0.18, 0.065, 0.27},
            {-0.035, 0.27, 0.035, 0.36},
            {-0.27, -0.42, -0.09, -0.30},
            {-0.19, -0.30, -0.09, -0.14},
            {0.09, -0.42, 0.27, -0.30},
            {0.09, -0.30, 0.19, -0.14},
        },
        Craft.FREIGHTER, new double[][]{
            {-0.44, -0.04, 0.44, 0.04},
            {-0.32, 0.04, 0.32, 0.09},
            {-0.30, -0.09, 0.30, -0.04},
            {-0.07, 0.09, 0.07, 0.15},
            {-0.26, -0.20, -0.22, -0.09},
            {0.22, -0.20, 0.26, -0.09},
        });

    @Override
    public void render(TailCameraDisplayBlockEntity screen, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = screen.getBlockState();
        pose.pushPose();
        WideScreenFace.onto(pose, state);
        drawFace(screen, pose, buffers, WideScreenFace.width(state), WideScreenFace.height(state), true, TouchPanelArt.lookedAt(screen));
        pose.popPose();
    }

    static <T extends BlockEntity & CameraScreen> void drawFace(T screen, PoseStack pose, MultiBufferSource buffers, double width, double height,
                                                                boolean buttons, int looked) {
        ResourceLocation picture = TailCameraFeed.show(screen);
        Matrix4f matrix = pose.last().pose();
        ScreenDrawing.rect(ScreenDrawing.shapes(buffers), matrix, 0, 0, width, height, 0, CASING);
        Font font = Minecraft.getInstance().font;
        if (picture != null) {
            picture(buffers.getBuffer(RenderType.text(picture)), matrix, width, height);
            Component label = Component.translatable(KEY + "camera", Component.translatable(screen.camera().label()));
            VertexConsumer shapes = ScreenDrawing.shapes(buffers);
            double labelX = cameraLabel(shapes, matrix, height, font.width(label) * TEXT, screen.camera().colour());
            if (buttons) {
                cameraButtons(shapes, matrix, screen.camera(), looked);
            }
            ScreenDrawing.text(font, pose, buffers, label, labelX, height - BEZEL - LABEL_MARGIN - LABEL_HEIGHT / 2, TEXT_LIFT, TEXT, WHITE,
                ScreenDrawing.Align.LEFT);
        } else {
            VertexConsumer shapes = ScreenDrawing.shapes(buffers);
            testCard(shapes, matrix, width, height, screen.camera().craft());
            if (buttons) {
                cameraButtons(shapes, matrix, screen.camera(), looked);
            }
            boolean standby = SableClient.ride(screen) == null;
            double band = BEZEL + (height - 2 * BEZEL) * (1 - BARS);
            Component words = Component.translatable(KEY + (standby ? "standby" : "no_signal"));
            if (standby) {
                double half = (band - BEZEL) * STANDBY_PICTURE;
                double after = width / 2 + font.width(words) * TEXT / 2 + STANDBY_GAP + half;
                ResourceLocation craft = PanelArt.Pictures.of(screen.camera().craft()).cruise().texture();
                ScreenDrawing.picture(buffers, matrix, craft, after, (BEZEL + band) / 2, half, TEXT_LIFT, WHITE);
            }
            ScreenDrawing.text(font, pose, buffers, words, width / 2, (BEZEL + band) / 2, TEXT_LIFT, TEXT, WHITE, ScreenDrawing.Align.CENTRE);
        }
    }

    private static double pictureAspect(double width, double height) {
        return (width - 2 * BEZEL) / (height - 2 * BEZEL);
    }

    private static void picture(VertexConsumer image, Matrix4f matrix, double width, double height) {
        float x0 = (float) BEZEL;
        float x1 = (float) (width - BEZEL);
        float y0 = (float) BEZEL;
        float y1 = (float) (height - BEZEL);
        double aspect = pictureAspect(width, height);
        float u0 = (float) Math.max(0, (1 - aspect / ASPECT) / 2);
        float v0 = (float) Math.max(0, (1 - ASPECT / aspect) / 2);
        image.addVertex(matrix, x0, y0, LAYER).setColor(-1).setUv(u0, v0).setLight(LightTexture.FULL_BRIGHT);
        image.addVertex(matrix, x1, y0, LAYER).setColor(-1).setUv(1 - u0, v0).setLight(LightTexture.FULL_BRIGHT);
        image.addVertex(matrix, x1, y1, LAYER).setColor(-1).setUv(1 - u0, 1 - v0).setLight(LightTexture.FULL_BRIGHT);
        image.addVertex(matrix, x0, y1, LAYER).setColor(-1).setUv(u0, 1 - v0).setLight(LightTexture.FULL_BRIGHT);
    }

    private static double cameraLabel(VertexConsumer shapes, Matrix4f matrix, double height, double nameWidth, int colour) {
        double top = height - BEZEL - LABEL_MARGIN;
        double bottom = top - LABEL_HEIGHT;
        double middle = (top + bottom) / 2;
        double left = BEZEL + LABEL_MARGIN;
        double light = left + LABEL_PAD;
        double camera = light + RECORDING_LIGHT + LABEL_GAP;
        double lens = camera + CAMERA_BODY_WIDTH;
        double name = lens + CAMERA_LENS_LENGTH + LABEL_GAP;
        ScreenDrawing.rect(shapes, matrix, left, bottom, name + nameWidth + LABEL_PAD, top, 2 * LAYER, LABEL_BACKING);
        if (DrawingClock.wholeTicks() / BLINK_TICKS % 2 == 0) {
            ScreenDrawing.rect(shapes, matrix, light, middle - RECORDING_LIGHT / 2, light + RECORDING_LIGHT, middle + RECORDING_LIGHT / 2, 3 * LAYER, RECORDING);
        }
        ScreenDrawing.rect(shapes, matrix, camera, middle - CAMERA_BODY_HEIGHT / 2, lens, middle + CAMERA_BODY_HEIGHT / 2, 3 * LAYER, colour);
        ScreenDrawing.vertex(shapes, matrix, lens, middle - CAMERA_LENS_NARROW, 3 * LAYER, colour);
        ScreenDrawing.vertex(shapes, matrix, lens + CAMERA_LENS_LENGTH, middle - CAMERA_LENS_WIDE, 3 * LAYER, colour);
        ScreenDrawing.vertex(shapes, matrix, lens + CAMERA_LENS_LENGTH, middle + CAMERA_LENS_WIDE, 3 * LAYER, colour);
        ScreenDrawing.vertex(shapes, matrix, lens, middle + CAMERA_LENS_NARROW, 3 * LAYER, colour);
        return name;
    }

    private static void cameraButtons(VertexConsumer shapes, Matrix4f matrix, CameraSpot shown, int looked) {
        List<CameraSpot> cameras = shown.alongside();
        TouchPanel.Layout buttons = CameraButtons.layout(cameras.size());
        int picked = cameras.indexOf(shown);
        for (int button = 0; button < cameras.size(); button++) {
            cameraButton(shapes, matrix, cameras.get(button), buttons.get(button), TouchPanelArt.Look.of(button, looked, picked, button == picked),
                2 * LAYER);
        }
    }

    static void cameraButton(VertexConsumer shapes, Matrix4f matrix, CameraSpot camera, TouchPanel.Tile tile, TouchPanelArt.Look look, float z) {
        TouchPanelArt.tile(shapes, matrix, tile, BUTTON, look, z);
        float art = z + BUTTON_ART;
        Outline outline = OUTLINES.get(camera.craft());
        SideView view = SideView.in(outline, tile.left(), tile.bottom(), tile.right(), tile.top());
        int colour = look.lit() || look.looked() ? WHITE : AIRFRAME_DIM;
        for (double[][] quad : outline.quads()) {
            for (int corner = quad.length - 1; corner >= 0; corner--) {
                ScreenDrawing.vertex(shapes, matrix, view.x(quad[corner][0]), view.y(quad[corner][1]), art, colour);
            }
        }
        double dot = tile.height() * CAMERA_DOT;
        double ring = dot * DOT_RING;
        double x = Math.max(tile.left() + ring, Math.min(tile.right() - ring, view.x(camera.back())));
        double y = Math.max(tile.bottom() + ring, Math.min(tile.top() - ring, view.y(markUp(camera))));
        ScreenDrawing.disc(shapes, matrix, x, y, ring, DOT_PIECES, art + LAYER, DOT_RING_COLOUR);
        ScreenDrawing.disc(shapes, matrix, x, y, dot, DOT_PIECES, art + 2 * LAYER, camera.colour());
    }

    private static double markUp(CameraSpot camera) {
        return camera.up() + camera.orbitRise();
    }

    private record Outline(List<double[][]> quads, double ahead, double back, double up) {
        static Outline of(Craft craft) {
            List<double[][]> quads = CameraSpot.sideView(craft);
            List<CameraSpot> cameras = CameraSpot.of(craft);
            return new Outline(quads, reach(quads, cameras, point -> -point[0], camera -> -camera.back()),
                reach(quads, cameras, point -> point[0], CameraSpot::back), reach(quads, cameras, point -> point[1], TailCameraDisplayRenderer::markUp));
        }
    }

    private static Map<Craft, Outline> outlines() {
        Map<Craft, Outline> outlines = new EnumMap<>(Craft.class);
        for (Craft craft : Craft.values()) {
            outlines.put(craft, Outline.of(craft));
        }
        return outlines;
    }

    private record SideView(double noseX, double groundY, double scale) {
        static SideView in(Outline outline, double x0, double y0, double x1, double y1) {
            double length = outline.ahead() + outline.back();
            double scale = Math.min((x1 - x0 - 2 * BUTTON_PAD) / length, (y1 - y0 - 2 * BUTTON_PAD) / outline.up());
            return new SideView((x0 + x1 + length * scale) / 2 - outline.ahead() * scale, (y0 + y1 - outline.up() * scale) / 2, scale);
        }

        double x(double back) {
            return noseX - back * scale;
        }

        double y(double up) {
            return groundY + up * scale;
        }
    }

    private static double reach(List<double[][]> quads, List<CameraSpot> cameras, ToDoubleFunction<double[]> corner,
                                ToDoubleFunction<CameraSpot> camera) {
        double outline = quads.stream().flatMap(Arrays::stream).mapToDouble(corner).max().orElse(0);
        return Math.max(outline, cameras.stream().mapToDouble(camera).max().orElse(0));
    }

    private static void testCard(VertexConsumer shapes, Matrix4f matrix, double width, double height, Craft craft) {
        double x0 = BEZEL;
        double x1 = width - BEZEL;
        double y0 = BEZEL;
        double y1 = height - BEZEL;
        double band = y0 + (y1 - y0) * (1 - BARS);
        ScreenDrawing.rect(shapes, matrix, x0, y0, x1, band, LAYER, BAND);
        double bar = (x1 - x0) / COLOUR_BARS.length;
        for (int i = 0; i < COLOUR_BARS.length; i++) {
            ScreenDrawing.rect(shapes, matrix, x0 + i * bar, band, x0 + (i + 1) * bar, y1, LAYER, COLOUR_BARS[i]);
        }
        double size = (y1 - band) * BADGE;
        double cx = width / 2;
        double cy = (band + y1) / 2;
        ScreenDrawing.rect(shapes, matrix, cx - size * BADGE_SHAPE / 2, cy - size / 2, cx + size * BADGE_SHAPE / 2, cy + size / 2, 2 * LAYER, BADGE_BACKING);
        for (double[] box : BADGES.get(craft)) {
            ScreenDrawing.rect(shapes, matrix, cx + box[0] * size, cy + box[1] * size, cx + box[2] * size, cy + box[3] * size, 3 * LAYER, WHITE);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(TailCameraDisplayBlockEntity screen) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TailCameraDisplayBlockEntity screen) {
        BlockState state = screen.getBlockState();
        return new AABB(screen.getBlockPos()).inflate(Math.max(TailCameraDisplayBlock.columns(state), TailCameraDisplayBlock.rows(state)));
    }
}
