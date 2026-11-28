package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.block.FlagHalyardBlock;
import dev.skyliners.block.FlagHalyardBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class ShipsColoursRenderer implements BlockEntityRenderer<FlagHalyardBlockEntity> {
    private static final float FLY = 20;
    private static final float DEPTH = 10;
    private static final int STRIPS = 24;
    private static final float SWING = 0.9F;
    private static final float WAVES = 1.5F;
    private static final float WAVE_TICKS = 26;
    private static final float BUNDLE = 0.15F;
    private static final float BUNDLE_OVER = 1.2F;
    private static final float UNDER_TRUCK = 0.25F;
    private static final float HALYARD_OUT = 0.16F;
    private static final float HALYARD_WIDTH = 0.04F;
    private static final int HALYARD = 0xFFD9C79B;
    private static final int VIEW_DISTANCE = 512;

    @Override
    public void render(FlagHalyardBlockEntity halyard, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = halyard.getLevel();
        if (level == null) {
            return;
        }
        Direction fly = halyard.getBlockState().getValue(FlagHalyardBlock.FACING);
        float top = 1 + FlagHalyardBlock.staffHeight(level, halyard.getBlockPos()) - UNDER_TRUCK;
        PoseStack.Pose last = pose.last();
        float x = 0.5F + fly.getStepX() * HALYARD_OUT;
        float z = 0.5F + fly.getStepZ() * HALYARD_OUT;
        FlatQuads.box(buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE)), last, light, HALYARD,
            x - HALYARD_WIDTH, 0.3F, z - HALYARD_WIDTH, x + HALYARD_WIDTH, top + UNDER_TRUCK / 2, z + HALYARD_WIDTH);
        if (!halyard.flying()) {
            return;
        }
        float hoist = smooth(halyard.hoist(DrawingClock.gameTime(partialTick)));
        float size = Math.max(BUNDLE, hoist);
        Flag flag = new Flag(fly, Mth.lerp(hoist, BUNDLE_OVER + DEPTH * BUNDLE, top), size, (float) DrawingClock.ticks(partialTick) / WAVE_TICKS);
        BannerQuads.layers(buffers, halyard.base(), halyard.patterns(), (consumer, colour) -> strips(flag, last, consumer, colour, light));
    }

    private static float smooth(float share) {
        return share * share * (3 - 2 * share);
    }

    private record Flag(Direction fly, float top, float size, float waves) {
        float along(float share) {
            return HALYARD_OUT + share * FLY * size;
        }

        float swing(float share) {
            return SWING * size * share * Mth.sin((float) (2 * Math.PI * (WAVES * share - waves)));
        }
    }

    private static void strips(Flag flag, PoseStack.Pose pose, VertexConsumer consumer, int colour, int light) {
        for (int strip = 0; strip < STRIPS; strip++) {
            strip(flag, pose, consumer, colour, light, strip / (float) STRIPS, (strip + 1) / (float) STRIPS);
        }
    }

    private static void strip(Flag flag, PoseStack.Pose pose, VertexConsumer consumer, int colour, int light, float from, float to) {
        Direction fly = flag.fly();
        Direction side = fly.getClockWise();
        float bottom = flag.top() - DEPTH * flag.size();
        float slope = (flag.swing(to) - flag.swing(from)) / (flag.along(to) - flag.along(from));
        float length = Mth.sqrt(1 + slope * slope);
        float nx = (side.getStepX() - fly.getStepX() * slope) / length;
        float nz = (side.getStepZ() - fly.getStepZ() * slope) / length;
        corner(flag, pose, consumer, colour, light, nx, nz, from, flag.top(), 0);
        corner(flag, pose, consumer, colour, light, nx, nz, from, bottom, 1);
        corner(flag, pose, consumer, colour, light, nx, nz, to, bottom, 1);
        corner(flag, pose, consumer, colour, light, nx, nz, to, flag.top(), 0);
    }

    private static void corner(Flag flag, PoseStack.Pose pose, VertexConsumer consumer, int colour, int light, float nx, float nz,
                               float share, float y, float across) {
        Direction fly = flag.fly();
        Direction side = fly.getClockWise();
        float along = flag.along(share);
        float swing = flag.swing(share);
        consumer.addVertex(pose, 0.5F + fly.getStepX() * along + side.getStepX() * swing, y, 0.5F + fly.getStepZ() * along + side.getStepZ() * swing)
            .setColor(colour)
            .setUv(BannerQuads.FACE_LEFT + across * BannerQuads.FACE_WIDTH, BannerQuads.FACE_TOP + share * BannerQuads.FACE_HEIGHT)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, nx, 0, nz);
    }

    @Override
    public boolean shouldRenderOffScreen(FlagHalyardBlockEntity halyard) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(FlagHalyardBlockEntity halyard) {
        return new AABB(halyard.getBlockPos()).inflate(FLY + 2);
    }
}
