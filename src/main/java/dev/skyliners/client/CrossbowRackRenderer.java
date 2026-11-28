package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CrossbowRackBlock;
import dev.skyliners.block.CrossbowRackBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class CrossbowRackRenderer implements BlockEntityRenderer<CrossbowRackBlockEntity> {
    private static final float MIDDLE_Y = 0.45F;
    private static final float FROM_WALL = 0.68F;
    private static final float SIZE = 0.75F;
    private final ItemStack crossbow = new ItemStack(SkylinersRegistry.LASER_CROSSBOW.get());

    @Override
    public void render(CrossbowRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
        int overlay) {
        BlockState state = rack.getBlockState();
        if (!(state.getBlock() instanceof CrossbowRackBlock) || !state.getValue(CrossbowRackBlock.LOADED) || !Sight.ahead(pose.last())) {
            return;
        }
        Direction facing = state.getValue(CrossbowRackBlock.FACING);
        pose.pushPose();
        pose.rotateAround(Axis.YP.rotationDegrees(180 - facing.toYRot()), 0.5F, 0, 0.5F);
        pose.translate(0.5, MIDDLE_Y, FROM_WALL);
        pose.scale(SIZE, SIZE, SIZE);
        Minecraft.getInstance().getItemRenderer().renderStatic(crossbow, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
            rack.getLevel(), 0);
        pose.popPose();
    }
}
