package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.SkywritingBoardBlock;
import dev.skyliners.block.SkywritingBoardBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;

public class SkywritingBoardRenderer implements BlockEntityRenderer<SkywritingBoardBlockEntity> {
    private static final float LIFT = 0.003F;

    @Override
    public void render(SkywritingBoardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!Sight.ahead(pose.last())) {
            return;
        }
        Direction facing = board.getBlockState().getValue(SkywritingBoardBlock.FACING);
        int looked = TouchPanelArt.lookedAt(board);
        int writing = board.shape() == null ? -1 : SkywritingBoardBlock.BUTTONS.indexOf(board.shape());
        boolean works = SkylinersConfig.SKYWRITING.get();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5F, -0.5F, SkywritingBoardBlock.THICKNESS / 16F - 0.5F);
        for (int button = 0; button < SkywritingBoardBlock.BUTTON_TILES.size(); button++) {
            TouchPanelArt.painted(buffers, pose.last(), SkywritingBoardBlock.BUTTON_TILES.get(button), TouchPanelArt.Look.of(button, looked, writing, works),
                LIFT);
        }
        pose.popPose();
    }
}
