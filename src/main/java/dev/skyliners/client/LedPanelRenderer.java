package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.LedColour;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.LedSetting;
import dev.skyliners.block.LedStripBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class LedPanelRenderer implements BlockEntityRenderer<LedPanelBlockEntity> {
    private static final ResourceLocation WASH = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/led_wash.png");
    private static final RenderType BARS = glow("led_bars", FlatQuads.WHITE);
    private static final RenderType WASHES = glow("led_washes", WASH);
    private static final float WASH_REACH = 0.9F;
    private static final float WASH_STRENGTH = 0.45F;
    private static final float BAR = LedStripBlock.BAR / 16F;
    private static final float LIFT = 0.004F;
    private static final int VIEW_DISTANCE = 96;
    private static final int CORNER = 5;

    private final Map<LedRing, Glows> glows = new WeakHashMap<>();

    private record Quad(LedRing.Strip strip, Direction facing, float[] corners) {
    }

    private record Glows(List<Quad> bars, List<Quad> washes) {
    }

    private static RenderType glow(String name, ResourceLocation texture) {
        return RenderType.create(Skyliners.MOD_ID + "_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE, false, false, RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.RENDERTYPE_EYES_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .createCompositeState(false));
    }

    static void registerBuffers(RegisterRenderBuffersEvent event) {
        BatchedBuffers.register(event, BARS, WASHES);
    }

    static void drawGlows(RenderLevelStageEvent event) {
        BatchedBuffers.draw(event, BARS, WASHES);
    }

    @Override
    public void render(LedPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = panel.getLevel();
        if (level == null) {
            return;
        }
        double ticks = DrawingClock.ticks(partialTick);
        LedSetting setting = panel.setting();
        if (Sight.ahead(pose.last())) {
            pose.pushPose();
            WideScreenFace.onto(pose, panel.getBlockState());
            LedControlsArt.panel(pose.last().pose(), ScreenDrawing.shapes(buffers), setting, TouchPanelArt.lookedAt(panel), ticks);
            pose.popPose();
        }
        BoundingBox box = panel.box();
        if (box == null || setting.brightness() <= 0) {
            return;
        }
        Glows story = glows.computeIfAbsent(LedRing.of(panel, level, box), LedPanelRenderer::glows);
        PoseStack.Pose last = pose.last();
        Vector3f[] normals = normals(last);
        if (setting.mode().animated()) {
            VertexConsumer bars = buffers.getBuffer(BARS);
            for (Quad quad : story.bars()) {
                bar(bars, last.pose(), normals, quad, setting, ticks);
            }
        }
        VertexConsumer washes = buffers.getBuffer(WASHES);
        for (Quad quad : story.washes()) {
            wash(washes, last.pose(), normals, quad, setting, ticks);
        }
    }

    private static Vector3f[] normals(PoseStack.Pose pose) {
        Vector3f[] normals = new Vector3f[Direction.values().length];
        for (Direction way : Direction.values()) {
            normals[way.get3DDataValue()] = pose.transformNormal(way.getStepX(), way.getStepY(), way.getStepZ(), new Vector3f());
        }
        return normals;
    }

    private static Glows glows(LedRing ring) {
        List<Quad> bars = new ArrayList<>();
        List<Quad> washes = new ArrayList<>();
        for (LedRing.Strip strip : ring.strips()) {
            sides(strip, bars, washes);
        }
        return new Glows(List.copyOf(bars), List.copyOf(washes));
    }

    private static void sides(LedRing.Strip strip, List<Quad> bars, List<Quad> washes) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Quaternionf turn = Axis.YP.rotationDegrees(180 - side.toYRot());
            Matrix4f frame = new Matrix4f().translation(strip.at().getX() + 0.5F, strip.at().getY(), strip.at().getZ() + 0.5F)
                .rotate(turn).translate(-0.5F, 0, -0.5F);
            if (strip.runsAlong(side)) {
                bar(strip, frame, turn, bars);
            }
            if (strip.glowsOn(side)) {
                washes.add(wash(strip, frame, turn));
            }
        }
    }

    private static void bar(LedRing.Strip strip, Matrix4f frame, Quaternionf turn, List<Quad> bars) {
        float y0 = strip.ceiling() ? 1 - BAR : 0;
        float front = BAR + LIFT;
        bars.add(quad(strip, frame, turn, 0, 0, 1, new float[]{0, y0, front, 0, 0}, new float[]{1, y0, front, 0, 0},
            new float[]{1, y0 + BAR, front, 0, 0}, new float[]{0, y0 + BAR, front, 0, 0}));
        if (strip.ceiling()) {
            float under = 1 - BAR - LIFT;
            bars.add(quad(strip, frame, turn, 0, -1, 0, new float[]{0, under, 0, 0, 0}, new float[]{1, under, 0, 0, 0},
                new float[]{1, under, BAR, 0, 0}, new float[]{0, under, BAR, 0, 0}));
        } else {
            float top = BAR + LIFT;
            bars.add(quad(strip, frame, turn, 0, 1, 0, new float[]{0, top, 0, 0, 0}, new float[]{0, top, BAR, 0, 0},
                new float[]{1, top, BAR, 0, 0}, new float[]{1, top, 0, 0, 0}));
        }
    }

    private static Quad wash(LedRing.Strip strip, Matrix4f frame, Quaternionf turn) {
        float near = strip.ceiling() ? 1 - BAR : BAR;
        float far = strip.ceiling() ? near - WASH_REACH : near + WASH_REACH;
        float low = Math.min(near, far);
        float high = Math.max(near, far);
        float lowV = strip.ceiling() ? 1 : 0;
        return quad(strip, frame, turn, 0, 0, 1, new float[]{0, low, LIFT, 0, lowV}, new float[]{1, low, LIFT, 1, lowV},
            new float[]{1, high, LIFT, 1, 1 - lowV}, new float[]{0, high, LIFT, 0, 1 - lowV});
    }

    private static Quad quad(LedRing.Strip strip, Matrix4f frame, Quaternionf turn, float nx, float ny, float nz, float[]... corners) {
        float[] kept = new float[corners.length * CORNER];
        Vector3f at = new Vector3f();
        for (int corner = 0; corner < corners.length; corner++) {
            float[] given = corners[corner];
            frame.transformPosition(given[0], given[1], given[2], at);
            int first = corner * CORNER;
            kept[first] = at.x;
            kept[first + 1] = at.y;
            kept[first + 2] = at.z;
            kept[first + 3] = given[3];
            kept[first + 4] = given[4];
        }
        Vector3f facing = new Vector3f(nx, ny, nz).rotate(turn);
        return new Quad(strip, Direction.getNearest(facing.x, facing.y, facing.z), kept);
    }

    private static void bar(VertexConsumer consumer, Matrix4f pose, Vector3f[] normals, Quad quad, LedSetting setting, double ticks) {
        LedRing.Strip strip = quad.strip();
        LedColour colour = LedLights.colourNow(setting, ticks, strip.ceiling());
        float intensity = LedLights.intensity(setting.mode(), ticks, strip.along(), strip.ceiling());
        float added = colour == setting.colour() ? Math.max(0, intensity - LedLights.ANIMATED_BASE) : intensity;
        if (added > 0) {
            draw(consumer, pose, normals, quad, 0xFF000000 | LedLights.scaled(colour.rgb(), LedLights.share(setting.brightness()) * added));
        }
    }

    private static void wash(VertexConsumer consumer, Matrix4f pose, Vector3f[] normals, Quad quad, LedSetting setting, double ticks) {
        LedRing.Strip strip = quad.strip();
        LedColour colour = LedLights.colourNow(setting, ticks, strip.ceiling());
        float intensity = LedLights.intensity(setting.mode(), ticks, strip.along(), strip.ceiling());
        draw(consumer, pose, normals, quad, 0xFF000000 | LedLights.scaled(colour.rgb(), LedLights.share(setting.brightness()) * intensity * WASH_STRENGTH));
    }

    private static void draw(VertexConsumer consumer, Matrix4f pose, Vector3f[] normals, Quad quad, int argb) {
        Vector3f normal = normals[quad.facing().get3DDataValue()];
        float[] corners = quad.corners();
        for (int at = 0; at < corners.length; at += CORNER) {
            consumer.addVertex(pose, corners[at], corners[at + 1], corners[at + 2])
                .setColor(argb)
                .setUv(corners[at + 3], corners[at + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(normal.x, normal.y, normal.z);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(LedPanelBlockEntity panel) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(LedPanelBlockEntity panel) {
        AABB own = new AABB(panel.getBlockPos());
        BoundingBox box = panel.box();
        return box == null ? own : AABB.of(box).minmax(own);
    }
}
