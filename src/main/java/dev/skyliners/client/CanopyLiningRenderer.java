package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.Skyliners;
import dev.skyliners.block.CanopyLiningBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

public class CanopyLiningRenderer implements BlockEntityRenderer<CanopyLiningBlockEntity> {
    private static final RenderType GLASS_TYPE = RenderType.create(Skyliners.MOD_ID + "_canopy_glass", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, true, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(FlatQuads.WHITE, false, false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setOverlayState(RenderStateShard.OVERLAY)
            .createCompositeState(true));
    private static final int ROUND = 72;
    private static final int ALONG = 12;
    private static final int ACROSS = 3;
    private static final int RIB_STEPS = 12;
    private static final double RIB_HALF = 0.16;
    private static final double RIB_PROUD = 0.06;
    private static final double RIB_DEPTH = 0.1;
    private static final double RIM_RAISE = 0.03;
    private static final double RIM_AHEAD = 0.4;
    private static final double RIM_BEHIND = 0.35;
    private static final double RIM_INSIDE = 0.4;
    private static final double FRONT_RIM_HALF = 0.22;
    private static final double RING_HALF = 0.2;
    private static final double RIVET_STEP = 0.6;
    private static final double RIVET_HALF = 0.035;
    private static final double RIVET_PROUD = 0.012;
    private static final int RIM_LAMPS = 24;
    private static final double LAMP_HALF = 0.04;
    private static final double LAMP_PROUD = 0.01;
    private static final double DOME_HOUSING_ROUND = 0.42;
    private static final double DOME_LENS_ROUND = 0.36;
    private static final double DOME_HOUSING_ALONG = 0.15;
    private static final double DOME_LENS_ALONG = 0.09;
    private static final double DOME_HOUSING_PROUD = 0.02;
    private static final double DOME_LENS_PROUD = 0.04;
    private static final int DOME_STEPS = 8;
    private static final double REACH_MARGIN = 1;
    private static final int VIEW_DISTANCE = 256;
    private static final double STEP = 1e-4;
    private static final double OUTSIDE_AHEAD = 1.5;
    private static final int[] GLASS = {0x60181A1C, 0x9C111214, 0xC80A0A0C, 0xEA040405};
    private static final int SHEEN = 0xFF8C9AA8;
    private static final double SHEEN_UP = 0.35;
    private static final double SHEEN_EDGE = 0.6;
    private static final int RIB_OUTSIDE = 0xFF5A616A;
    private static final int RIB_INSIDE = 0xFF3D4249;
    private static final int RIB_SIDE = 0xFF464C54;
    private static final int RIVET = 0xFF7E858D;
    private static final int LAMP = 0xFFFFB040;
    private static final int DOME_HOUSING = 0xFF2A2E33;
    private static final int DOME_LENS = 0xFFFFF1D6;

    @Override
    public void render(CanopyLiningBlockEntity lining, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        CanopyLiningBlockEntity.Cone cone = lining.cone();
        if (cone == null) {
            return;
        }
        Frame frame = new Frame(cone, lining.nose());
        Vec3 middle = frame.point(0.5, 0, 0);
        float reach = (float) (cone.length() / 2 + cone.baseRadius() + cone.skin() + REACH_MARGIN);
        if (!Sight.ahead(pose.last(), (float) middle.x, (float) middle.y, (float) middle.z, reach)) {
            return;
        }
        int outside = outsideLight(lining, frame, light);
        Lights lights = new Lights(light, outside, LightTexture.pack(Math.max(LightTexture.block(light), LightTexture.block(outside)),
            Math.max(LightTexture.sky(light), LightTexture.sky(outside))));
        PoseStack.Pose at = pose.last();
        VertexConsumer ribs = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
        ribs(ribs, at, frame, lights);
        rivets(ribs, at, frame, light);
        lamps(ribs, at, frame);
        domeLight(ribs, at, frame, light);
        VertexConsumer glass = buffers.getBuffer(GLASS_TYPE);
        glass(glass, at, frame, new Sheen(GLASS[Mth.clamp(lining.darkness(), 0, GLASS.length - 1)], at), lights);
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(CanopyLiningRenderer::registerGlass);
        NeoForge.EVENT_BUS.addListener(CanopyLiningRenderer::drawGlass);
    }

    private static void registerGlass(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(GLASS_TYPE);
    }

    private static void drawGlass(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch(GLASS_TYPE);
        }
    }

