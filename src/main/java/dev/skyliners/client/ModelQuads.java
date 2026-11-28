package dev.skyliners.client;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.lighting.QuadLighter;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.joml.Vector3f;

final class ModelQuads {
    static final int NO_TINT = -1;

    private ModelQuads() {
    }

    record Corner(Vector3f at, Vector3f normal, float u, float v) {
    }

    static BakedQuad bake(Corner[] quad, TextureAtlasSprite sprite, Direction side, boolean round) {
        return bake(quad, sprite, side, round, NO_TINT);
    }

    static BakedQuad bake(Corner[] quad, TextureAtlasSprite sprite, Direction side, boolean round, int tint) {
        return bake(quad, sprite, side, round, !round, tint);
    }

    static BakedQuad bakeEven(Corner[] quad, TextureAtlasSprite sprite, Direction side) {
        return bake(quad, sprite, side, false, false, NO_TINT);
    }

    private static BakedQuad bake(Corner[] quad, TextureAtlasSprite sprite, Direction side, boolean round, boolean darkened, int tint) {
        QuadBakingVertexConsumer builder = new QuadBakingVertexConsumer();
        builder.setSprite(sprite);
        builder.setTintIndex(tint);
        builder.setDirection(side);
        builder.setShade(!round);
        builder.setHasAmbientOcclusion(darkened);
        for (Corner corner : quad) {
            Vector3f n = corner.normal();
            int grey = round ? Math.round(255 * QuadLighter.calculateShade(n.x(), n.y(), n.z(), false)) : 255;
            builder.addVertex(corner.at().x(), corner.at().y(), corner.at().z()).setColor(grey, grey, grey, 255)
                .setUv(sprite.getU(corner.u()), sprite.getV(corner.v())).setUv2(0, 0).setNormal(n.x(), n.y(), n.z());
        }
        return builder.bakeQuad();
    }
}
