package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.CameraButtons;
import dev.skyliners.block.CockpitDisplayBlock;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.CockpitKeys;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class CockpitDisplayRenderer implements BlockEntityRenderer<CockpitDisplayBlockEntity> {
    private static final float BEZEL = 0.06F;
    private static final float LAYER = 0.002F;
    private static final float TEXT_LIFT = 0.01F;
    private static final float TEXT = 1 / 150F;
    private static final double TEXT_INSET = 0.05;
    private static final int TEXT_GAP = 8;
    private static final float LINE = 0.16F;
    private static final double REACH = 4;
    private static final double POINTER = 0.022;
    private static final double POINTER_RING = 0.034;
    private static final int POINTER_DARK = 0xFF05080D;
    private static final int POINTER_LIGHT = 0xFFFFFFFF;

    private static final int GLASS = AutopilotScreenRenderer.GLASS;

    record Pointer(boolean onSlope, double across, double up) {
        @Nullable
        static CockpitKeys.Key key(@Nullable Pointer pointer, boolean onSlope, CockpitKeys.Keys keys) {
            return pointer == null || pointer.onSlope() != onSlope ? null : keys.at(pointer.across(), pointer.up());
        }

        static int cameraButton(@Nullable Pointer pointer, int cameras) {
            return pointer == null || pointer.onSlope() ? -1 : CameraButtons.layout(cameras).at(pointer.across(), pointer.up());
        }
    }

    @Override
    public boolean shouldRender(CockpitDisplayBlockEntity display, Vec3 camera) {
        Level level = display.getLevel();
        if (level != null && display.shows() == CockpitDisplayBlock.Shows.MAP) {
            display.record(SableClient.toWorld(level, Vec3.atCenterOf(display.getBlockPos())), level.getGameTime());
        }
        return BlockEntityRenderer.super.shouldRender(display, camera);
    }

    @Override
    public void render(CockpitDisplayBlockEntity display, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        CockpitDisplayBlockEntity.Panel panel = display.panel();
        Level level = display.getLevel();
        if (panel == null || level == null) {
            return;
        }
        float width = panel.width();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-display.facing().toYRot()));
        pose.translate(panel.leftX(), 0, panel.leftZ());
        pose.mulPose(Axis.YP.rotation((float) -Math.atan2(panel.rightZ() - panel.leftZ(), panel.rightX() - panel.leftX())));
        CockpitCasing.draw(buffers, pose.last(), width, panel, light);
        Vector3f eye = Sight.eye(pose.last());
        Pointer pointer = pointer(pose.last(), panel);
        if (eye.z > 0) {
            pose.pushPose();
            pose.translate(0, panel.bottom(), 0);
            face(display, level, pose, buffers, width, panel.height(), partialTick, pointer);
            pose.popPose();
        }
        if (panel.desk() > 0 && eye.y - (panel.bottom() - panel.desk()) + eye.z - panel.desk() > 0) {
            pose.pushPose();
            pose.translate(0, panel.bottom() - panel.desk(), panel.desk());
            pose.mulPose(Axis.XP.rotationDegrees(-45));
            if (display.desk() == CockpitDisplayBlockEntity.Desk.AUTOPILOT) {
                AutopilotDeskArt.draw(display, level, buffers, pose, partialTick, pointer);
            } else if (display.desk() == CockpitDisplayBlockEntity.Desk.TILLER) {
                TillerArt.draw(display, level, buffers, pose.last().pose(), partialTick, pointer);
            } else {
                CockpitKeysArt.slope(display, level, buffers, pose.last().pose(), pointer);
            }
            pose.popPose();
        }
        if (pointer != null) {
            pointer(pose, buffers, panel, pointer);
        }
        pose.popPose();
    }

    @Nullable
    private static Pointer pointer(PoseStack.Pose pose, CockpitDisplayBlockEntity.Panel panel) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        Matrix4f toPanel = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.pose()).invertAffine();
        Vector3f eye = toPanel.transformPosition(new Vector3f());
        Vector3f look = toPanel.transformDirection(new Vector3f(0, 0, -1)).normalize();
        double reach = player.blockInteractionRange();
        Pointer best = null;
        double nearest = reach;
        double t = look.z < 0 ? -eye.z / look.z : -1;
        if (t > 0 && t < nearest && within(eye.x + look.x * t, eye.y + look.y * t - panel.bottom(), panel.width(), panel.height())) {
            best = new Pointer(false, eye.x + look.x * t, eye.y + look.y * t - panel.bottom());
            nearest = t;
        }
        if (panel.desk() <= 0) {
            return best;
        }
        double frontY = panel.bottom() - panel.desk();
        double facing = (look.y + look.z) / Math.sqrt(2);
        t = facing < 0 ? -((eye.y - frontY) + (eye.z - panel.desk())) / Math.sqrt(2) / facing : -1;
        double up = ((eye.y + look.y * t - frontY) - (eye.z + look.z * t - panel.desk())) / Math.sqrt(2);
        if (t > 0 && t < nearest && panel.onSlope(eye.x + look.x * t, up)) {
            best = new Pointer(true, eye.x + look.x * t, up);
        }
        return best;
    }

    private static boolean within(double across, double up, double width, double height) {
        return across >= 0 && across <= width && up >= 0 && up <= height;
    }

    private static void pointer(PoseStack pose, MultiBufferSource buffers, CockpitDisplayBlockEntity.Panel panel, Pointer pointer) {
        pose.pushPose();
        if (pointer.onSlope()) {
            pose.translate(0, panel.bottom() - panel.desk(), panel.desk());
            pose.mulPose(Axis.XP.rotationDegrees(-45));
        } else {
            pose.translate(0, panel.bottom(), 0);
        }
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.disc(shapes, matrix, pointer.across(), pointer.up(), POINTER_RING, 12, 15 * LAYER, POINTER_DARK);
        ScreenDrawing.disc(shapes, matrix, pointer.across(), pointer.up(), POINTER, 12, 16 * LAYER, POINTER_LIGHT);
        pose.popPose();
    }

    private static void face(CockpitDisplayBlockEntity display, Level level, PoseStack pose, MultiBufferSource buffers, float width, float height,
                             float partialTick, @Nullable Pointer pointer) {
        switch (display.shows()) {
            case FLIGHT -> flight(display, level, pose, buffers, width, height, attitude(display, partialTick));
            case MAP -> map(display, level, pose, buffers, width, height, attitude(display, partialTick));
            case CAMERA -> camera(display, pose, buffers, width, height, pointer);
            case SYSTEMS -> systems(display, level, pose, buffers, width, height, pointer);
        }
    }

    @Nullable
    private static SableClient.Attitude attitude(CockpitDisplayBlockEntity display, float partialTick) {
        return SableClient.attitude(display, display.facing().getOpposite(), partialTick);
    }

    private static void flight(CockpitDisplayBlockEntity display, Level level, PoseStack pose, MultiBufferSource buffers, float width, float height,
                               @Nullable SableClient.Attitude attitude) {
        ScreenDrawing.rect(ScreenDrawing.shapes(buffers), pose.last().pose(), BEZEL, BEZEL, width - BEZEL, height - BEZEL, LAYER, GLASS);
        float scale = Math.min((width - 2 * BEZEL) / (2 * FlightDisplayRenderer.HALF_WIDTH), (height - 2 * BEZEL) / (2 * FlightDisplayRenderer.HALF_HEIGHT));
        pose.pushPose();
        pose.translate(width / 2, height / 2, 2 * LAYER);
        pose.scale(scale, scale, scale);
        FlightDisplayRenderer.draw(pose, buffers, attitude, display.getBlockPos().asLong() + level.getGameTime(), FlightDisplayRenderer.ASSEMBLE);
        pose.popPose();
    }

    private static void map(CockpitDisplayBlockEntity display, Level level, PoseStack pose, MultiBufferSource buffers, float width, float height,
                            @Nullable SableClient.Attitude attitude) {
        Matrix4f matrix = pose.last().pose();
        VertexConsumer fill = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(fill, matrix, BEZEL, BEZEL, width - BEZEL, height - BEZEL, LAYER, GLASS);
        Vec3 here = SableClient.toWorld(level, Vec3.atCenterOf(display.getBlockPos()));
        double heading = attitude != null ? attitude.heading() : Math.floorMod((int) display.facing().toYRot() + 180, 360);
        Box map = new Box(BEZEL, BEZEL + LINE, width - BEZEL, height - BEZEL - LINE);
        AutopilotBlockEntity autopilot = display.autopilot();
        MovingMap.draw(fill, matrix, map, display.track(), display.range(), autopilot, here, heading, 2 * LAYER);
        Font font = Minecraft.getInstance().font;
        double top = height - BEZEL - LINE / 2;
        double bottom = BEZEL + LINE / 2;
        line(font, pose, buffers, width, top, AutopilotScreenRenderer.state(autopilot, attitude), AutopilotScreenRenderer.GREEN,
            AutopilotScreenRenderer.targets(autopilot), AutopilotScreenRenderer.TARGET);
        Component now = attitude != null ? AutopilotScreenRenderer.now(attitude, here) : Component.empty();
        line(font, pose, buffers, width, bottom, now, AutopilotScreenRenderer.WHITE, Component.translatable("screen.skyliners.autopilot.range", display.range()),
            AutopilotScreenRenderer.GREY);
    }

    private static void line(Font font, PoseStack pose, MultiBufferSource buffers, float width, double y, Component left, int leftColour, Component right,
                             int rightColour) {
        double room = width - 2 * (BEZEL + TEXT_INSET);
        int wanted = font.width(left) + TEXT_GAP + font.width(right);
        float size = (float) Math.min(TEXT, room / wanted);
        ScreenDrawing.text(font, pose, buffers, left, BEZEL + TEXT_INSET, y, TEXT_LIFT, size, leftColour, ScreenDrawing.Align.LEFT);
        ScreenDrawing.text(font, pose, buffers, right, width - BEZEL - TEXT_INSET, y, TEXT_LIFT, size, rightColour, ScreenDrawing.Align.RIGHT);
    }

    private static void systems(CockpitDisplayBlockEntity display, Level level, PoseStack pose, MultiBufferSource buffers, float width, float height,
                                @Nullable Pointer pointer) {
        ScreenDrawing.rect(ScreenDrawing.shapes(buffers), pose.last().pose(), BEZEL, BEZEL, width - BEZEL, height - BEZEL, LAYER, GLASS);
        pose.pushPose();
        pose.translate(0, 0, LAYER);
        CockpitKeysArt.tiles(display, level, buffers, pose.last().pose(), pointer);
        pose.popPose();
    }

    private static void camera(CockpitDisplayBlockEntity display, PoseStack pose, MultiBufferSource buffers, float width, float height,
                               @Nullable Pointer pointer) {
        pose.pushPose();
        pose.translate(0, 0, LAYER);
        boolean buttons = !display.cameraKeysOnSlope();
        int looked = buttons ? Pointer.cameraButton(pointer, display.camera().alongside().size()) : -1;
        TailCameraDisplayRenderer.drawFace(display, pose, buffers, width, height, buttons, looked);
        pose.popPose();
    }

    public static void hideOutline(RenderHighlightEvent.Block event) {
        Level level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(event.getTarget().getBlockPos()).getBlock() instanceof CockpitDisplayBlock) {
            event.setCanceled(true);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(CockpitDisplayBlockEntity display) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(CockpitDisplayBlockEntity display) {
        return new AABB(display.getBlockPos()).inflate(REACH);
    }
}
