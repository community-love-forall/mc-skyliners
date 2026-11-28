package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyliners.block.LegBayBlockEntity;
import dev.skyliners.block.RetractableLegBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

public class LegBayRenderer implements BlockEntityRenderer<LegBayBlockEntity> {
    private static final float UNLOCK = 0.12F;
    private static final float SLEEVE_STEP = 1 / 16F;
    private static final float NARROWEST = 4 / 16F;
    private static final float TUCKED = 1 / 32F;
    private static final float SEEN_PAST = 3;
    private static final int VIEW_DISTANCE = 128;

    private final BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();

    @Override
    public void render(LegBayBlockEntity bay, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = bay.getLevel();
        if (level == null || bay.drawn().isEmpty()) {
            return;
        }
        int footRow = footRow(bay);
        int sleeves = -footRow - 1;
        if (!Sight.ahead(pose.last(), 0.5F, footRow / 2F, 0.5F, sleeves + SEEN_PAST)) {
            return;
        }
        float raised = bay.raised(partialTick);
        float unlocked = Math.min(1, raised / UNLOCK);
        float risen = ease(Mth.clamp((raised - UNLOCK) / (1 - UNLOCK), 0, 1));
        boolean moving = bay.motion().moving() || bay.justLocked();
        int light = LevelRenderer.getLightColor(level, bay.getBlockPos().above(footRow - 1));
        for (RetractableLegBlockEntity.Part part : bay.drawn()) {
            if (part.offset().getY() == footRow) {
                foot(pose, buffers, part, risen * sleeves, light);
            } else if (moving) {
                onSleeve(pose, buffers, part, unlocked, risen, light);
            }
        }
    }

    private static int footRow(LegBayBlockEntity bay) {
        return bay.drawn().stream().mapToInt(part -> part.offset().getY()).min().orElse(-1);
    }

    private void foot(PoseStack pose, MultiBufferSource buffers, RetractableLegBlockEntity.Part part, float rise, int light) {
        pose.pushPose();
        pose.translate(part.offset().getX(), part.offset().getY() + rise, part.offset().getZ());
        blocks.renderSingleBlock(part.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }

    private void onSleeve(PoseStack pose, MultiBufferSource buffers, RetractableLegBlockEntity.Part part, float unlocked, float risen, int light) {
        BlockPos at = part.offset();
        int sleeve = -at.getY() - 1;
        float width = Mth.lerp(unlocked, 1, Math.max(NARROWEST, 1 - 2 * SLEEVE_STEP * (sleeve + 1)));
        float inset = (1 - width) / 2;
        pose.pushPose();
        pose.translate(at.getX() - at.getX() * inset, at.getY() + risen * (sleeve + 1 + TUCKED), at.getZ() - at.getZ() * inset);
        if (at.getX() == 0 && at.getZ() == 0) {
            pose.translate(inset, 0, inset);
            pose.scale(width, 1, width);
        }
        blocks.renderSingleBlock(part.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    @Override
    public boolean shouldRenderOffScreen(LegBayBlockEntity bay) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(LegBayBlockEntity bay) {
        BlockPos pos = bay.getBlockPos();
        return new AABB(pos.getX() - 2, pos.getY() + footRow(bay) - 1, pos.getZ() - 2, pos.getX() + 3, pos.getY() + 2, pos.getZ() + 3);
    }
}
