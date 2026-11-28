package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.AutopilotBlockEntity.Lateral;
import dev.skyliners.autopilot.AutopilotBlockEntity.Phase;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.client.PanelArt.Pictures;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class AutopilotRenderer implements BlockEntityRenderer<AutopilotBlockEntity> {
    private static final float PIXEL = 1 / 16F;
    private static final float SIDE = (float) (2 * AutopilotBlock.HEAD_HALF_WIDTH) * PIXEL;
    private static final float RIM = 0.5F * PIXEL;
    private static final double REACH = 12;
    private static final float LAYER = 0.002F;
    private static final float TEXT_LIFT = 0.006F;
    private static final float TEXT = 1 / 56F;
    private static final float TOP_ROW = 11.25F * PIXEL;
    private static final float[] ROWS = {8 * PIXEL, 5 * PIXEL, 2 * PIXEL};
    private static final float LAMP_X = 2.5F * PIXEL;
    private static final float PHASE_X = 7 * PIXEL;
    private static final float LATERAL_X = 11.25F * PIXEL;
    private static final float FIGURES_RIGHT = 13 * PIXEL;
    private static final float LAMP_RADIUS = 1.4F * PIXEL;
    private static final float BIG_PICTURE = 4 * PIXEL;
    private static final float SMALL_PICTURE = 2.75F * PIXEL;

    private static final int CASING = AutopilotScreenRenderer.CASING;
    private static final int GLASS = AutopilotScreenRenderer.GLASS;
    private static final int LAMP_OFF = 0xFF2A2F37;
    private static final int PICTURE_ON = 0xFFFFFFFF;
    private static final int PICTURE_OFF = 0xFF666666;

    private static final String UNSET = "---";

    private static final Icon ALTITUDE = Icon.of("autopilot/altitude");
    private static final Icon SPEED = Icon.of("autopilot/speed");
    private static final Icon HEADING = Icon.of("autopilot/heading");

    private final ControlSurfaceRenderer surfaces;

    public AutopilotRenderer(BlockEntityRendererProvider.Context context) {
        this.surfaces = new ControlSurfaceRenderer(context);
    }

    @Override
    public void render(AutopilotBlockEntity autopilot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        surfaces.render(autopilot, partialTick, pose, buffers, light, overlay);
        pose.pushPose();
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        pose.translate(0.5, AutopilotBlock.HEAD_TOP * PIXEL, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - nose.toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        Vector3f eye = Sight.eye(pose.last());
        if (eye.z > 0 && eye.lengthSquared() < REACH * REACH) {
            pose.translate(-SIDE / 2, -SIDE / 2, 0);
            display(autopilot, pose, buffers);
        }
        pose.popPose();
    }

    private static void display(AutopilotBlockEntity autopilot, PoseStack pose, MultiBufferSource buffers) {
        Matrix4f matrix = pose.last().pose();
        boolean on = autopilot.phase() != Phase.OFF;
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(shapes, matrix, 0, 0, SIDE, SIDE, LAYER, CASING);
        ScreenDrawing.rect(shapes, matrix, RIM, RIM, SIDE - RIM, SIDE - RIM, 2 * LAYER, GLASS);
        int lamp = !on ? LAMP_OFF : autopilot.stuck() ? AutopilotScreenRenderer.AMBER : AutopilotScreenRenderer.GREEN;
        ScreenDrawing.disc(shapes, matrix, LAMP_X, TOP_ROW, LAMP_RADIUS, 12, 3 * LAYER, lamp);
        int tint = on ? PICTURE_ON : PICTURE_OFF;
        boolean circling = autopilot.craft() != Craft.ROCKET && (autopilot.lateral() == Lateral.ORBIT_LEFT || autopilot.lateral() == Lateral.ORBIT_RIGHT);
        Pictures pictures = Pictures.of(autopilot.craft());
        Icon steering = pictures.lateral(shownLateral(autopilot), autopilot.circle());
        picture(buffers, matrix, pictures.phase(autopilot.phase()), PHASE_X, TOP_ROW, BIG_PICTURE, tint);
        picture(buffers, matrix, steering, LATERAL_X, TOP_ROW, BIG_PICTURE, tint);
        picture(buffers, matrix, ALTITUDE, LAMP_X, ROWS[0], SMALL_PICTURE, tint);
        picture(buffers, matrix, SPEED, LAMP_X, ROWS[1], SMALL_PICTURE, tint);
        picture(buffers, matrix, circling ? steering : HEADING, LAMP_X, ROWS[2], SMALL_PICTURE, tint);
        Font font = Minecraft.getInstance().font;
        boolean set = autopilot.targetSpeed() > 0;
        String heading = circling ? String.valueOf(Math.round(autopilot.orbitRadius()))
            : String.format(Locale.ROOT, "%03d", AutopilotBlockEntity.bearing(autopilot.targetHeading()));
        figure(font, pose, buffers, set ? String.valueOf(Math.round(autopilot.targetAltitude())) : UNSET, ROWS[0], on ? PanelArt.GREEN : PanelArt.GREY);
        figure(font, pose, buffers, set ? String.valueOf(Math.round(autopilot.targetSpeed())) : UNSET, ROWS[1], on ? PanelArt.AMBER : PanelArt.GREY);
        figure(font, pose, buffers, set ? heading : UNSET, ROWS[2], !on ? PanelArt.GREY : circling ? PanelArt.MAGENTA : PanelArt.CYAN);
    }

    private static void picture(MultiBufferSource buffers, Matrix4f matrix, Icon icon, float x, float y, float size, int tint) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.text(icon.texture()));
        float half = size / 2;
        float z = 3 * LAYER;
        vertex(consumer, matrix, x - half, y - half, z, 0, 1, tint);
        vertex(consumer, matrix, x + half, y - half, z, 1, 1, tint);
        vertex(consumer, matrix, x + half, y + half, z, 1, 0, tint);
        vertex(consumer, matrix, x - half, y + half, z, 0, 0, tint);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, float u, float v, int colour) {
        consumer.addVertex(matrix, x, y, z).setColor(colour).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
    }

    private static void figure(Font font, PoseStack pose, MultiBufferSource buffers, String figure, float y, int colour) {
        ScreenDrawing.text(font, pose, buffers, Component.literal(figure), FIGURES_RIGHT, y, TEXT_LIFT, TEXT, colour, ScreenDrawing.Align.RIGHT);
    }

    @Override
    public boolean shouldRenderOffScreen(AutopilotBlockEntity autopilot) {
        return surfaces.shouldRenderOffScreen(autopilot);
    }

    @Override
    public int getViewDistance() {
        return surfaces.getViewDistance();
    }

    @Override
    public AABB getRenderBoundingBox(AutopilotBlockEntity autopilot) {
        return surfaces.getRenderBoundingBox(autopilot);
    }

    static Lateral shownLateral(AutopilotBlockEntity autopilot) {
        boolean rocketReturning = autopilot.craft() == Craft.ROCKET && autopilot.lateral() != Lateral.DESTINATION;
        return rocketReturning ? Lateral.HEADING : autopilot.lateral();
    }
}
