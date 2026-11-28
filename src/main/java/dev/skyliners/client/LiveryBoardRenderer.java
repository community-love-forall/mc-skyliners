package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.airframe.Livery;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.LiveryBoardBlock;
import dev.skyliners.block.LiveryBoardBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class LiveryBoardRenderer implements BlockEntityRenderer<LiveryBoardBlockEntity> {
    private static final float LIFT = 0.004F;

    @Override
    public void render(LiveryBoardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = board.getLevel();
        AutopilotBlockEntity autopilot = level == null ? null : LiveryBoardBlock.painted(level, board.getBlockPos());
        swatches(board, autopilot == null ? null : autopilot.livery(), pose, buffers);
        if (autopilot != null) {
            PaintersCradles.draw(level, board.getBlockPos(), autopilot, partialTick, pose, buffers);
        }
    }

    private static void swatches(LiveryBoardBlockEntity board, @Nullable Livery worn, PoseStack pose, MultiBufferSource buffers) {
        Direction facing = board.getBlockState().getValue(LiveryBoardBlock.FACING);
        int looked = TouchPanelArt.lookedAt(board);
        int picked = Livery.swatchPlace(Craft.ZEPPELIN, worn);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5F, -0.5F, LiveryBoardBlock.THICKNESS / 16F - 0.5F);
        for (int swatch = 0; swatch < LiveryBoardBlock.SWATCH_TILES.size(); swatch++) {
            TouchPanelArt.painted(buffers, pose.last(), LiveryBoardBlock.SWATCH_TILES.get(swatch), TouchPanelArt.Look.of(swatch, looked, picked, true),
                LIFT);
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(LiveryBoardBlockEntity board) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 512;
    }

    @Override
    public AABB getRenderBoundingBox(LiveryBoardBlockEntity board) {
        return PaintersCradles.box(board.getLevel(), board.getBlockPos());
    }
}
