package dev.skyliners.client;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

record FloorLook(TextureAtlasSprite sprite, int tintIndex) {
    private static final RandomSource SAME = RandomSource.create();

    static FloorLook of(BlockState floor) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(floor);
        SAME.setSeed(0);
        List<BakedQuad> top = model.getQuads(floor, Direction.UP, SAME);
        if (top.isEmpty()) {
            return new FloorLook(model.getParticleIcon(), -1);
        }
        BakedQuad quad = top.get(0);
        return new FloorLook(quad.getSprite(), quad.isTinted() ? quad.getTintIndex() : -1);
    }

    int colour(BlockState floor, @Nullable Level level, BlockPos at) {
        if (tintIndex < 0 || level == null) {
            return 0xFFFFFFFF;
        }
        return 0xFF000000 | Minecraft.getInstance().getBlockColors().getColor(floor, level, at, tintIndex);
    }

    float u(float across) {
        return sprite.getU0() + (sprite.getU1() - sprite.getU0()) * across;
    }

    float v(float down) {
        return sprite.getV0() + (sprite.getV1() - sprite.getV0()) * down;
    }
}
