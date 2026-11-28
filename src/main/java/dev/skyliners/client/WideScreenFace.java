package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.block.WideScreenBlock;
import net.minecraft.world.level.block.state.BlockState;

final class WideScreenFace {
    static final double TILTED_HEIGHT = WideScreenBlock.TILTED_HEIGHT;
    private static final float UPRIGHT_FACE = -0.5F + WideScreenBlock.DEPTH / 16F + 0.002F;
    private static final float TILTED_FACE = 0.03F;
    private static final float TILT = 45;

    private WideScreenFace() {
    }

    static double width(BlockState state) {
        return (double) WideScreenBlock.columns(state) / WideScreenBlock.rows(state);
    }

    static double height(BlockState state) {
        return WideScreenBlock.rowHeight(state);
    }

    static void onto(PoseStack pose, BlockState state) {
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(WideScreenBlock.FACING).toYRot()));
        if (state.getValue(WideScreenBlock.TILTED)) {
            pose.mulPose(Axis.XP.rotationDegrees(TILT));
            pose.translate(-0.5, -height(state) / 2, TILTED_FACE);
        } else {
            pose.translate(-0.5, -0.5, UPRIGHT_FACE);
        }
        float scale = WideScreenBlock.rows(state);
        pose.scale(scale, scale, 1);
    }
}
