package dev.skyliners.client;

import com.mojang.math.Transformation;
import dev.skyliners.block.OvalWindowBlock;
import dev.skyliners.block.OvalWindowPieceBlock;
import dev.skyliners.client.ModelQuads.Corner;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class OvalWindowWall {
    static final int WALL_TINT = 1000;
    private static final ModelProperty<BlockState> WALL = new ModelProperty<>();
    private static final long SEED = 42;
    private static final float SLIVER = 1e-4F;
    private static final int QUAD = 4;

    private OvalWindowWall() {
    }

    public static int tint(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (tintIndex < WALL_TINT) {
            return ZeppelinPaint.tint(state, level, pos, tintIndex);
        }
        BlockPos wall = level != null && pos != null ? wallBeside(level, pos, state) : null;
        return wall == null ? -1 : Minecraft.getInstance().getBlockColors().getColor(level.getBlockState(wall), level, wall, tintIndex - WALL_TINT);
    }

    @Nullable
    static BlockPos wallBeside(BlockGetter level, BlockPos pos, BlockState piece) {
        if (!(piece.getBlock() instanceof OvalWindowPieceBlock window) || !window.setByHand(piece)) {
            return null;
        }
        for (BlockPos at : besideWindow(window, pos, piece)) {
            if (isWall(level, at)) {
                return at;
            }
        }
        return null;
    }

    private static List<BlockPos> besideWindow(OvalWindowPieceBlock window, BlockPos pos, BlockState piece) {
        Direction left = window.left(piece);
        List<BlockPos> beside = new ArrayList<>();
        OvalWindowPieceBlock.Size size = window.size(piece);
        for (int row = 0; row < size.rows(); row++) {
            beside.add(window.pieceAt(pos, piece, 0, row).relative(left));
            beside.add(window.pieceAt(pos, piece, size.columns() - 1, row).relative(left.getOpposite()));
        }
        beside.sort(Comparator.comparingDouble(at -> at.distSqr(pos)));
        return beside;
    }

    private static boolean isWall(BlockGetter level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return !(state.getBlock() instanceof OvalWindowPieceBlock) && state.getRenderShape() == RenderShape.MODEL && state.isCollisionShapeFullBlock(level, at)
            && !model(state).getRenderTypes(state, RandomSource.create(SEED), ModelData.EMPTY).contains(RenderType.translucent());
    }

    private static BakedModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    record Patch(Direction side, float depth, float fromA, float fromB, float toA, float toB) {
        Patch turned(Transformation turn) {
            Direction.Axis axis = side.getAxis();
            Vector3f from = turn(turn, point(axis, depth, fromA, fromB));
            Vector3f to = turn(turn, point(axis, depth, toA, toB));
            Direction turnedSide = Direction.rotate(turn.getMatrix(), side);
            Direction.Axis now = turnedSide.getAxis();
            return new Patch(turnedSide, (float) now.choose(from.x(), from.y(), from.z()), Math.min(a(now, from), a(now, to)),
                Math.min(b(now, from), b(now, to)), Math.max(a(now, from), a(now, to)), Math.max(b(now, from), b(now, to)));
        }

        @Nullable
        BakedQuad cut(BakedQuad quad) {
            Direction.Axis axis = side.getAxis();
            int[] data = quad.getVertices();
            float[] a = new float[QUAD];
            float[] b = new float[QUAD];
            float[] u = new float[QUAD];
            float[] v = new float[QUAD];
            for (int k = 0; k < QUAD; k++) {
                int at = k * IQuadTransformer.STRIDE;
                Vector3f corner = new Vector3f(Float.intBitsToFloat(data[at + IQuadTransformer.POSITION]),
                    Float.intBitsToFloat(data[at + IQuadTransformer.POSITION + 1]), Float.intBitsToFloat(data[at + IQuadTransformer.POSITION + 2]));
                a[k] = a(axis, corner);
                b[k] = b(axis, corner);
                u[k] = Float.intBitsToFloat(data[at + IQuadTransformer.UV0]);
                v[k] = Float.intBitsToFloat(data[at + IQuadTransformer.UV0 + 1]);
            }
            float lowA = Math.max(fromA, Math.min(Math.min(a[0], a[1]), Math.min(a[2], a[3])));
            float lowB = Math.max(fromB, Math.min(Math.min(b[0], b[1]), Math.min(b[2], b[3])));
            float highA = Math.min(toA, Math.max(Math.max(a[0], a[1]), Math.max(a[2], a[3])));
            float highB = Math.min(toB, Math.max(Math.max(b[0], b[1]), Math.max(b[2], b[3])));
            float da1 = a[1] - a[0];
            float db1 = b[1] - b[0];
            float da2 = a[2] - a[0];
            float db2 = b[2] - b[0];
            float across = da1 * db2 - da2 * db1;
            if (highA - lowA < SLIVER || highB - lowB < SLIVER || Math.abs(across) < SLIVER) {
                return null;
            }
            TextureAtlasSprite sprite = quad.getSprite();
            float[][] spots = {{lowA, lowB}, {highA, lowB}, {highA, highB}, {lowA, highB}};
            Corner[] corners = new Corner[QUAD];
            for (int k = 0; k < QUAD; k++) {
                float s = ((spots[k][0] - a[0]) * db2 - (spots[k][1] - b[0]) * da2) / across;
                float t = ((spots[k][1] - b[0]) * da1 - (spots[k][0] - a[0]) * db1) / across;
                float atU = u[0] + s * (u[1] - u[0]) + t * (u[2] - u[0]);
                float atV = v[0] + s * (v[1] - v[0]) + t * (v[2] - v[0]);
                corners[k] = new Corner(point(axis, depth, spots[k][0], spots[k][1]), side.step(),
                    (atU - sprite.getU0()) / (sprite.getU1() - sprite.getU0()), (atV - sprite.getV0()) / (sprite.getV1() - sprite.getV0()));
            }
            int tint = quad.isTinted() ? WALL_TINT + quad.getTintIndex() : ModelQuads.NO_TINT;
            return ModelQuads.bake(facingOut(corners), sprite, side, false, tint);
        }

        private Corner[] facingOut(Corner[] corners) {
            Vector3f first = corners[0].at();
            Vector3f made = new Vector3f(corners[1].at()).sub(first).cross(new Vector3f(corners[2].at()).sub(first));
            if (made.dot(side.step()) >= 0) {
                return corners;
            }
            return new Corner[]{corners[3], corners[2], corners[1], corners[0]};
        }
    }

    private static Vector3f point(Direction.Axis axis, float depth, float a, float b) {
        return switch (axis) {
            case X -> new Vector3f(depth, b, a);
            case Y -> new Vector3f(a, depth, b);
            case Z -> new Vector3f(a, b, depth);
        };
    }

    private static float a(Direction.Axis axis, Vector3f point) {
        return axis == Direction.Axis.X ? point.z() : point.x();
    }

    private static float b(Direction.Axis axis, Vector3f point) {
        return axis == Direction.Axis.Y ? point.z() : point.y();
    }

    private static Vector3f turn(Transformation turn, Vector3f point) {
        Vector4f placed = new Vector4f(point, 1);
        turn.transformPosition(placed);
        return new Vector3f(placed.x(), placed.y(), placed.z());
    }

    static final class Baked extends BakedModelWrapper<BakedModel> {
        private final BakedModel steel;
        private final List<Patch> patches;
        private final Map<BlockState, List<List<BakedQuad>>> faces = new ConcurrentHashMap<>();

        Baked(BakedModel weave, BakedModel steel, List<Patch> patches) {
            super(weave);
            this.steel = steel;
            this.patches = patches;
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
            BlockPos wall = patches.isEmpty() ? null : wallBeside(level, pos, state);
            return wall == null ? modelData : modelData.derive().with(WALL, level.getBlockState(wall)).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData extraData,
                                        @Nullable RenderType renderType) {
            BlockState wall = extraData.get(WALL);
            if (wall == null) {
                return originalModel.getQuads(state, side, rand, extraData, renderType);
            }
            List<BakedQuad> steelQuads = steel.getQuads(state, side, rand, extraData, renderType);
            List<BakedQuad> wallQuads = side == null ? List.of() : faces.computeIfAbsent(wall, this::wallFaces).get(side.get3DDataValue());
            if (wallQuads.isEmpty()) {
                return steelQuads;
            }
            List<BakedQuad> all = new ArrayList<>(steelQuads);
            all.addAll(wallQuads);
            return all;
        }

        private List<List<BakedQuad>> wallFaces(BlockState wall) {
            BakedModel model = model(wall);
            List<List<BakedQuad>> wallSides = new ArrayList<>();
            List<List<BakedQuad>> bySide = new ArrayList<>();
            for (Direction side : Direction.values()) {
                wallSides.add(model.getQuads(wall, side, RandomSource.create(SEED), ModelData.EMPTY, null));
                bySide.add(new ArrayList<>());
            }
            for (Patch patch : patches) {
                List<BakedQuad> into = bySide.get(patch.side().get3DDataValue());
                wallSides.get(patch.side().get3DDataValue()).stream().map(patch::cut).filter(cut -> cut != null).forEach(into::add);
            }
            return bySide;
        }
    }
}
