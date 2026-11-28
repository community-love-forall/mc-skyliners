package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.ControlSurfaces;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

public class ControlSurfaceRenderer implements BlockEntityRenderer<AutopilotBlockEntity> {
    private static final float MOST_SWING = 25;
    private static final float GAP = 1 / 16F;
    private static final double EASE = 8;
    private static final double LONGEST_FRAME = 0.25;
    private static final int VIEW_DISTANCE = 256;
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final float ROD = 0.3F;
    private static final float HINGE_SLOT = 0.12F;
    private static final int BRACKET_EVERY = 2;
    private static final float BRACKET_WIDTH = 0.18F;
    private static final float BRACKET_SIZE = 0.42F;
    private static final int ROD_COLOUR = 0xFF4A5058;
    private static final int BRACKET_COLOUR = 0xFF3C4148;

    private final BlockRenderDispatcher blocks;
    private final Map<AutopilotBlockEntity, Swing> swings = new WeakHashMap<>();

    private static final class Swing {
        final Map<ControlSurfaces.Axis, Double> shown = new EnumMap<>(ControlSurfaces.Axis.class);
        long drawnAt = System.nanoTime();
    }

    public ControlSurfaceRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(AutopilotBlockEntity autopilot, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        ControlSurfaces surfaces = autopilot.surfaces();
        List<ControlSurfaces.Panel> panels = surfaces.panels();
        Level level = autopilot.getLevel();
        if (panels.isEmpty() || level == null) {
            return;
        }
        Swing swing = ease(autopilot, surfaces);
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-nose.toYRot()));
        for (ControlSurfaces.Panel panel : panels) {
            if (!inSight(pose, panel)) {
                continue;
            }
            float swung = (float) (MOST_SWING * panel.way() * swing.shown.getOrDefault(panel.axis(), 0.0));
            int light = SableClient.light(level, BlockPos.containing(behind(autopilot, nose, panel)));
            panel(pose, buffers, panel, swung, light);
        }
        pose.popPose();
    }

    private static boolean inSight(PoseStack pose, ControlSurfaces.Panel panel) {
        float middleX = (float) -(panel.inner().x + panel.outer().x) / 2;
        float width = (float) Math.abs(panel.outer().x - panel.inner().x);
        float radius = (width + panel.rows()) / 2 + 1;
        return Sight.ahead(pose.last(), middleX, (float) panel.inner().y, (float) panel.inner().z - panel.rows() / 2F, radius);
    }

    private Swing ease(AutopilotBlockEntity autopilot, ControlSurfaces surfaces) {
        Swing swing = swings.computeIfAbsent(autopilot, ignored -> new Swing());
        long now = System.nanoTime();
        double seconds = Math.min(LONGEST_FRAME, (now - swing.drawnAt) / 1e9);
        swing.drawnAt = now;
        double share = 1 - Math.exp(-EASE * seconds);
        for (ControlSurfaces.Axis axis : ControlSurfaces.Axis.values()) {
            double shown = swing.shown.getOrDefault(axis, 0.0);
            swing.shown.put(axis, shown + (surfaces.deflection(axis) - shown) * share);
        }
        return swing;
    }

    private void panel(PoseStack pose, MultiBufferSource buffers, ControlSurfaces.Panel panel, float swung, int light) {
        float out = (float) Math.signum(panel.inner().x - panel.outer().x);
        int width = (int) Math.round(Math.abs(panel.outer().x - panel.inner().x));
        pose.pushPose();
        pose.translate(-panel.inner().x, panel.inner().y, panel.inner().z);
        hinge(new Painter(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose.last(), light), out, width);
        pose.mulPose(Axis.XP.rotationDegrees(swung));
        pose.translate(out * GAP, 0, -HINGE_SLOT);
        pose.scale((width - 2 * GAP) / width, 1, 1);
        for (int across = 0; across < width; across++) {
            for (int row = 0; row < panel.rows(); row++) {
                pose.pushPose();
                pose.translate(out > 0 ? across : -across - 1, -0.5, -row - 1);
                blocks.renderSingleBlock(panel.look(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static void hinge(Painter paint, float out, int width) {
        float half = ROD / 2;
        paint.box(Math.min(0, out * width), -half, -half, Math.max(0, out * width), half, half, ROD_COLOUR);
        float bracket = BRACKET_SIZE / 2;
        int gaps = Math.max(1, Math.round((float) width / BRACKET_EVERY));
        for (int i = 0; i <= gaps; i++) {
            float middle = out * Mth.clamp((float) width * i / gaps, BRACKET_WIDTH / 2, width - BRACKET_WIDTH / 2);
            paint.box(middle - BRACKET_WIDTH / 2, -bracket, -bracket, middle + BRACKET_WIDTH / 2, bracket, bracket, BRACKET_COLOUR);
        }
    }

    private static Vec3 behind(AutopilotBlockEntity autopilot, Direction nose, ControlSurfaces.Panel panel) {
        Vec3 middle = panel.inner().add(panel.outer()).scale(0.5).add(0, 0, -panel.rows() - 0.5);
        return inLevel(autopilot, nose, middle);
    }

    private static Vec3 inLevel(AutopilotBlockEntity autopilot, Direction nose, Vec3 point) {
        Vec3 ahead = Vec3.atLowerCornerOf(nose.getNormal());
        Vec3 starboard = Vec3.atLowerCornerOf(nose.getClockWise().getNormal());
        return Vec3.atCenterOf(autopilot.getBlockPos()).add(starboard.scale(point.x)).add(0, point.y, 0).add(ahead.scale(point.z));
    }

    private record Painter(VertexConsumer consumer, PoseStack.Pose pose, int light) {
        void box(float x0, float y0, float z0, float x1, float y1, float z1, int colour) {
            quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, colour);
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, colour);
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, colour);
            quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1, colour);
            quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0, colour);
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, colour);
        }

        private void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                          float dx, float dy, float dz, float nx, float ny, float nz, int colour) {
            vertex(ax, ay, az, nx, ny, nz, colour);
            vertex(bx, by, bz, nx, ny, nz, colour);
            vertex(cx, cy, cz, nx, ny, nz, colour);
            vertex(dx, dy, dz, nx, ny, nz, colour);
        }

        private void vertex(float x, float y, float z, float nx, float ny, float nz, int colour) {
            consumer.addVertex(pose, x, y, z)
                .setColor(colour)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(AutopilotBlockEntity autopilot) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(AutopilotBlockEntity autopilot) {
        AABB box = new AABB(autopilot.getBlockPos());
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        for (ControlSurfaces.Panel panel : autopilot.surfaces().panels()) {
            for (Vec3 end : new Vec3[]{panel.inner(), panel.outer()}) {
                Vec3 at = inLevel(autopilot, nose, end);
                box = box.minmax(new AABB(at, at).inflate(panel.rows() + 1));
            }
        }
        return box;
    }
}
