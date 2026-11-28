package dev.skyliners.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class BatchedBuffers {
    private BatchedBuffers() {
    }

    static void register(RegisterRenderBuffersEvent event, RenderType... types) {
        for (RenderType type : types) {
            event.registerRenderBuffer(type);
        }
    }

    static void draw(RenderLevelStageEvent event, RenderType... types) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (RenderType type : types) {
            buffers.endBatch(type);
        }
    }
}
