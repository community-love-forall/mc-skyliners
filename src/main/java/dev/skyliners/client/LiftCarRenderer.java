package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.block.LiftMachineBlockEntity;
import dev.skyliners.entity.LiftCar;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

public class LiftCarRenderer extends EntityRenderer<LiftCar> {
    private static final float HALF = 1.45F;
    private static final float FLOOR = 0.15F;
    private static final float HEIGHT = 2.95F;
    private static final float FLOOR_PROUD = 0.01F;
    private static final float POST = 0.06F;
    private static final float RAIL_UP = 1.0F;
    private static final float RAIL = 0.04F;
    private static final int RIBS = 7;
    private static final float RIB = 0.08F;
    private static final float LIGHT_HALF = 0.7F;
    private static final int FLOOR_STEEL = 0xFF3A3F46;
    private static final int RIB_STEEL = 0xFF5A6068;
    private static final int POST_STEEL = 0xFF9AA3AD;
    private static final int CEILING = 0xFF2A2E33;
    private static final int LAMP = 0xFFFFF4E0;
    private static final double SEEN = 96;

    public LiftCarRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(LiftCar car, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return car.distanceToSqr(cameraX, cameraY, cameraZ) < SEEN * SEEN;
    }

    @Override
    public void render(LiftCar car, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-back(car).toYRot()));
        PoseStack.Pose last = pose.last();
        FlatQuads.box(consumer, last, light, FLOOR_STEEL, -HALF, -FLOOR, -HALF, HALF, FLOOR_PROUD, HALF);
        float step = 2 * HALF / RIBS;
        for (int rib = 0; rib < RIBS; rib++) {
            float at = -HALF + step * (rib + 0.5F);
            FlatQuads.box(consumer, last, light, RIB_STEEL, -HALF + POST, FLOOR_PROUD, at - RIB / 2, HALF - POST, FLOOR_PROUD + 0.02F, at + RIB / 2);
        }
        for (int corner = 0; corner < 4; corner++) {
            float x = (corner & 1) == 0 ? -HALF + POST : HALF - POST;
            float z = (corner & 2) == 0 ? -HALF + POST : HALF - POST;
            FlatQuads.box(consumer, last, light, POST_STEEL, x - POST, 0, z - POST, x + POST, HEIGHT, z + POST);
        }
        roof(consumer, last, light);
        FlatQuads.box(consumer, last, light, POST_STEEL, -HALF + POST, RAIL_UP - RAIL, HALF - 3 * POST, HALF - POST, RAIL_UP + RAIL, HALF - POST);
        FlatQuads.box(consumer, last, LightTexture.FULL_BRIGHT, LAMP, -LIGHT_HALF, HEIGHT - 0.06F, -LIGHT_HALF, LIGHT_HALF, HEIGHT - 0.04F, LIGHT_HALF);
        pose.popPose();
        super.render(car, yaw, partialTick, pose, buffers, light);
    }

    private static Direction back(LiftCar car) {
        if (!(car.level().getBlockEntity(car.machine()) instanceof LiftMachineBlockEntity lift)) {
            return Direction.SOUTH;
        }
        List<LiftMachineBlockEntity.Landing> landings = lift.landings();
        if (landings.isEmpty()) {
            return Direction.SOUTH;
        }
        BlockPos door = landings.getFirst().door();
        return Direction.getNearest(door.getX(), 0, door.getZ()).getOpposite();
    }

    private static void roof(VertexConsumer consumer, PoseStack.Pose last, int light) {
        FlatQuads.box(consumer, last, light, POST_STEEL, -HALF, HEIGHT, -HALF, HALF, HEIGHT + 2 * POST, -HALF + 2 * POST);
        FlatQuads.box(consumer, last, light, POST_STEEL, -HALF, HEIGHT, HALF - 2 * POST, HALF, HEIGHT + 2 * POST, HALF);
        FlatQuads.box(consumer, last, light, POST_STEEL, -HALF, HEIGHT, -HALF, -HALF + 2 * POST, HEIGHT + 2 * POST, HALF);
        FlatQuads.box(consumer, last, light, POST_STEEL, HALF - 2 * POST, HEIGHT, -HALF, HALF, HEIGHT + 2 * POST, HALF);
        FlatQuads.box(consumer, last, light, CEILING, -HALF + 2 * POST, HEIGHT - 0.04F, -HALF + 2 * POST, HALF - 2 * POST, HEIGHT, HALF - 2 * POST);
    }

    @Override
    public ResourceLocation getTextureLocation(LiftCar car) {
        return FlatQuads.WHITE;
    }
}
