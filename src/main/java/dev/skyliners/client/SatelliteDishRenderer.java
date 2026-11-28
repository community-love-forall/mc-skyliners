package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyliners.block.Mount;
import dev.skyliners.exterior.HullFittingBlock;
import dev.skyliners.exterior.SatelliteDishBlock;
import dev.skyliners.exterior.SatelliteDishBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

public class SatelliteDishRenderer implements BlockEntityRenderer<SatelliteDishBlockEntity> {
    private static final float REACH = 1.2F;
    private static final int VIEW_DISTANCE = 160;

    private final BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();

    @Override
    public void render(SatelliteDishBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = entity.getBlockState();
        if (!(state.getBlock() instanceof SatelliteDishBlock block)) {
            return;
        }
        Mount mount = state.getValue(HullFittingBlock.MOUNT);
        float[] pivot = block.pivot(mount);
        if (!Sight.ahead(pose.last(), 0.5F, pivot[1] / 16, 0.5F, REACH * block.dish().scale())) {
            return;
        }
        double time = SatelliteDishBlock.time(entity.getBlockPos(), DrawingClock.gameTime(partialTick));
        pose.pushPose();
        pose.mulPose(block.pose(mount, state.getValue(HullFittingBlock.FACING), block.turn(mount, time)));
        blocks.renderSingleBlock(state.setValue(SatelliteDishBlock.PART, SatelliteDishBlock.Part.DISH), pose, buffers, light, overlay,
            ModelData.EMPTY, null);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(SatelliteDishBlockEntity entity) {
        return new AABB(entity.getBlockPos()).inflate(2);
    }
}
