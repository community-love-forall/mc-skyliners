package dev.skyliners.client;

import dev.skyliners.Skyliners;
import dev.skyliners.block.Lining;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

public final class ShellModel implements IUnbakedGeometry<ShellModel> {
    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "shell");
    public static final IGeometryLoader<ShellModel> READER = (json, context) ->
        new ShellModel(GsonHelper.getAsBoolean(json, "single_pane", false), GsonHelper.getAsInt(json, "tint_index", -1),
            GsonHelper.getAsInt(json, "lining_tint_index", -1), GsonHelper.getAsBoolean(json, "always_lit", false));
    private static final ModelProperty<Integer> CONTEXT = new ModelProperty<>();
    private static final ModelProperty<Integer> OUTER_SIDES = new ModelProperty<>();
    private static final ModelProperty<Integer> OUTSIDE_LIGHT = new ModelProperty<>();
    private static final double OUTSIDE_COSINE = 0.1;
    private static final Lining.Look[] LOOKS = Lining.Look.values();
    private static final int TURNS = 4;
    private static final int ALWAYS_LIT = LightTexture.pack(12, 15);

    private final boolean singlePane;
    private final int tintIndex;
    private final int liningTintIndex;

    private final boolean alwaysLit;

    private ShellModel(boolean singlePane, int tintIndex, int liningTintIndex, boolean alwaysLit) {
        this.singlePane = singlePane;
        this.tintIndex = tintIndex;
        this.liningTintIndex = liningTintIndex;
        this.alwaysLit = alwaysLit;
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter,
                           ModelState modelState, ItemOverrides overrides) {
        TextureAtlasSprite skin = spriteGetter.apply(context.getMaterial("skin"));
        TextureAtlasSprite particle = spriteGetter.apply(context.getMaterial("particle"));
        List<TextureAtlasSprite> skins = new ArrayList<>(List.of(skin));
        for (int more = 1; context.hasMaterial("skin" + more); more++) {
            skins.add(spriteGetter.apply(context.getMaterial("skin" + more)));
        }
        boolean lining = context.hasMaterial("lining");
        TextureAtlasSprite outside = context.hasMaterial("outside") ? spriteGetter.apply(context.getMaterial("outside")) : null;
        TextureAtlasSprite[] looks = new TextureAtlasSprite[LOOKS.length];
        for (Lining.Look look : LOOKS) {
            looks[look.ordinal()] = look == Lining.Look.SKIN || !lining ? skin : spriteGetter.apply(context.getMaterial(texture(look)));
        }
        ResourceLocation hint = context.getRenderTypeHint();
        RenderTypeGroup group = hint != null ? context.getRenderType(hint) : RenderTypeGroup.EMPTY;
        RenderType renderType = group.isEmpty() ? RenderType.solid() : group.block();
        return new Baked(looks, skins, outside, lining, particle, renderType, context.getTransforms(), context.useAmbientOcclusion(), singlePane,
            tintIndex, liningTintIndex, alwaysLit);
    }

    private static String texture(Lining.Look look) {
        return switch (look) {
            case SKIN -> "skin";
            case SIDEWALL -> "lining";
            case CEILING -> "lining_ceiling";
            case FLOOR -> "lining_floor";
            case DADO -> "lining_dado";
            case REVEAL, REVEAL_LEFT -> "lining_reveal";
            case REVEAL_PAIR -> "lining_reveal_pair";
            case REVEAL_HEAD -> "lining_reveal_head";
            case REVEAL_SILL -> "lining_reveal_sill";
            case DADO_SILL -> "lining_dado_sill";
        };
    }

    private static final class Baked implements IDynamicBakedModel {
        private static final int LINED_SHIFT = 11;
        private static final int CONTEXT_SHIFT = 32;
        private final List<AtomicReferenceArray<Shape>> shapes = new ArrayList<>();
        private final Map<Long, Shape> lined = new ConcurrentHashMap<>();
        private final TextureAtlasSprite[] looks;
        private final List<TextureAtlasSprite> skins;
        @Nullable
        private final TextureAtlasSprite outside;
        private final boolean lining;
        private final TextureAtlasSprite particle;
        private final ChunkRenderTypeSet renderTypes;
        private final ItemTransforms transforms;
        private final boolean ambientOcclusion;
        private final boolean singlePane;
        private final int tintIndex;
        private final int liningTintIndex;
        private final boolean alwaysLit;
        private final AtomicReferenceArray<List<List<BakedQuad>>> panes = new AtomicReferenceArray<>(ShellGeometry.COUNT);
        private volatile List<List<BakedQuad>> wholePane;

        private record Shape(List<List<BakedQuad>> quads, List<List<BakedQuad>> wholeCulled) {
        }

        Baked(TextureAtlasSprite[] looks, List<TextureAtlasSprite> skins, @Nullable TextureAtlasSprite outside, boolean lining, TextureAtlasSprite particle,
              RenderType renderType, ItemTransforms transforms, boolean ambientOcclusion, boolean singlePane, int tintIndex, int liningTintIndex,
              boolean alwaysLit) {
            this.looks = looks;
            this.skins = skins;
            this.outside = outside;
            for (int way = 0; way < ways(); way++) {
                shapes.add(new AtomicReferenceArray<>(ShellGeometry.COUNT));
            }
            this.lining = lining;
            this.particle = particle;
            this.renderTypes = ChunkRenderTypeSet.of(renderType);
            this.transforms = transforms;
            this.ambientOcclusion = ambientOcclusion;
            this.singlePane = singlePane;
            this.tintIndex = tintIndex;
            this.liningTintIndex = liningTintIndex;
            this.alwaysLit = alwaysLit;
        }

        private List<List<BakedQuad>> pane(int shape) {
            List<List<BakedQuad>> baked = panes.get(shape);
            if (baked == null) {
                double[] out = ShellGeometry.outward(shape);
                double[] onCut = onCut(shape);
                baked = bothWays(shape, face -> looksOut(face.side(), onCut, out));
                panes.set(shape, baked);
            }
            return baked;
        }

        private List<List<BakedQuad>> wholePane() {
            List<List<BakedQuad>> baked = wholePane;
            if (baked == null) {
                baked = bothWays(ShellGeometry.WHOLE, face -> true);
                wholePane = baked;
            }
            return baked;
        }

        private List<List<BakedQuad>> bothWays(int shape, Predicate<ShellGeometry.Face> drawn) {
            int rest = Direction.values().length;
            List<List<BakedQuad>> bySide = new ArrayList<>();
            for (int k = 0; k <= rest; k++) {
                bySide.add(new ArrayList<>());
            }
            for (ShellGeometry.Face face : ShellGeometry.faces(shape)) {
                if (drawn.test(face)) {
                    List<BakedQuad> quads = bySide.get(face.side() == null ? rest : face.side().get3DDataValue());
                    quads.addAll(even(face.corners(), face.nx(), face.ny(), face.nz(), face.facing()));
                    List<float[]> back = new ArrayList<>(face.corners());
                    Collections.reverse(back);
                    quads.addAll(even(back, -face.nx(), -face.ny(), -face.nz(), face.facing().getOpposite()));
                }
            }
            return bySide.stream().map(List::copyOf).toList();
        }

        private static double[] onCut(int shape) {
            double[] sum = new double[3];
            int count = 0;
            for (ShellGeometry.Face face : ShellGeometry.faces(shape)) {
                if (face.side() != null) {
                    continue;
                }
                for (float[] corner : face.corners()) {
                    sum[0] += corner[0];
                    sum[1] += corner[1];
                    sum[2] += corner[2];
                    count++;
                }
            }
            return count == 0 ? new double[]{0.5, 0.5, 0.5} : new double[]{sum[0] / count, sum[1] / count, sum[2] / count};
        }

        private static boolean beyondCut(Direction side, double[] onCut, double[] out) {
            double x = 0.5 + side.getStepX() - onCut[0];
            double y = 0.5 + side.getStepY() - onCut[1];
            double z = 0.5 + side.getStepZ() - onCut[2];
            return x * out[0] + y * out[1] + z * out[2] > 0;
        }

        private static boolean looksOut(@Nullable Direction side, double[] onCut, double[] out) {
            return side == null || beyondCut(side, onCut, out);
        }

        private int ways() {
            return skins.size() > 1 ? skins.size() * TURNS : 1;
        }

        private Shape shape(int shape, int way) {
            Shape baked = shapes.get(way).get(shape);
            if (baked == null) {
                baked = bake(shape, 0, 0, way);
                shapes.get(way).set(shape, baked);
            }
            return baked;
        }

        private Shape bake(int shape, int linedFaces, int context, int way) {
            int rest = Direction.values().length;
            List<List<BakedQuad>> bySide = new ArrayList<>();
            List<List<BakedQuad>> byWholeSide = new ArrayList<>();
            for (int k = 0; k <= rest; k++) {
                bySide.add(new ArrayList<>());
                byWholeSide.add(new ArrayList<>());
            }
            List<ShellGeometry.Face> faces = ShellGeometry.faces(shape);
            double[] out = ShellGeometry.outward(shape);
            double[] onCut = onCut(shape);
            for (int i = 0; i < faces.size(); i++) {
                ShellGeometry.Face face = faces.get(i);
                Direction side = face.side();
                Lining.Look look = Lining.look(face, (linedFaces & 1 << i) != 0, context);
                int tint = look == Lining.Look.SKIN ? tintIndex : liningTintIndex;
                boolean outward = looksOut(side, onCut, out);
                TextureAtlasSprite sprite = sprite(look, outward, way);
                List<BakedQuad> baked = bake(face, sprite, look == Lining.Look.REVEAL_LEFT, tint, way % TURNS);
                bySide.get(side == null ? rest : side.get3DDataValue()).addAll(baked);
                byWholeSide.get(side == null || !ShellGeometry.whole(shape, side) ? rest : side.get3DDataValue()).addAll(baked);
            }
            return new Shape(bySide.stream().map(List::copyOf).toList(), byWholeSide.stream().map(List::copyOf).toList());
        }

        private TextureAtlasSprite sprite(Lining.Look look, boolean outward, int way) {
            if (look != Lining.Look.SKIN) {
                return looks[look.ordinal()];
            }
            if (outward && outside != null) {
                return outside;
            }
            return skins.size() > 1 ? skins.get(way / TURNS) : looks[look.ordinal()];
        }

        private List<BakedQuad> bake(ShellGeometry.Face face, TextureAtlasSprite sprite, boolean mirrored, int tint, int turn) {
            return quads(face.corners(), face.nx(), face.ny(), face.nz(), face.facing(), face.side() != null, true, sprite, mirrored, tint, turn);
        }

        private List<BakedQuad> even(List<float[]> corners, float nx, float ny, float nz, Direction facing) {
            return quads(corners, nx, ny, nz, facing, false, false, looks[Lining.Look.SKIN.ordinal()], false, tintIndex, 0);
        }

        private List<BakedQuad> quads(List<float[]> corners, float nx, float ny, float nz, Direction facing, boolean flat, boolean shaded,
                                      TextureAtlasSprite sprite, boolean mirrored, int tint, int turn) {
            List<BakedQuad> baked = new ArrayList<>();
            for (int i = 1; i + 1 < corners.size(); i += 2) {
                float[][] quad = {corners.getFirst(), corners.get(i), corners.get(i + 1), corners.get(Math.min(i + 2, corners.size() - 1))};
                QuadBakingVertexConsumer builder = new QuadBakingVertexConsumer();
                builder.setSprite(sprite);
                builder.setDirection(facing);
                builder.setTintIndex(tint);
                builder.setShade(shaded && flat);
                builder.setHasAmbientOcclusion(shaded && flat);
                int grey = flat || !shaded ? 255 : Math.round(255 * diffuse(nx, ny, nz));
                for (float[] p : quad) {
                    float[] uv = turned(uv(p, facing), turn);
                    float u = mirrored ? 1 - uv[0] : uv[0];
                    builder.addVertex(p[0], p[1], p[2]).setColor(grey, grey, grey, 255).setUv(sprite.getU(u), sprite.getV(uv[1]))
                        .setLight(alwaysLit ? ALWAYS_LIT : 0).setNormal(nx, ny, nz);
                }
                baked.add(builder.bakeQuad());
            }
            return baked;
        }

        private static float diffuse(float nx, float ny, float nz) {
            return nx * nx * 0.6F + nz * nz * 0.8F + ny * ny * (ny > 0 ? 1.0F : 0.5F);
        }

        private static float[] uv(float[] p, Direction facing) {
            return switch (facing) {
                case UP -> new float[]{p[0], p[2]};
                case DOWN -> new float[]{p[0], 1 - p[2]};
                case NORTH -> new float[]{1 - p[0], 1 - p[1]};
                case SOUTH -> new float[]{p[0], 1 - p[1]};
                case WEST -> new float[]{p[2], 1 - p[1]};
                case EAST -> new float[]{1 - p[2], 1 - p[1]};
            };
        }

        private static float[] turned(float[] uv, int turn) {
            return switch (turn) {
                case 1 -> new float[]{1 - uv[1], uv[0]};
                case 2 -> new float[]{1 - uv[0], 1 - uv[1]};
                case 3 -> new float[]{uv[1], 1 - uv[0]};
                default -> uv;
            };
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
            if (singlePane) {
                int outer = outerSides(level, pos, state);
                return outer < 0 ? modelData : modelData.derive().with(OUTER_SIDES, outer).build();
            }
            int outside = outsideLight(level, pos, state);
            if (outside >= 0) {
                return modelData.derive().with(OUTSIDE_LIGHT, outside).build();
            }
            if (!lining) {
                return modelData;
            }
            int context = Lining.context(level, pos, state);
            return context == 0 ? modelData : modelData.derive().with(CONTEXT, context).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData extraData, @Nullable RenderType renderType) {
            int shape = state != null ? ShellBlock.shape(state) : ShellGeometry.WHOLE;
            if (singlePane && state != null && shape != ShellGeometry.WHOLE) {
                return pane(shape).get(side == null ? Direction.values().length : side.get3DDataValue());
            }
            Integer outerSides = singlePane ? extraData.get(OUTER_SIDES) : null;
            if (outerSides != null) {
                return side != null && (outerSides & 1 << side.get3DDataValue()) != 0 ? wholePane().get(side.get3DDataValue()) : List.of();
            }
            int linedFaces = state != null && lining ? Lining.faces(state) : 0;
            Shape baked;
            if (linedFaces == 0) {
                baked = shape(shape, state != null && ways() > 1 ? rand.nextInt(ways()) : 0);
            } else {
                Integer around = extraData.get(CONTEXT);
                int context = around != null ? around : 0;
                long key = shape | (long) linedFaces << LINED_SHIFT | (long) context << CONTEXT_SHIFT;
                baked = lined.computeIfAbsent(key, ignored -> bake(shape, linedFaces, context, 0));
            }
            List<List<BakedQuad>> culled = state != null && state.canOcclude() ? baked.wholeCulled() : baked.quads();
            List<BakedQuad> quads = culled.get(side == null ? Direction.values().length : side.get3DDataValue());
            Integer outside = extraData.get(OUTSIDE_LIGHT);
            return side == null && outside != null ? QuadTransformers.applyingLightmap(outside).process(quads) : quads;
        }

        private static int outsideLight(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            int shape = ShellBlock.shape(state);
            if (shape == ShellGeometry.WHOLE || state.getLightBlock(level, pos) < level.getMaxLightLevel()) {
                return -1;
            }
            double[] out = ShellGeometry.outward(shape);
            double[] onCut = onCut(shape);
            int block = 0;
            int sky = 0;
            for (Direction side : Direction.values()) {
                if (beyondCut(side, onCut, out)) {
                    block = Math.max(block, level.getBrightness(LightLayer.BLOCK, pos.relative(side)));
                    sky = Math.max(sky, level.getBrightness(LightLayer.SKY, pos.relative(side)));
                }
            }
            return LightTexture.pack(block, sky);
        }

        private static int outerSides(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            if (ShellBlock.shape(state) != ShellGeometry.WHOLE) {
                return -1;
            }
            double[] out = new double[3];
            for (Direction side : Direction.values()) {
                BlockState next = level.getBlockState(pos.relative(side));
                if (next.is(state.getBlock()) && ShellBlock.shape(next) != ShellGeometry.WHOLE) {
                    addOutward(out, ShellBlock.shape(next));
                }
            }
            if (out[0] == 0 && out[1] == 0 && out[2] == 0) {
                return -1;
            }
            int sides = 0;
            for (Direction side : Direction.values()) {
                if (!level.getBlockState(pos.relative(side)).is(state.getBlock()) && along(out, side) > OUTSIDE_COSINE) {
                    sides |= 1 << side.get3DDataValue();
                }
            }
            return sides;
        }

        private static void addOutward(double[] sum, int shape) {
            double[] way = ShellGeometry.outward(shape);
            double length = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
            if (length > 0) {
                sum[0] += way[0] / length;
                sum[1] += way[1] / length;
                sum[2] += way[2] / length;
            }
        }

        private static double along(double[] way, Direction side) {
            double length = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
            return length > 0 ? (way[0] * side.getStepX() + way[1] * side.getStepY() + way[2] * side.getStepZ()) / length : 0;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return renderTypes;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return ambientOcclusion;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public ItemTransforms getTransforms() {
            return transforms;
        }
    }
}
