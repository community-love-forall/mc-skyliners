package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BoardingRamp;
import dev.skyliners.block.RampPanelBlock;
import dev.skyliners.block.RampPanelBlockEntity;
import dev.skyliners.block.TouchPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public class BoardingRampRenderer implements BlockEntityRenderer<RampPanelBlockEntity> {
    @Nullable
    private static BoardingRamp.Drawn drawn;

    @Nullable
    public static BoardingRamp.Drawn drawn() {
        return drawn;
    }

    private static void noteDrawn(BoardingRamp ramp, double at) {
        BoardingRamp.Drawn last = drawn;
        if (last != null && at == last.at() || last == null && at == 0) {
            return;
        }
        boolean setOut = last == null || last.at() == 0 || last.at() == BoardingRamp.OUT;
        double step = setOut ? 0 : (at - last.at()) * (ramp.down() ? 1 : -1);
        drawn = setOut ? new BoardingRamp.Drawn(1, at, 0, 0)
            : new BoardingRamp.Drawn(last.frames() + 1, at, Math.max(last.back(), -step), Math.max(last.jump(), step));
    }

    private static final float FACE = -0.5F + RampPanelBlock.THICKNESS / 16F + 0.002F;
    private static final double GAP = 0.02;
    private static final double PICTURE = 0.7;
    private static final int BLINK = 8;
    private static final float LAYER = 0.001F;
    private static final int CASING = 0xFF15171B;
    private static final int WHITE = 0xFFF2F6FB;
    private static final Map<RampPanelBlock.Status, Integer> LAMPS = Map.of(
        RampPanelBlock.Status.READY, 0xFF40E060, RampPanelBlock.Status.BUSY, 0xFFFFB020,
        RampPanelBlock.Status.DOWN, 0xFF4090FF, RampPanelBlock.Status.REFUSED, 0xFFE83030);
    private static final Map<RampPanelBlock.Button, Integer> COLOURS = Map.of(
        RampPanelBlock.Button.LOWER, 0xFF2F6FC0, RampPanelBlock.Button.RAISE, 0xFF2E9A4A);
    private static final float SIDE_GAP = 0.05F;
    private static final float THICK = BoardingRamp.THICKNESS;
    private static final float PLATE = 0.02F;
    private static final float TOP_PROUD = 0.002F;
    private static final int OPAQUE = 0xFF000000;
    private static final int DECK = 0xFF7A7F88;
    private static final int EDGE = 0xFF2A2D33;
    private static final float HINGE_HALF = 0.14F;
    private static final float HINGE_PROUD = 0.02F;
    private static final int STEEL = 0xFF8A8F98;
    private static final float LIP = 0.6F;
    private static final float LIP_FOLDED = -175;
    private static final double LUG_ALONG = 0.4;
    private static final double BRACKET_OUT = 8.5;
    private static final double BRACKET_DOWN = 0.6;
    private static final double BARREL = 1.8;
    private static final float BARREL_HALF = 0.12F;
    private static final float ROD_HALF = 0.06F;
    private static final float BRACKET_HALF = 0.15F;
    private static final int BARREL_PAINT = 0xFFD9A62A;
    private static final int ROD = 0xFFD8DCE2;
    private static final float LAMP_HALF = 0.075F;
    private static final int LAMP_AMBER = 0xFFFFA020;
    private static final int LAMP_WHITE = 0xFFF4F8FF;
    private static final int[] SIDES = {-1, 1};
    private static final float SIGHT_MARGIN = 1.5F;
    private static final int FOOT_RUN = 3;

    private record Span(float left, float right, float length) {
    }

    @Override
    public void render(RampPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = panel.getBlockState();
        Level level = panel.getLevel();
        if (!(state.getBlock() instanceof RampPanelBlock) || level == null) {
            return;
        }
        if (Sight.ahead(pose.last())) {
            face(panel, state, pose, buffers);
        }
        BoardingRamp ramp = panel.ramp();
        float ticks = ramp == null ? 0 : ramp.ticks(partialTick);
        if (ramp != null) {
            noteDrawn(ramp, ticks);
        }
        if (ramp != null && (ramp.hatchOpen() || ticks > 0)) {
            ramp(panel, ramp, ticks, pose, buffers, level);
        }
    }

    private static void face(RampPanelBlockEntity panel, BlockState state, PoseStack pose, MultiBufferSource buffers) {
        RampPanelBlock.Status status = state.getValue(RampPanelBlock.STATUS);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(RampPanelBlock.FACING).toYRot()));
        pose.translate(-0.5, -0.5, FACE);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(shapes, matrix, 0, 0, 1, 1, 0, CASING);
        boolean blinkedOff = status == RampPanelBlock.Status.BUSY && DrawingClock.wholeTicks() / BLINK % 2 == 1;
        TouchPanelArt.tile(shapes, matrix, RampPanelBlock.LAMP_TILE.inset(GAP), LAMPS.get(status), new TouchPanelArt.Look(false, false, !blinkedOff),
            LAYER);
        BoardingRamp ramp = panel.ramp();
        RampPanelBlock.Button action = RampPanelBlock.ACTION.action(ramp != null && ramp.down());
        TouchPanel.Tile tile = RampPanelBlock.BUTTONS.get(0);
        TouchPanelArt.tile(shapes, matrix, tile.inset(GAP), COLOURS.get(action),
            TouchPanelArt.Look.of(0, TouchPanelArt.lookedAt(panel), -1, true), LAYER);
        ResourceLocation picture = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID,
            "textures/gui/ramp/" + action.name().toLowerCase(Locale.ROOT) + ".png");
        ScreenDrawing.picture(buffers, matrix, picture, tile.middleX(), tile.middleY(), tile.height() * PICTURE, 4 * LAYER, WHITE);
        pose.popPose();
    }

    private static void ramp(RampPanelBlockEntity panel, BoardingRamp ramp, float ticks, PoseStack pose, MultiBufferSource buffers, Level level) {
        BoardingRamp.Frame frame = ramp.frame();
        Direction out = frame.out();
        BlockPos head = frame.head();
        pose.pushPose();
        pose.translate(head.getX() + 0.5 - out.getStepX() * 0.5, head.getY() + 1, head.getZ() + 0.5 - out.getStepZ() * 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-out.toYRot()));
        float reach = (float) frame.length() / 2 + SIGHT_MARGIN + FOOT_RUN;
        if (!Sight.ahead(pose.last(), 0, -frame.rise() / 2F, frame.run() / 2F, reach)) {
            pose.popPose();
            return;
        }
        BlockPos foot = panel.getBlockPos().offset(head).relative(out, frame.run()).below(frame.rise() - 1);
        int light = SableClient.light(level, foot);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
        double slope = frame.slope();
        double angle = ramp.angle(ticks);
        float half = frame.width() / 2F - SIDE_GAP;
        int lamp = ticks >= BoardingRamp.OUT ? LAMP_WHITE : DrawingClock.wholeTicks() / BLINK % 2 == 0 ? LAMP_AMBER : 0;
        float hinge = half + HINGE_PROUD;
        FlatQuads.box(consumer, pose.last(), light, STEEL, -hinge, -HINGE_HALF, -HINGE_HALF, hinge, HINGE_HALF, HINGE_HALF);
        lamps(consumer, pose.last(), frame.width() / 2F, 0, lamp);
        for (int side : SIDES) {
            ram(pose, consumer, light, side * (frame.width() / 2F - ROD_HALF), angle, frame.length());
        }
        List<Span> spans = spans(ramp, ticks, half);
        int skin = skin(panel, frame);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees((float) angle));
        for (Span span : spans) {
            plate(consumer, pose.last(), light, span, skin);
            footLip(pose, consumer, light, span, lip(ticks, slope));
        }
        footLamps(pose, consumer, ramp, ticks, half, lamp);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees((float) angle));
        VertexConsumer floor = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        for (Span span : spans) {
            floorTop(floor, pose.last(), light, ramp.floor(), level, foot, span);
        }
        pose.popPose();
        pose.popPose();
    }

    private static List<Span> spans(BoardingRamp ramp, float ticks, float half) {
        List<Span> spans = new ArrayList<>();
        int width = ramp.frame().width();
        int first = 0;
        for (int column = 1; column <= width; column++) {
            if (column == width || ramp.length(column, ticks) != ramp.length(first, ticks)) {
                spans.add(new Span(edge(first, width, half), edge(column, width, half), (float) ramp.length(first, ticks)));
                first = column;
            }
        }
        return spans;
    }

    private static float edge(int column, int width, float half) {
        return Math.clamp(column - width / 2F, -half, half);
    }

    private static void footLip(PoseStack pose, VertexConsumer consumer, int light, Span span, float turned) {
        pose.pushPose();
        pose.translate(0, 0, span.length());
        pose.mulPose(Axis.XP.rotationDegrees(turned));
        FlatQuads.box(consumer, pose.last(), light, DECK, span.left(), -THICK / 2, 0, span.right(), 0, LIP);
        pose.popPose();
    }

    private static void footLamps(PoseStack pose, VertexConsumer consumer, BoardingRamp ramp, float ticks, float half, int colour) {
        int last = ramp.frame().width() - 1;
        for (int side : SIDES) {
            pose.pushPose();
            pose.translate(0, 0, ramp.length(side < 0 ? 0 : last, ticks));
            lamp(consumer, pose.last(), side * half, -LAMP_HALF, colour);
            pose.popPose();
        }
    }

    private static float lip(float ticks, double slope) {
        double share = Math.clamp((ticks - BoardingRamp.SWUNG) / (double) (BoardingRamp.OUT - BoardingRamp.SWUNG), 0, 1);
        return (float) (LIP_FOLDED + share * (-LIP_FOLDED - slope));
    }

    private static void plate(VertexConsumer consumer, PoseStack.Pose at, int light, Span span, int skin) {
        FlatQuads.box(consumer, at, light, skin, span.left(), -THICK, 0, span.right(), 0, span.length() - PLATE);
        FlatQuads.box(consumer, at, light, EDGE, span.left(), -THICK, span.length() - PLATE, span.right(), 0, span.length());
    }

    private static void floorTop(VertexConsumer consumer, PoseStack.Pose at, int light, BlockState floor, Level level, BlockPos foot, Span span) {
        if (floor.isAir()) {
            return;
        }
        FloorLook look = FloorLook.of(floor);
        int colour = look.colour(floor, level, foot);
        for (float near = 0; near < span.length(); near++) {
            float far = Math.min(span.length(), near + 1);
            for (float left = span.left(); left < span.right(); left++) {
                float right = Math.min(span.right(), left + 1);
                floorTile(consumer, at, light, colour, look, left, right, near, far);
            }
        }
    }

    private static void floorTile(VertexConsumer consumer, PoseStack.Pose at, int light, int colour, FloorLook look, float left, float right,
                                  float near, float far) {
        float u1 = look.u(right - left);
        float v1 = look.v(far - near);
        float u0 = look.u(0);
        float v0 = look.v(0);
        float y = TOP_PROUD;
        consumer.addVertex(at, left, y, near).setColor(colour).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
        consumer.addVertex(at, left, y, far).setColor(colour).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
        consumer.addVertex(at, right, y, far).setColor(colour).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
        consumer.addVertex(at, right, y, near).setColor(colour).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
    }

    private static void lamps(VertexConsumer consumer, PoseStack.Pose at, float out, float z, int colour) {
        for (int side : SIDES) {
            lamp(consumer, at, side * out, z, colour);
        }
    }

    private static void lamp(VertexConsumer consumer, PoseStack.Pose at, float x, float z, int colour) {
        if (colour != 0) {
            FlatQuads.box(consumer, at, LightTexture.FULL_BRIGHT, colour, x - LAMP_HALF, 0, z - LAMP_HALF, x + LAMP_HALF, 2 * LAMP_HALF,
                z + LAMP_HALF);
        }
    }

    private static void ram(PoseStack pose, VertexConsumer consumer, int light, float across, double angle, double length) {
        double turn = Math.toRadians(angle);
        double along = LUG_ALONG * length;
        double lugY = -THICK / 2 * Math.cos(turn) - along * Math.sin(turn);
        double lugZ = -THICK / 2 * Math.sin(turn) + along * Math.cos(turn);
        Vec3 bracket = new Vec3(across, -BRACKET_DOWN, BRACKET_OUT);
        Vec3 lug = new Vec3(across, lugY, lugZ);
        Vec3 way = lug.subtract(bracket).normalize();
        float down = (float) -BRACKET_DOWN;
        float out = (float) BRACKET_OUT;
        FlatQuads.box(consumer, pose.last(), light, STEEL, across - BRACKET_HALF, down - BRACKET_HALF, out - BRACKET_HALF,
            across + BRACKET_HALF, down + BRACKET_HALF, out + BRACKET_HALF);
        bar(pose, consumer, light, BARREL_PAINT, bracket, bracket.add(way.scale(BARREL)), BARREL_HALF);
        bar(pose, consumer, light, ROD, bracket, lug, ROD_HALF);
    }

    private static void bar(PoseStack pose, VertexConsumer consumer, int light, int colour, Vec3 from, Vec3 to, float half) {
        Vec3 way = to.subtract(from);
        float length = (float) way.length();
        if (length < 1e-3F) {
            return;
        }
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) way.x, (float) way.y, (float) way.z));
        FlatQuads.box(consumer, pose.last(), light, colour, -half, 0, -half, half, length, half);
        pose.popPose();
    }

    private static int skin(RampPanelBlockEntity panel, BoardingRamp.Frame frame) {
        BlockPos beside = panel.getBlockPos().offset(frame.head()).relative(frame.out(), frame.run() / 2).below()
            .relative(frame.right(), frame.width());
        return OPAQUE | ZeppelinPaint.tint(SkylinersRegistry.FREIGHTER_COVER.get().defaultBlockState(), panel.getLevel(), beside, 0);
    }

    @Override
    public boolean shouldRenderOffScreen(RampPanelBlockEntity panel) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(RampPanelBlockEntity panel) {
        BoardingRamp ramp = panel.ramp();
        AABB own = new AABB(panel.getBlockPos());
        if (ramp == null) {
            return own;
        }
        BoardingRamp.Frame frame = ramp.frame();
        BlockPos head = panel.getBlockPos().offset(frame.head());
        BlockPos foot = head.relative(frame.out(), (int) Math.ceil(frame.length()) + 1 + FOOT_RUN).below(frame.rise() + FOOT_RUN);
        return own.minmax(AABB.encapsulatingFullBlocks(head.above(), foot).inflate(frame.width()));
    }
}
