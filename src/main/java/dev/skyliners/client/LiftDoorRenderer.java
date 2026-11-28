package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyliners.block.LiftDoorBlock;
import dev.skyliners.block.LiftDoorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

public class LiftDoorRenderer implements BlockEntityRenderer<LiftDoorBlockEntity> {
    private static final double SLIDE = 14 / 16.0;

    @Override
    public void render(LiftDoorBlockEntity door, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = door.getBlockState();
        if (!state.getValue(LiftDoorBlock.SLIDING) || !Sight.ahead(pose.last())) {
            return;
        }
        Direction toward = LiftDoorBlock.slidesToward(state.getValue(LiftDoorBlock.FACING));
        double along = SLIDE * door.openness(DrawingClock.gameTime(partialTick));
        BlockState shut = state.setValue(LiftDoorBlock.OPEN, false).setValue(LiftDoorBlock.SLIDING, false);
        pose.pushPose();
        pose.translate(toward.getStepX() * along, 0, toward.getStepZ() * along);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(shut, pose, buffers, light, overlay, ModelData.EMPTY, null);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(LiftDoorBlockEntity door) {
        return new AABB(door.getBlockPos()).inflate(1, 0, 1);
    }
}