    @Override
    public AABB getRenderBoundingBox(CanopyLiningBlockEntity lining) {
        CanopyLiningBlockEntity.Cone cone = lining.cone();
        AABB own = new AABB(lining.getBlockPos());
        if (cone == null) {
            return own;
        }
        double reach = cone.length() + cone.baseRadius() + cone.skin() + REACH_MARGIN + cone.base().length();
        return own.inflate(reach);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    private static int outsideLight(CanopyLiningBlockEntity lining, Frame frame, int inside) {
        if (lining.getLevel() == null) {
            return inside;
        }
        Vec3 ahead = frame.point(2, 0, frame.cone().skin() + OUTSIDE_AHEAD);
        BlockPos spot = BlockPos.containing(Vec3.atLowerCornerOf(lining.getBlockPos()).add(ahead));
        return LevelRenderer.getLightColor(lining.getLevel(), spot);
    }

    private record Lights(int inside, int outside, int both) {
    }

    private record Spot(double along, double radius, double out, double ahead) {
    }

    private record Frame(CanopyLiningBlockEntity.Cone cone, Vec3 base, Vec3 forward, Vec3 right) {
        private static final Vec3 UP = new Vec3(0, 1, 0);

        Frame(CanopyLiningBlockEntity.Cone cone, Direction nose) {
            this(cone, new Vec3(0.5, 0.5, 0.5).add(cone.base()), Vec3.atLowerCornerOf(nose.getNormal()),
                Vec3.atLowerCornerOf(nose.getClockWise().getNormal()));
        }

        Spot spot(double profile, double off) {
            if (profile < 0) {
                return new Spot(profile, spot(0, off).radius(), 1, 0);
            }
            if (profile > 1) {
                Spot edge = spot(1, off);
                return new Spot(edge.along(), edge.radius() * (2 - profile), 0, 1);
            }
            return cone.rounded() ? shoulder(profile, off) : straight(profile, off);
        }

        private Spot shoulder(double profile, double off) {
            double angle = profile * Mth.HALF_PI;
            double deep = cone.length() + off;
            double wide = cone.baseRadius() - cone.tipRadius();
            double out = Math.cos(angle) / wide;
            double ahead = Math.sin(angle) / deep;
            double norm = Math.hypot(out, ahead);
            return new Spot(deep * Math.sin(angle), cone.tipRadius() + off + wide * Math.cos(angle), out / norm, ahead / norm);
        }

        private Spot straight(double profile, double off) {
            double slope = (cone.baseRadius() - cone.tipRadius()) / cone.length();
            double tilt = Math.sqrt(1 + slope * slope);
            double along = profile * (cone.length() + off);
            return new Spot(along, cone.baseRadius() - slope * along + off * tilt, 1 / tilt, slope / tilt);
        }

        Vec3 outward(double round) {
            return right.scale(Math.cos(round)).add(UP.scale(Math.sin(round)));
        }

        Vec3 point(double profile, double round, double off) {
            Spot spot = spot(profile, off);
            return base.add(forward.scale(spot.along())).add(outward(round).scale(spot.radius()));
        }

        Vec3 normal(double profile, double round) {
            Spot spot = spot(profile, 0);
            return outward(round).scale(spot.out()).add(forward.scale(spot.ahead()));
        }

        Vec3 roundward(double round) {
            return outward(round + Mth.HALF_PI);
        }

        double speed(double profile) {
            double from = profile < 1 && profile + STEP > 1 ? profile - STEP : profile;
            Spot a = spot(from, cone.skin());
            Spot b = spot(from + STEP, cone.skin());
            return Math.max(Math.hypot(b.along() - a.along(), b.radius() - a.radius()) / STEP, Mth.EPSILON);
        }

        double past(double profile, double blocks) {
            return profile + blocks / speed(blocks < 0 ? profile - STEP : profile);
        }

        double profileAt(double share) {
            return cone.rounded() ? Math.asin(Mth.clamp(share, 0, 1)) / Mth.HALF_PI : share;
        }
    }

    private record Sheen(int colour, PoseStack.Pose pose) {
        int at(Vec3 point, Vec3 normal) {
            double up = Math.max(normal.y, 0);
            Vector3f seen = pose.pose().transformPosition((float) point.x, (float) point.y, (float) point.z, new Vector3f());
            Vector3f facing = pose.transformNormal(normal.toVector3f(), new Vector3f());
            double across = seen.lengthSquared() < Mth.EPSILON ? 0 : 1 - Math.abs(facing.dot(seen) / seen.length());
            double share = SHEEN_UP * up * up + SHEEN_EDGE * across * across * across;
            return FastColor.ARGB32.lerp((float) Math.min(share, 1), colour, SHEEN);
        }
    }

    private static void glass(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, Sheen sheen, Lights lights) {
        for (int step = 0; step < ALONG + ACROSS; step++) {
            double near = step < ALONG ? (double) step / ALONG : 1 + (double) (step - ALONG) / ACROSS;
            double far = step < ALONG ? (double) (step + 1) / ALONG : 1 + (double) (step + 1 - ALONG) / ACROSS;
            glassRing(consumer, pose, frame, near, far, sheen, lights);
        }
    }

    private static void glassRing(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double near, double far, Sheen sheen, Lights lights) {
        double skin = frame.cone().skin();
        for (int face = 0; face < ROUND; face++) {
            double from = Mth.TWO_PI * face / ROUND;
            double to = Mth.TWO_PI * (face + 1) / ROUND;
            Vec3[] ways = {frame.normal(near, from), frame.normal(far, from), frame.normal(far, to), frame.normal(near, to)};
            Vec3[] points = {frame.point(near, from, skin), frame.point(far, from, skin), frame.point(far, to, skin), frame.point(near, to, skin)};
            for (int corner = 0; corner < points.length; corner++) {
                vertex(consumer, pose, lights.outside(), sheen.at(points[corner], ways[corner]), ways[corner], points[corner]);
            }
            for (int corner = points.length - 1; corner >= 0; corner--) {
                vertex(consumer, pose, lights.inside(), sheen.colour(), ways[corner].scale(-1), points[corner]);
            }
        }
    }

    private static void ribs(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, Lights lights) {
        double skin = frame.cone().skin();
        Layer base = new Layer(-RIM_INSIDE, skin + RIB_PROUD + RIM_RAISE, lights.outside(), lights.inside());
        band(consumer, pose, frame, -RIM_BEHIND, frame.past(0, RIM_AHEAD), base, lights.both());
        onGlass(consumer, pose, frame, new Layer(skin - RIB_DEPTH, skin + RIB_PROUD, lights.outside(), lights.inside()), lights.both());
    }

    private record Layer(double low, double high, int outLight, int inLight) {
        Layer raised() {
            return new Layer(low - RIM_RAISE, high + RIM_RAISE, outLight, inLight);
        }
    }

    private static void onGlass(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, Layer layer, int sides) {
        CanopyLiningBlockEntity.Cone cone = frame.cone();
        double rimEnd = frame.past(0, RIM_AHEAD);
        double frontStart = frame.past(1, -FRONT_RIM_HALF);
        double frontEnd = 1 + FRONT_RIM_HALF / Math.max(frame.spot(1, cone.skin()).radius(), Mth.EPSILON);
        band(consumer, pose, frame, frontStart, frontEnd, layer.raised(), sides);
        if (cone.ringed()) {
            double ring = frame.profileAt(cone.ringAlong());
            band(consumer, pose, frame, frame.past(ring, -RING_HALF), frame.past(ring, RING_HALF), layer.raised(), sides);
        }
        for (int rib = 0; rib < cone.ribs(); rib++) {
            spoke(consumer, pose, frame, Mth.HALF_PI + Mth.TWO_PI * rib / cone.ribs(), rimEnd, frontStart, layer, sides);
        }
    }

    private static void spoke(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double round, double from, double to, Layer layer,
                              int sides) {
        double high = layer.high();
        double low = layer.low();
        Vec3 left = frame.roundward(round);
        for (int step = 0; step < RIB_STEPS; step++) {
            double near = Mth.lerp((double) step / RIB_STEPS, from, to);
            double far = Mth.lerp((double) (step + 1) / RIB_STEPS, from, to);
            double nearHalf = RIB_HALF / frame.spot(near, high).radius();
            double farHalf = RIB_HALF / frame.spot(far, high).radius();
            Vec3 nearOut = frame.normal(near, round);
            Vec3 farOut = frame.normal(far, round);
            quad(consumer, pose, layer.outLight(), RIB_OUTSIDE, nearOut, farOut, frame.point(near, round - nearHalf, high),
                frame.point(far, round - farHalf, high), frame.point(far, round + farHalf, high), frame.point(near, round + nearHalf, high));
            quad(consumer, pose, layer.inLight(), RIB_INSIDE, nearOut.scale(-1), farOut.scale(-1), frame.point(near, round + nearHalf, low),
                frame.point(far, round + farHalf, low), frame.point(far, round - farHalf, low), frame.point(near, round - nearHalf, low));
            quad(consumer, pose, sides, RIB_SIDE, left, left, frame.point(near, round + nearHalf, high),
                frame.point(far, round + farHalf, high), frame.point(far, round + farHalf, low), frame.point(near, round + nearHalf, low));
            quad(consumer, pose, sides, RIB_SIDE, left.scale(-1), left.scale(-1), frame.point(near, round - nearHalf, low),
                frame.point(far, round - farHalf, low), frame.point(far, round - farHalf, high), frame.point(near, round - nearHalf, high));
        }
    }

    private static void band(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double near, double far, Layer layer, int sides) {
        double high = layer.high();
        double low = layer.low();
        for (int face = 0; face < ROUND; face++) {
            double from = Mth.TWO_PI * face / ROUND;
            double to = Mth.TWO_PI * (face + 1) / ROUND;
            bandFace(consumer, pose, frame, near, far, from, to, high, layer.outLight(), RIB_OUTSIDE);
            bandFace(consumer, pose, frame, far, near, from, to, low, layer.inLight(), RIB_INSIDE);
            Vec3 back = alongNormal(frame, near, (from + to) / 2).scale(-1);
            quad(consumer, pose, sides, RIB_SIDE, back, back, frame.point(near, from, high), frame.point(near, to, high),
                frame.point(near, to, low), frame.point(near, from, low));
            Vec3 ahead = alongNormal(frame, far, (from + to) / 2);
            quad(consumer, pose, sides, RIB_SIDE, ahead, ahead, frame.point(far, from, low), frame.point(far, to, low),
                frame.point(far, to, high), frame.point(far, from, high));
        }
    }

    private static void bandFace(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double first, double second, double from, double to,
                                 double off, int light, int colour) {
        double sign = first < second ? 1 : -1;
        vertex(consumer, pose, light, colour, frame.normal(first, from).scale(sign), frame.point(first, from, off));
        vertex(consumer, pose, light, colour, frame.normal(second, from).scale(sign), frame.point(second, from, off));
        vertex(consumer, pose, light, colour, frame.normal(second, to).scale(sign), frame.point(second, to, off));
        vertex(consumer, pose, light, colour, frame.normal(first, to).scale(sign), frame.point(first, to, off));
    }

    private static Vec3 alongNormal(Frame frame, double profile, double round) {
        Spot spot = frame.spot(profile, 0);
        return frame.forward().scale(spot.out()).subtract(frame.outward(round).scale(spot.ahead()));
    }

    private static void rivets(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, int light) {
        CanopyLiningBlockEntity.Cone cone = frame.cone();
        double from = frame.past(0, RIM_AHEAD);
        double to = frame.past(1, -FRONT_RIM_HALF);
        int count = (int) Math.floor(cone.length() / RIVET_STEP);
        for (int rib = 0; rib < cone.ribs(); rib++) {
            double round = Mth.HALF_PI + Mth.TWO_PI * rib / cone.ribs();
            for (int rivet = 1; rivet < count; rivet++) {
                double along = Mth.lerp((double) rivet / count, from, to);
                stud(consumer, pose, frame, along, round, RIVET_HALF, cone.skin() - RIB_DEPTH - RIVET_PROUD, RIVET, light);
            }
        }
        double rimMiddle = frame.past(0, (RIM_AHEAD - RIM_BEHIND) / 2);
        int round = (int) Math.floor(Mth.TWO_PI * cone.baseRadius() / RIVET_STEP);
        for (int rivet = 0; rivet < round; rivet++) {
            stud(consumer, pose, frame, rimMiddle, Mth.TWO_PI * (rivet + 0.5) / round, RIVET_HALF, -RIM_INSIDE - RIVET_PROUD, RIVET, light);
        }
    }

    private static void lamps(VertexConsumer consumer, PoseStack.Pose pose, Frame frame) {
        double along = frame.past(0, RIM_AHEAD / 2);
        for (int lamp = 0; lamp < RIM_LAMPS; lamp++) {
            double round = Mth.TWO_PI * lamp / RIM_LAMPS;
            stud(consumer, pose, frame, along, round, LAMP_HALF, -RIM_INSIDE - LAMP_PROUD, LAMP, LightTexture.FULL_BRIGHT);
        }
    }

    private static void domeLight(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, int light) {
        double along = frame.past(1, -FRONT_RIM_HALF / 2);
        double rimInside = frame.cone().skin() - RIB_DEPTH - RIM_RAISE;
        arc(consumer, pose, frame, along, DOME_HOUSING_ALONG, DOME_HOUSING_ROUND, rimInside - DOME_HOUSING_PROUD, DOME_HOUSING, light);
        arc(consumer, pose, frame, along, DOME_LENS_ALONG, DOME_LENS_ROUND, rimInside - DOME_LENS_PROUD, DOME_LENS, LightTexture.FULL_BRIGHT);
    }

    private static void arc(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double profile, double along, double round, double off,
                            int colour, int light) {
        double alongHalf = along / frame.speed(profile);
        for (int step = 0; step < DOME_STEPS; step++) {
            double from = Mth.HALF_PI - round + 2 * round * step / DOME_STEPS;
            double to = from + 2 * round / DOME_STEPS;
            quad(consumer, pose, light, colour, frame.normal(profile, from).scale(-1), frame.normal(profile, to).scale(-1),
                frame.point(profile - alongHalf, from, off), frame.point(profile - alongHalf, to, off), frame.point(profile + alongHalf, to, off),
                frame.point(profile + alongHalf, from, off));
        }
    }

    private static void stud(VertexConsumer consumer, PoseStack.Pose pose, Frame frame, double profile, double round, double half, double off,
                             int colour, int light) {
        double alongHalf = half / frame.speed(profile);
        double roundHalf = half / frame.spot(profile, off).radius();
        Vec3 in = frame.normal(profile, round).scale(-1);
        quad(consumer, pose, light, colour, in, in, frame.point(profile - alongHalf, round - roundHalf, off),
            frame.point(profile - alongHalf, round + roundHalf, off), frame.point(profile + alongHalf, round + roundHalf, off),
            frame.point(profile + alongHalf, round - roundHalf, off));
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose, int light, int colour, Vec3 nearWay, Vec3 farWay, Vec3 a, Vec3 b, Vec3 c,
                             Vec3 d) {
        vertex(consumer, pose, light, colour, nearWay, a);
        vertex(consumer, pose, light, colour, farWay, b);
        vertex(consumer, pose, light, colour, farWay, c);
        vertex(consumer, pose, light, colour, nearWay, d);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, int light, int colour, Vec3 normal, Vec3 at) {
        consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour).setUv(0.5F, 0.5F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
