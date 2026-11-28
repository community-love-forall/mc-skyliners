package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.airframe.Livery;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.ZeppelinFlight;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.LiveryBoardBlock;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

final class PaintersCradles {
    private static final float CRADLE_HALF = 2.5F;
    private static final float CRADLE_DEPTH = 1.4F;
    private static final float RAIL = 1.0F;
    private static final double HANG_OUT = 0.6;
    private static final double HANG_BELOW = 3;
    private static final float ROPE_OFF = 0.15F;
    private static final float ROPE_WIDTH = 0.12F;
    private static final int ROPE_LENGTHS = 12;
    private static final int PLANK = 0xFF8B5A2B;
    private static final int RAIL_WOOD = 0xFF5E3B1C;
    private static final int ROPE = 0xFFD9C79B;
    private static final int PAINT_POT = 0xFF9AA3AD;

    private PaintersCradles() {
    }

    static void draw(Level level, BlockPos from, AutopilotBlockEntity autopilot, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        if (autopilot.craft() != Craft.ZEPPELIN) {
            return;
        }
        long start = autopilot.repaintStart();
        double share = start < 0 ? 1 : (DrawingClock.gameTime(partialTick) - start) / Livery.REPAINT_TICKS;
        if (share >= 0 && share < 1) {
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
            cradles(from, autopilot, share * Livery.sweep(ZeppelinFlight.sizeOf(autopilot)), pose, consumer);
        }
    }

    static AABB box(@Nullable Level level, BlockPos from) {
        AutopilotBlockEntity autopilot = level == null ? null : LiveryBoardBlock.painted(level, from);
        BoundingBox box = autopilot == null ? null : autopilot.frame();
        return box == null ? new AABB(from) : AABB.of(box).inflate(4);
    }

    private static void cradles(BlockPos from, AutopilotBlockEntity autopilot, double reached, PoseStack pose, VertexConsumer consumer) {
        BoundingBox box = autopilot.frame();
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        Direction starboard = nose.getClockWise();
        double tip = Math.max(project(box.minX(), box.minZ(), nose), project(box.maxX() + 1, box.maxZ() + 1, nose));
        double middle = (project(box.minX(), box.minZ(), starboard) + project(box.maxX() + 1, box.maxZ() + 1, starboard)) / 2;
        double along = tip - reached;
        double radius = ZeppelinFlight.sizeOf(autopilot).radiusAt(reached);
        double y = box.minY() + ZeppelinFlight.sizeOf(autopilot).axis() - HANG_BELOW;
        for (int side = -1; side <= 1; side += 2) {
            double across = middle + side * (radius + HANG_OUT + CRADLE_DEPTH / 2);
            double x = along * nose.getStepX() + across * starboard.getStepX();
            double z = along * nose.getStepZ() + across * starboard.getStepZ();
            pose.pushPose();
            pose.translate(x - from.getX(), y - from.getY(), z - from.getZ());
            Cradle cradle = new Cradle(pose.last(), consumer, nose.getAxis() == Direction.Axis.X, side * (starboard.getStepX() + starboard.getStepZ()));
            cradle.draw((float) radius);
            pose.popPose();
        }
    }

    private static double project(double x, double z, Direction way) {
        return x * way.getStepX() + z * way.getStepZ();
    }

    private record Cradle(PoseStack.Pose pose, VertexConsumer consumer, boolean alongX, int out) {
        void draw(float radius) {
            float half = CRADLE_DEPTH / 2;
            part(PLANK, -CRADLE_HALF, CRADLE_HALF, -half, half, -0.15F, 0);
            part(RAIL_WOOD, -CRADLE_HALF, CRADLE_HALF, half - 0.12F, half, 0, RAIL);
            part(PAINT_POT, -0.2F, 0.2F, -0.2F, 0.2F, 0, 0.35F);
            rope(-CRADLE_HALF + 0.1F, radius);
            rope(CRADLE_HALF - 0.1F, radius);
        }

        private void rope(float along, float radius) {
            float lying = radius + ROPE_OFF;
            float fromAxis = (float) (radius + HANG_OUT + CRADLE_DEPTH / 2);
            float axisUp = (float) HANG_BELOW;
            float previousOut = -CRADLE_DEPTH / 2;
            float previousUp = 0;
            for (int k = 1; k <= ROPE_LENGTHS; k++) {
                double round = Math.PI / 2 * (1 - k / (double) ROPE_LENGTHS);
                float nextOut = (float) (lying * Math.sin(round)) - fromAxis;
                float nextUp = (float) (lying * Math.cos(round)) + axisUp;
                ribbon(along, previousOut, previousUp, nextOut, nextUp);
                previousOut = nextOut;
                previousUp = nextUp;
            }
        }

        private void ribbon(float along, float out0, float up0, float out1, float up1) {
            float w = ROPE_WIDTH / 2;
            float a0 = out * out0;
            float a1 = out * out1;
            int lit = LightTexture.FULL_BRIGHT;
            if (alongX) {
                FlatQuads.quad(consumer, pose, lit, ROPE, 0, 1, 0, along - w, up0, a0, along + w, up0, a0, along + w, up1, a1, along - w, up1, a1);
            } else {
                FlatQuads.quad(consumer, pose, lit, ROPE, 0, 1, 0, a0, up0, along - w, a0, up0, along + w, a1, up1, along + w, a1, up1, along - w);
            }
        }

        private void part(int colour, float along0, float along1, float out0, float out1, float y0, float y1) {
            float a = out * out0;
            float b = out * out1;
            float across0 = Math.min(a, b);
            float across1 = Math.max(a, b);
            if (alongX) {
                FlatQuads.box(consumer, pose, LightTexture.FULL_BRIGHT, colour, along0, y0, across0, along1, y1, across1);
            } else {
                FlatQuads.box(consumer, pose, LightTexture.FULL_BRIGHT, colour, across0, y0, along0, across1, y1, along1);
            }
        }
    }
}
