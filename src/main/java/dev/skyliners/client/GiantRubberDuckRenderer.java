package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.GiantRubberDuckBlock;
import dev.skyliners.block.GiantRubberDuckBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class GiantRubberDuckRenderer implements BlockEntityRenderer<GiantRubberDuckBlockEntity> {
    private static final float RISE_DEPTH = 3.5F;
    private static final float BOB = 0.08F;
    private static final float BOB_SPEED = 0.06F;
    private static final float ROCK = 2.5F;
    private static final float ROCK_SPEED = 0.035F;
    private static final double DRAWN_BEYOND = 1;

    private final BlockRenderDispatcher blocks;
    private final BlockState model = SkylinersRegistry.RUBBER_DUCK.get().defaultBlockState();

    public GiantRubberDuckRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(GiantRubberDuckBlockEntity giant, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (giant.getLevel() == null) {
            return;
        }
        float time = (float) DrawingClock.ticks(partialTick);
        float risen = giant.risen(DrawingClock.gameTime(partialTick));
        Direction facing = giant.getBlockState().getValue(GiantRubberDuckBlock.FACING);
        float scale = (float) GiantRubberDuckBlock.SCALE;
        pose.pushPose();
        pose.translate(0.5, -RISE_DEPTH * (1 - risen) + BOB * risen * Mth.sin(time * BOB_SPEED), 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(ROCK * Mth.sin(time * ROCK_SPEED)));
        pose.scale(scale, scale, scale);
        pose.translate(-0.5, 0, -0.5);
        RubberDuckRenderer.draw(blocks, model, pose, buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(GiantRubberDuckBlockEntity giant) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(GiantRubberDuckBlockEntity giant) {
        double reach = GiantRubberDuckBlock.SCALE / 2 + DRAWN_BEYOND;
        return new AABB(giant.getBlockPos()).inflate(reach, 0, reach).expandTowards(0, reach, 0).expandTowards(0, -RISE_DEPTH, 0);
    }
}
