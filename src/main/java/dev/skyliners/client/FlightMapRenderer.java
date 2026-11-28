package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.block.FlightMapBlock;
import dev.skyliners.block.FlightMapBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class FlightMapRenderer implements BlockEntityRenderer<FlightMapBlockEntity> {
    private static final float FACE = FlightMapBlock.DEPTH / 16F - 0.5F + 0.002F;
    private static final double BEZEL = 0.06;
    private static final float SCALE = (float) ((FlightMapBlock.COLUMNS - 2 * BEZEL) / PassengerScreenRenderer.FLIGHT_MAP_WIDTH);

    @Override
    public boolean shouldRender(FlightMapBlockEntity map, Vec3 camera) {
        PassengerScreenRenderer.follow(map);
        return BlockEntityRenderer.super.shouldRender(map, camera)
            && Sight.facing(map.getBlockPos(), FlightMapBlock.face(map.getBlockState()), FACE, camera, getViewDistance());
    }

    @Override
    public void render(FlightMapBlockEntity map, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = map.getLevel();
        if (level == null) {
            return;
        }
        Direction facing = map.getBlockState().getValue(FlightMapBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.getOpposite().toYRot()));
        pose.translate(-0.5 + FlightMapBlock.COLUMNS / 2.0, 0.5 - FlightMapBlock.ROWS / 2.0, FACE);
        pose.scale(SCALE, SCALE, SCALE);
        PassengerScreenRenderer.drawFlightMap(PassengerScreenRenderer.follow(map), level, pose, buffers);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(FlightMapBlockEntity map) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(FlightMapBlockEntity map) {
        return new AABB(map.getBlockPos()).inflate(Math.max(FlightMapBlock.COLUMNS, FlightMapBlock.ROWS));
    }
}
