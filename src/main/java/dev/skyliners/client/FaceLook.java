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
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

record FaceLook(TextureAtlasSprite sprite, int tintIndex, Direction face, float[] uAcross, float[] vAcross) {
    private static final RandomSource SAME = RandomSource.create();
    private static final float FLAT = 1.0E-6F;

    static FaceLook of(BlockState block, Direction face) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(block);
        SAME.setSeed(0);
        List<BakedQuad> quads = model.getQuads(block, face, SAME, ModelData.EMPTY, null);
        if (quads.isEmpty()) {
            return plain(model.getParticleIcon(ModelData.EMPTY), -1, face);
        }
        BakedQuad quad = quads.get(0);
        int tint = quad.isTinted() ? quad.getTintIndex() : -1;
        int[] data = quad.getVertices();
        float[] u = across(data, face, IQuadTransformer.UV0);
        float[] v = across(data, face, IQuadTransformer.UV0 + 1);
        return u == null || v == null ? plain(quad.getSprite(), tint, face) : new FaceLook(quad.getSprite(), tint, face, u, v);
    }

    private static FaceLook plain(TextureAtlasSprite sprite, int tint, Direction face) {
        return new FaceLook(sprite, tint, face, new float[] {sprite.getU0(), sprite.getU1() - sprite.getU0(), 0},
            new float[] {sprite.getV0(), 0, sprite.getV1() - sprite.getV0()});
    }

    @Nullable
    private static float[] across(int[] data, Direction face, int offset) {
        float[] a = new float[3];
        float[] b = new float[3];
        float[] value = new float[3];
        for (int corner = 0; corner < 3; corner++) {
            int at = corner * IQuadTransformer.STRIDE;
            float x = Float.intBitsToFloat(data[at + IQuadTransformer.POSITION]);
            float y = Float.intBitsToFloat(data[at + IQuadTransformer.POSITION + 1]);
            float z = Float.intBitsToFloat(data[at + IQuadTransformer.POSITION + 2]);
            a[corner] = first(face, x, y, z);
            b[corner] = second(face, x, y, z);
            value[corner] = Float.intBitsToFloat(data[at + offset]);
        }
        float a1 = a[1] - a[0];
        float b1 = b[1] - b[0];
        float a2 = a[2] - a[0];
        float b2 = b[2] - b[0];
        float span = a1 * b2 - a2 * b1;
        if (Math.abs(span) < FLAT) {
            return null;
        }
        float alongA = ((value[1] - value[0]) * b2 - (value[2] - value[0]) * b1) / span;
        float alongB = (a1 * (value[2] - value[0]) - a2 * (value[1] - value[0])) / span;
        return new float[] {value[0] - alongA * a[0] - alongB * b[0], alongA, alongB};
    }

    private static float first(Direction face, float x, float y, float z) {
        return face.getAxis() == Direction.Axis.X ? z : x;
    }

    private static float second(Direction face, float x, float y, float z) {
        return face.getAxis() == Direction.Axis.Y ? z : y;
    }

    float u(float x, float y, float z) {
        return uAcross[0] + uAcross[1] * first(face, x, y, z) + uAcross[2] * second(face, x, y, z);
    }

    float v(float x, float y, float z) {
        return vAcross[0] + vAcross[1] * first(face, x, y, z) + vAcross[2] * second(face, x, y, z);
    }

    int colour(BlockState block, @Nullable Level level, BlockPos at) {
        if (tintIndex < 0 || level == null) {
            return 0xFFFFFFFF;
        }
        return 0xFF000000 | Minecraft.getInstance().getBlockColors().getColor(block, level, at, tintIndex);
    }
}
