package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.EngineCoreBlock;
import dev.skyliners.block.EngineCoreBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class EngineRenderer implements BlockEntityRenderer<EngineCoreBlockEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SEGMENTS = 48;
    private static final int SIDES = 16;
    private static final int LIP_STEPS = 3;
    private static final float PROUD = 0.4F;
    private static final float DEPTH_OUT = 0.02F;
    private static final float GLOW_OUT = 0.03F;
    private static final float FAN_OUT = 0.04F;
    private static final float SPINNER_OUT = 0.045F;
    private static final float IRIS_IN = 0.03F;
    private static final int PETALS = 10;
    private static final int IRIS_RINGS = 4;
    private static final int IRIS_STEPS = 4;
    private static final double IRIS_WIND = 1.2;
    private static final double IRIS_TURN = 0.6;
    private static final float GLOW_FADE_IN = 0.1F;
    private static final float GLOW_IDLE = 0.45F;
    private static final int GLOW_COLOUR = 0xB82A10;
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/intake_glow.png");
    private static final float SPINNER = 0.3F;
    private static final float SPINNER_LENGTH = 0.8F;
    private static final int BLADES = 20;
    private static final float BLADE_ROOT = 0.2F;
    private static final float BLADE_TIP = 0.3F;
    private static final float BLADE_SWEEP = 0.5F;
    private static final int COWL = 0xFFE8ECF0;
    private static final int LIP = 0xFFD3D8DD;
    private static final int DUCT = 0xFF8A9097;
    private static final int DEPTH = 0xFF16181C;
    private static final int BLADE = 0xFF555B63;
    private static final int SPINNER_COLOUR = 0xFFC9CFD6;
    private static final int PETAL = 0xFF4A5058;
    private static final int PETAL_SHADE = 0xFF3C4148;
    private static final int VIEW_DISTANCE = 256;
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];
    private static final float[] CORNER_COS = new float[SIDES + 1];
    private static final float[] CORNER_SIN = new float[SIDES + 1];
    private static final float[] FACING_COS = new float[SIDES];
    private static final float[] FACING_SIN = new float[SIDES];
    private static final float[] IRIS_COS = new float[PETALS * IRIS_STEPS + 1];
    private static final float[] IRIS_SIN = new float[PETALS * IRIS_STEPS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            COS[i] = (float) Math.cos(2 * Math.PI * i / SEGMENTS);
            SIN[i] = (float) Math.sin(2 * Math.PI * i / SEGMENTS);
        }
        for (int i = 0; i <= SIDES; i++) {
            CORNER_COS[i] = (float) Math.cos(2 * Math.PI * (i + 0.5) / SIDES);
            CORNER_SIN[i] = (float) Math.sin(2 * Math.PI * (i + 0.5) / SIDES);
        }
        for (int i = 0; i < SIDES; i++) {
            FACING_COS[i] = (float) Math.cos(2 * Math.PI * (i + 1) / SIDES);
            FACING_SIN[i] = (float) Math.sin(2 * Math.PI * (i + 1) / SIDES);
        }
        for (int i = 0; i <= PETALS * IRIS_STEPS; i++) {
            IRIS_COS[i] = (float) Math.cos(2 * Math.PI * i / (PETALS * IRIS_STEPS));
            IRIS_SIN[i] = (float) Math.sin(2 * Math.PI * i / (PETALS * IRIS_STEPS));
        }
    }

    @Override
    public void render(EngineCoreBlockEntity engine, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        EngineCoreBlockEntity.Intake intake = engine.intake();
        Level level = engine.getLevel();
        if (intake == null || level == null) {
            return;
        }
        Direction nose = engine.getBlockState().getValue(EngineCoreBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-nose.toYRot()));
        pose.translate(-intake.starboard(), intake.up(), 0);
        if (!level.getBlockState(BlockPos.containing(onAxis(engine, intake, -0.5F))).isAir()) {
            intake(engine, intake, level, partialTick, pose, buffers);
        }
        if (ExhaustFlame.burning(engine, level, nose)) {
            ExhaustFlame.draw(engine, level, intake.radius(), partialTick, pose, buffers);
        }
        pose.popPose();
    }

    private static void intake(EngineCoreBlockEntity engine, EngineCoreBlockEntity.Intake intake, Level level, float partialTick,
                               PoseStack pose, MultiBufferSource buffers) {
        int light = SableClient.light(level, BlockPos.containing(onAxis(engine, intake, 0.5F)));
        pose.pushPose();
        pose.translate(0, 0, intake.ahead());
        Painter paint = new Painter(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose.last(), light);
        float radius = intake.radius();
        float mouth = intake.mouth();
        float curl = (radius - mouth) / 2;
        float sides = PROUD * radius - curl;
        cowl(paint, radius, mouth, curl, sides);
        if (Sight.eye(pose.last()).z > 0) {
            inDuct(paint, buffers, pose, engine, partialTick, radius, mouth, sides);
        }
        pose.popPose();
    }

    private static void inDuct(Painter paint, MultiBufferSource buffers, PoseStack pose, EngineCoreBlockEntity engine, float partialTick,
                               float radius, float mouth, float sides) {
        float open = ease(engine.iris(partialTick));
        if (open < 1) {
            iris(paint, mouth, sides - IRIS_IN * radius, open);
        }
        if (open > 0) {
            disc(paint, mouth, DEPTH_OUT * radius, DEPTH);
            fan(paint, mouth, FAN_OUT * radius, engine.fan(partialTick));
            spinner(paint, SPINNER * mouth, SPINNER_OUT * radius);
            glow(buffers.getBuffer(RenderType.eyes(GLOW)), pose.last(), mouth, GLOW_OUT * radius, glowStrength(engine.spool()));
        }
    }

    private static float ease(float open) {
        return open * open * (3 - 2 * open);
    }

    private static float glowStrength(float spool) {
        return Math.min(1, spool / GLOW_FADE_IN) * (GLOW_IDLE + (1 - GLOW_IDLE) * spool);
    }

    private static void cowl(Painter paint, float radius, float mouth, float curl, float sides) {
        band(paint, radius, 0, radius, sides, COWL);
        for (int k = 0; k < LIP_STEPS; k++) {
            double from = Math.PI * k / LIP_STEPS;
            double to = Math.PI * (k + 1) / LIP_STEPS;
            band(paint, mouth + curl + curl * (float) Math.cos(from), sides + curl * (float) Math.sin(from),
                mouth + curl + curl * (float) Math.cos(to), sides + curl * (float) Math.sin(to), LIP);
        }
        band(paint, mouth, sides, mouth, 0, DUCT);
    }

    private static void iris(Painter paint, float mouth, float out, float open) {
        float aperture = mouth * open;
        float[] ring = new float[IRIS_RINGS + 1];
        float[] turnCos = new float[IRIS_RINGS + 1];
        float[] turnSin = new float[IRIS_RINGS + 1];
        for (int i = 0; i <= IRIS_RINGS; i++) {
            ring[i] = mouth + (aperture - mouth) * i / IRIS_RINGS;
            double turn = IRIS_TURN * open + seam(ring[i], mouth);
            turnCos[i] = (float) Math.cos(turn);
            turnSin[i] = (float) Math.sin(turn);
        }
        for (int k = 0; k < PETALS; k++) {
            int colour = k % 2 == 0 ? PETAL : PETAL_SHADE;
            for (int i = 0; i < IRIS_RINGS; i++) {
                for (int j = 0; j < IRIS_STEPS; j++) {
                    int from = k * IRIS_STEPS + j;
                    irisPoint(paint, ring[i], from, turnCos[i], turnSin[i], out, colour);
                    irisPoint(paint, ring[i], from + 1, turnCos[i], turnSin[i], out, colour);
                    irisPoint(paint, ring[i + 1], from + 1, turnCos[i + 1], turnSin[i + 1], out, colour);
                    irisPoint(paint, ring[i + 1], from, turnCos[i + 1], turnSin[i + 1], out, colour);
                }
            }
        }
    }

    private static void irisPoint(Painter paint, float radius, int step, float turnCos, float turnSin, float out, int colour) {
        float cos = IRIS_COS[step] * turnCos - IRIS_SIN[step] * turnSin;
        float sin = IRIS_SIN[step] * turnCos + IRIS_COS[step] * turnSin;
        paint.vertex(radius * cos, radius * sin, out, 0, 0, 1, colour);
    }

    private static double seam(float radius, float mouth) {
        return IRIS_WIND * (1 - radius / mouth);
    }

    private static void glow(VertexConsumer consumer, PoseStack.Pose pose, float mouth, float out, float strength) {
        float red = (GLOW_COLOUR >> 16 & 0xFF) / 255F * strength;
        float green = (GLOW_COLOUR >> 8 & 0xFF) / 255F * strength;
        float blue = (GLOW_COLOUR & 0xFF) / 255F * strength;
        glowVertex(consumer, pose, -mouth, -mouth, out, 0, 1, red, green, blue);
        glowVertex(consumer, pose, mouth, -mouth, out, 1, 1, red, green, blue);
        glowVertex(consumer, pose, mouth, mouth, out, 1, 0, red, green, blue);
        glowVertex(consumer, pose, -mouth, mouth, out, 0, 0, red, green, blue);
    }

    private static void glowVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                                   float red, float green, float blue) {
        consumer.addVertex(pose, x, y, z)
            .setColor(red, green, blue, 1)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, 0, 0, 1);
    }

    private static void fan(Painter paint, float mouth, float out, float turn) {
        double pitch = 2 * Math.PI / BLADES;
        float root = SPINNER * mouth;
        float tip = mouth;
        for (int b = 0; b < BLADES; b++) {
            double middle = turn + b * pitch;
            double sweep = middle + BLADE_SWEEP * pitch;
            paint.flat(root, middle - BLADE_ROOT * pitch, out, BLADE);
            paint.flat(root, middle + BLADE_ROOT * pitch, out, BLADE);
            paint.flat(tip, sweep + BLADE_TIP * pitch, out, BLADE);
            paint.flat(tip, sweep - BLADE_TIP * pitch, out, BLADE);
        }
    }

    private static void spinner(Painter paint, float base, float out) {
        float length = SPINNER_LENGTH * base;
        float across = length / (float) Math.hypot(length, base);
        float ahead = base / (float) Math.hypot(length, base);
        for (int i = 0; i < SEGMENTS; i++) {
            float middleCos = (COS[i] + COS[i + 1]) / 2;
            float middleSin = (SIN[i] + SIN[i + 1]) / 2;
            paint.vertex(base * COS[i], base * SIN[i], out, across * COS[i], across * SIN[i], ahead, SPINNER_COLOUR);
            paint.vertex(base * COS[i + 1], base * SIN[i + 1], out, across * COS[i + 1], across * SIN[i + 1], ahead, SPINNER_COLOUR);
            paint.vertex(0, 0, out + length, across * middleCos, across * middleSin, ahead, SPINNER_COLOUR);
            paint.vertex(0, 0, out + length, across * middleCos, across * middleSin, ahead, SPINNER_COLOUR);
        }
    }

    private static void disc(Painter paint, float radius, float out, int colour) {
        for (int i = 0; i < SEGMENTS; i++) {
            paint.vertex(0, 0, out, 0, 0, 1, colour);
            paint.vertex(radius * COS[i], radius * SIN[i], out, 0, 0, 1, colour);
            paint.vertex(radius * COS[i + 1], radius * SIN[i + 1], out, 0, 0, 1, colour);
            paint.vertex(radius * COS[i + 1], radius * SIN[i + 1], out, 0, 0, 1, colour);
        }
    }

    private static void band(Painter paint, float radiusFrom, float outFrom, float radiusTo, float outTo, int colour) {
        float slope = (float) Math.hypot(radiusTo - radiusFrom, outTo - outFrom);
        float across = (outTo - outFrom) / slope;
        float ahead = (radiusFrom - radiusTo) / slope;
        for (int i = 0; i < SIDES; i++) {
            float nx = across * FACING_COS[i];
            float ny = across * FACING_SIN[i];
            paint.vertex(radiusFrom * CORNER_COS[i], radiusFrom * CORNER_SIN[i], outFrom, nx, ny, ahead, colour);
            paint.vertex(radiusFrom * CORNER_COS[i + 1], radiusFrom * CORNER_SIN[i + 1], outFrom, nx, ny, ahead, colour);
            paint.vertex(radiusTo * CORNER_COS[i + 1], radiusTo * CORNER_SIN[i + 1], outTo, nx, ny, ahead, colour);
            paint.vertex(radiusTo * CORNER_COS[i], radiusTo * CORNER_SIN[i], outTo, nx, ny, ahead, colour);
        }
    }

    private static Vec3 onAxis(EngineCoreBlockEntity engine, EngineCoreBlockEntity.Intake intake, float out) {
        Direction nose = engine.getBlockState().getValue(EngineCoreBlock.FACING);
        return Vec3.atCenterOf(engine.getBlockPos())
            .add(Vec3.atLowerCornerOf(nose.getNormal()).scale(intake.ahead() + out))
            .add(Vec3.atLowerCornerOf(nose.getClockWise().getNormal()).scale(intake.starboard()))
            .add(0, intake.up(), 0);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(EngineCoreBlockEntity engine) {
        AABB core = new AABB(engine.getBlockPos());
        EngineCoreBlockEntity.Intake intake = engine.intake();
        if (intake == null) {
            return core;
        }
        Vec3 middle = onAxis(engine, intake, 0);
        Vec3 nozzle = onAxis(engine, intake, -intake.ahead() - ExhaustFlame.NOZZLE_BEHIND);
        Direction back = engine.getBlockState().getValue(EngineCoreBlock.FACING).getOpposite();
        return core.minmax(new AABB(middle, middle).inflate(intake.radius() * (1 + PROUD)))
            .minmax(ExhaustFlame.bounds(nozzle, back, intake.radius()));
    }

    private record Painter(VertexConsumer consumer, PoseStack.Pose pose, int light) {
        void vertex(float x, float y, float z, float nx, float ny, float nz, int colour) {
            consumer.addVertex(pose, x, y, z)
                .setColor(colour)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
        }

        void flat(float radius, double angle, float out, int colour) {
            vertex(radius * (float) Math.cos(angle), radius * (float) Math.sin(angle), out, 0, 0, 1, colour);
        }
    }
}
