package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyliners.block.LedConsoleBlock;
import dev.skyliners.block.LedConsoleBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;

public class LedConsoleRenderer implements BlockEntityRenderer<LedConsoleBlockEntity> {
    @Override
    public void render(LedConsoleBlockEntity console, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (SpaceWeatherSky.blackedOut()) {
            return;
        }
        if (console.getLevel() == null) {
            return;
        }
        pose.pushPose();
        WideScreenFace.onto(pose, console.getBlockState());
        LedControlsArt.console(pose.last().pose(), ScreenDrawing.shapes(buffers), console, TouchPanelArt.lookedAt(console),
            DrawingClock.ticks(partialTick));
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(LedConsoleBlockEntity console) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(LedConsoleBlockEntity console) {
        return new AABB(console.getBlockPos()).inflate(LedConsoleBlock.CONSOLE_COLUMNS);
    }
}
