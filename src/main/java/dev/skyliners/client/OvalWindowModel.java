package dev.skyliners.client;

import com.google.gson.JsonObject;
import com.mojang.math.Transformation;
import dev.skyliners.Skyliners;
import dev.skyliners.block.OvalWindowBlock;
import dev.skyliners.block.OvalWindowPieceBlock;
import dev.skyliners.client.ModelQuads.Corner;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.SimpleUnbakedGeometry;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class OvalWindowModel extends SimpleUnbakedGeometry<OvalWindowModel> {
    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "oval_window");
    public static final IGeometryLoader<OvalWindowModel> READER = (json, context) -> read(json);
    private static final float BLOCK = 16;
    private static final float SKIN = BLOCK / 2;
    private static final float COLLAR_FOOT = 0.1F;
    private static final float PROFILE = OvalWindowPieceBlock.PROFILE;
    private static final float STEEPEST = 0.05F;
    private static final float[] RINGS = {0, 0.35F, 0.6F, 0.78F, 0.9F, 0.96F, 0.99F, 1};
    private static final int ROUND = 48;
    private static final float DARKEST = 0.9F;
    private static final int QUAD = 4;
    private static final int COVER_TINT = 0;
    private static final float OVER = 0.02F;
    private static final float INSET = 1 / 32F;
    private static final float[][] STRIP = inset(new float[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}});
    private static final float[][] DARK_STRIP = inset(new float[][]{{0, DARKEST}, {0, 1}, {1, 1}, {1, DARKEST}});

    private final OvalWindowPieceBlock.Size size;
    private final float wide;
    private final float tall;
    private final int column;
    private final int row;
    private final boolean glassPart;
    private final int insideTint;
    private final boolean setByHand;

    private record Point(float right, float down, float depth) {
    }

    private OvalWindowModel(OvalWindowPieceBlock.Size size, int column, int row, boolean glassPart, int insideTint, boolean setByHand) {
        this.size = size;
        this.wide = size.columns() * BLOCK;
        this.tall = size.rows() * BLOCK;
        this.column = column;
        this.row = row;
        this.glassPart = glassPart;
        this.insideTint = insideTint;
        this.setByHand = setByHand;
    }

    private static OvalWindowModel read(JsonObject json) {
        OvalWindowPieceBlock.Size size = OvalWindowPieceBlock.Size.named(GsonHelper.getAsString(json, "window", OvalWindowPieceBlock.Size.ROCKET.name()));
        return new OvalWindowModel(size, GsonHelper.getAsInt(json, "column"), GsonHelper.getAsInt(json, "row"),
            "glass".equals(GsonHelper.getAsString(json, "part")), GsonHelper.getAsInt(json, "inside_tint", COVER_TINT),
            GsonHelper.getAsBoolean(json, "set_by_hand", false));
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter,
                           ModelState modelState, ItemOverrides overrides) {
        BakedModel weave = super.bake(context, baker, spriteGetter, modelState, overrides);
        if (glassPart || !setByHand) {
            return weave;
        }
        Transformation turn = modelState.getRotation().blockCenterToCorner();
        ResourceLocation hint = context.getRenderTypeHint();
        IModelBuilder<?> steel = IModelBuilder.of(context.useAmbientOcclusion(), context.useBlockLight(), context.isGui3d(), context.getTransforms(),
            overrides, spriteGetter.apply(context.getMaterial("particle")), hint != null ? context.getRenderType(hint) : RenderTypeGroup.EMPTY);
        addSteel(context, steel, spriteGetter, turn);
        return new OvalWindowWall.Baked(weave, steel.build(), wallPatches(context, spriteGetter, turn));
    }

    @Override
    protected void addQuads(IGeometryBakingContext owner, IModelBuilder<?> modelBuilder, ModelBaker baker,
                            Function<Material, TextureAtlasSprite> spriteGetter, ModelState modelTransform) {
        Transformation turn = modelTransform.getRotation().blockCenterToCorner();
        if (glassPart) {
            TextureAtlasSprite glass = spriteGetter.apply(owner.getMaterial("glass"));
            for (int step = 0; step < ROUND; step++) {
                for (int band = 0; band + 1 < RINGS.length; band++) {
                    domeFace(modelBuilder, glass, band, step, turn);
                }
            }
            return;
        }
        addSteel(owner, modelBuilder, spriteGetter, turn);
        TextureAtlasSprite frame = spriteGetter.apply(owner.getMaterial("frame"));
        if (setByHand) {
            side(modelBuilder, Direction.NORTH, frame, COVER_TINT, true, turn);
        } else {
            flat(modelBuilder, frame, turn);
        }
        side(modelBuilder, Direction.SOUTH, spriteGetter.apply(owner.getMaterial("inside")), insideTint, true, turn);
        TextureAtlasSprite edge = spriteGetter.apply(owner.getMaterial("edge"));
        for (Direction side : outerEdges()) {
            side(modelBuilder, side, edge, COVER_TINT, setByHand, turn);
        }
    }

    private void addSteel(IGeometryBakingContext owner, IModelBuilder<?> modelBuilder, Function<Material, TextureAtlasSprite> spriteGetter,
                          Transformation turn) {
        TextureAtlasSprite rim = spriteGetter.apply(owner.getMaterial("rim"));
        TextureAtlasSprite lip = spriteGetter.apply(owner.getMaterial("lip"));
        TextureAtlasSprite reveal = spriteGetter.apply(owner.getMaterial("reveal"));
        for (int step = 0; step < ROUND; step++) {
            collarFace(modelBuilder, rim, step, turn);
            recessFaces(modelBuilder, reveal, lip, step, turn);
        }
    }

    private List<OvalWindowWall.Patch> wallPatches(IGeometryBakingContext owner, Function<Material, TextureAtlasSprite> spriteGetter,
                                                   Transformation turn) {
        List<OvalWindowWall.Patch> patches = new ArrayList<>();
        SpriteContents frame = spriteGetter.apply(owner.getMaterial("frame")).contents();
        SpriteContents inside = spriteGetter.apply(owner.getMaterial("inside")).contents();
        for (int y = 0; y < frame.height(); y++) {
            shownRow(patches, frame, y, Direction.NORTH, 0);
        }
        for (int y = 0; y < inside.height(); y++) {
            shownRow(patches, inside, y, Direction.SOUTH, 1);
        }
        for (Direction side : outerEdges()) {
            float depth = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            patches.add(new OvalWindowWall.Patch(side, depth, 0, 0, 1, 1));
        }
        return patches.stream().map(patch -> patch.turned(turn)).toList();
    }

    private static void shownRow(List<OvalWindowWall.Patch> into, SpriteContents texture, int y, Direction side, float depth) {
        int wide = texture.width();
        float top = 1 - (float) y / texture.height();
        float bottom = 1 - (float) (y + 1) / texture.height();
        int from = 0;
        for (int x = 0; x <= wide; x++) {
            if (x < wide && !texture.isTransparent(0, x, y)) {
                continue;
            }
            if (x > from) {
                into.add(new OvalWindowWall.Patch(side, depth, 1 - (float) x / wide, bottom, 1 - (float) from / wide, top));
            }
            from = x + 1;
        }
    }

    private void domeFace(IModelBuilder<?> builder, TextureAtlasSprite glass, int band, int step, Transformation turn) {
        double from = angle(step);
        double to = angle(step + 1);
        Point[] points = {domePoint(RINGS[band], from), domePoint(RINGS[band + 1], from), domePoint(RINGS[band + 1], to),
            domePoint(RINGS[band], to)};
        if (!mine(points)) {
            return;
        }
        Vector3f[] out = {domeNormal(RINGS[band], from), domeNormal(RINGS[band + 1], from), domeNormal(RINGS[band + 1], to),
            domeNormal(RINGS[band], to)};
        float[][] uv = new float[QUAD][];
        Vector3f[] in = new Vector3f[QUAD];
        for (int k = 0; k < QUAD; k++) {
            uv[k] = new float[]{(wide / 2 + points[k].right()) / wide, (tall / 2 + points[k].down()) / tall};
            in[k] = new Vector3f(out[k]).negate();
        }
        face(builder, glass, points, out, uv, turn);
        face(builder, glass, points, in, uv, turn);
    }

    private Point domePoint(float out, double angle) {
        float height = size.bulge() * (float) Math.pow(1 - out * out, PROFILE);
        return new Point(size.ovalWide() * out * (float) Math.cos(angle), size.ovalTall() * out * (float) Math.sin(angle), skin() - size.collar() - height);
    }

    private float skin() {
        return setByHand ? 0 : SKIN;
    }

    private Vector3f domeNormal(float out, double angle) {
        float within = Math.max(1 - out * out, STEEPEST);
        float slope = size.bulge() * PROFILE * (float) Math.pow(within, PROFILE - 1);
        float right = size.ovalWide() * out * (float) Math.cos(angle);
        float down = size.ovalTall() * out * (float) Math.sin(angle);
        return new Vector3f(-2 * slope * right / square(size.ovalWide()), -2 * slope * down / square(size.ovalTall()), -1).normalize();
    }

    private void collarFace(IModelBuilder<?> builder, TextureAtlasSprite rim, int step, Transformation turn) {
        double from = angle(step);
        double to = angle(step + 1);
        float foot = skin() - OVER - COLLAR_FOOT;
        float reach = size.rim();
        float seat = skin() - size.collar();
        Point[] points = {round(0, from, seat), round(reach, from, foot), round(reach, to, foot), round(0, to, seat)};
        if (!mine(points)) {
            return;
        }
        float fall = (foot - seat) / reach;
        Vector3f[] normals = new Vector3f[QUAD];
        for (int k = 0; k < QUAD; k++) {
            Vector3f out = outward(k == 0 || k == 1 ? from : to, k == 0 || k == 3 ? 0 : reach);
            normals[k] = out.mul(fall).add(0, 0, -1).normalize();
        }
        face(builder, rim, points, normals, STRIP, turn);
    }

    private void recessFaces(IModelBuilder<?> builder, TextureAtlasSprite reveal, TextureAtlasSprite lip, int step, Transformation turn) {
        double from = angle(step);
        double to = angle(step + 1);
        float skin = skin();
        float collar = size.collar();
        float hole = size.hole();
        float lipped = hole + size.lip();
        Point[] gasket = {round(0, from, skin - collar), round(0, from, skin), round(0, to, skin), round(0, to, skin - collar)};
        ringFace(builder, reveal, gasket, inward(from, 0), inward(to, 0), DARK_STRIP, turn);
        Point[] back = {round(0, from, skin), round(hole, from, skin), round(hole, to, skin), round(0, to, skin)};
        ringFace(builder, reveal, back, new Vector3f(0, 0, 1), new Vector3f(0, 0, 1), DARK_STRIP, turn);
        Point[] lining = {round(hole, from, BLOCK), round(hole, from, skin), round(hole, to, skin), round(hole, to, BLOCK)};
        ringFace(builder, reveal, lining, inward(from, hole), inward(to, hole), STRIP, turn);
        Point[] lipFace = {round(hole, from, BLOCK + OVER), round(lipped, from, BLOCK + OVER), round(lipped, to, BLOCK + OVER),
            round(hole, to, BLOCK + OVER)};
        ringFace(builder, lip, lipFace, new Vector3f(0, 0, 1), new Vector3f(0, 0, 1), STRIP, turn);
    }

    private void ringFace(IModelBuilder<?> builder, TextureAtlasSprite sprite, Point[] points, Vector3f atFrom, Vector3f atTo, float[][] uv,
                          Transformation turn) {
        if (mine(points)) {
            face(builder, sprite, points, new Vector3f[]{atFrom, atFrom, atTo, atTo}, uv, turn);
        }
    }

    private static double angle(int step) {
        return 2 * Math.PI * step / ROUND;
    }

    private Point round(float grown, double angle, float depth) {
        return new Point((size.ovalWide() + grown) * (float) Math.cos(angle), (size.ovalTall() + grown) * (float) Math.sin(angle), depth);
    }

    private Vector3f outward(double angle, float grown) {
        return new Vector3f(-(float) Math.cos(angle) / (size.ovalWide() + grown), -(float) Math.sin(angle) / (size.ovalTall() + grown), 0).normalize();
    }

    private Vector3f inward(double angle, float grown) {
        return outward(angle, grown).negate();
    }

    private boolean mine(Point[] points) {
        float right = 0;
        float down = 0;
        for (Point point : points) {
            right += point.right() / points.length;
            down += point.down() / points.length;
        }
        return (int) Math.floor((wide / 2 + right) / BLOCK) == column && (int) Math.floor((tall / 2 + down) / BLOCK) == row;
    }

    private void face(IModelBuilder<?> builder, TextureAtlasSprite sprite, Point[] points, Vector3f[] normals, float[][] uv, Transformation turn) {
        Vector3f[] at = new Vector3f[QUAD];
        Vector3f facing = new Vector3f();
        for (int k = 0; k < QUAD; k++) {
            at[k] = inPiece(points[k]);
            facing.add(normals[k]);
        }
        Vector3f made = new Vector3f(at[1]).sub(at[0]).cross(new Vector3f(at[2]).sub(at[0]));
        boolean reversed = made.dot(facing) < 0;
        Corner[] quad = new Corner[QUAD];
        for (int k = 0; k < QUAD; k++) {
            int corner = reversed ? QUAD - 1 - k : k;
            quad[k] = turned(at[corner], normals[corner], uv[corner][0], uv[corner][1], turn);
        }
        builder.addUnculledFace(ModelQuads.bake(quad, sprite, nearest(quad), true));
    }

    private Vector3f inPiece(Point point) {
        float across = column * BLOCK + BLOCK - wide / 2 - point.right();
        float up = row * BLOCK + BLOCK - tall / 2 - point.down();
        return new Vector3f(across, up, point.depth()).div(BLOCK);
    }

    private static void flat(IModelBuilder<?> builder, TextureAtlasSprite sprite, Transformation turn) {
        float z = (SKIN - OVER) / BLOCK;
        Vector3f[] corners = {new Vector3f(1, 1, z), new Vector3f(1, 0, z), new Vector3f(0, 0, z), new Vector3f(0, 1, z)};
        Corner[] quad = new Corner[QUAD];
        for (int k = 0; k < QUAD; k++) {
            quad[k] = turned(corners[k], Direction.NORTH.step(), 1 - corners[k].x(), 1 - corners[k].y(), turn);
        }
        builder.addUnculledFace(ModelQuads.bake(quad, sprite, nearest(quad), true, COVER_TINT));
    }

    private List<Direction> outerEdges() {
        List<Direction> edges = new ArrayList<>();
        if (column == 0) {
            edges.add(Direction.EAST);
        }
        if (column == size.columns() - 1) {
            edges.add(Direction.WEST);
        }
        if (row == 0) {
            edges.add(Direction.UP);
        }
        if (row == size.rows() - 1) {
            edges.add(Direction.DOWN);
        }
        return edges;
    }

    private void side(IModelBuilder<?> builder, Direction side, TextureAtlasSprite sprite, int tint, boolean culled, Transformation turn) {
        float[] bounds = new float[Direction.values().length];
        bounds[FaceInfo.Constants.MIN_X] = 0;
        bounds[FaceInfo.Constants.MIN_Y] = 0;
        bounds[FaceInfo.Constants.MIN_Z] = setByHand ? 0 : (SKIN - OVER) / BLOCK;
        bounds[FaceInfo.Constants.MAX_X] = 1;
        bounds[FaceInfo.Constants.MAX_Y] = 1;
        bounds[FaceInfo.Constants.MAX_Z] = 1;
        FaceInfo info = FaceInfo.fromFacing(side);
        Corner[] quad = new Corner[QUAD];
        Vector3f facing = side.step();
        for (int k = 0; k < quad.length; k++) {
            FaceInfo.VertexInfo vertex = info.getVertexInfo(k);
            Vector3f at = new Vector3f(bounds[vertex.xFace], bounds[vertex.yFace], bounds[vertex.zFace]);
            float[] uv = uv(at, side);
            quad[k] = turned(at, facing, uv[0], uv[1], turn);
        }
        Direction turnedSide = Direction.rotate(turn.getMatrix(), side);
        if (culled) {
            builder.addCulledFace(turnedSide, ModelQuads.bake(quad, sprite, turnedSide, false, tint));
        } else {
            builder.addUnculledFace(ModelQuads.bake(quad, sprite, turnedSide, false, tint));
        }
    }

    private static float[] uv(Vector3f p, Direction side) {
        return switch (side) {
            case UP -> new float[]{p.x(), p.z()};
            case DOWN -> new float[]{p.x(), 1 - p.z()};
            case WEST -> new float[]{p.z(), 1 - p.y()};
            case EAST -> new float[]{1 - p.z(), 1 - p.y()};
            case NORTH, SOUTH -> new float[]{1 - p.x(), 1 - p.y()};
        };
    }

    private static Corner turned(Vector3f at, Vector3f facing, float u, float v, Transformation turn) {
        Vector4f placed = new Vector4f(at, 1);
        turn.transformPosition(placed);
        Vector3f normal = new Vector3f(facing);
        turn.transformNormal(normal);
        return new Corner(new Vector3f(placed.x(), placed.y(), placed.z()), normal, u, v);
    }

    private static Direction nearest(Corner[] quad) {
        Vector3f sum = new Vector3f();
        for (Corner corner : quad) {
            sum.add(corner.normal());
        }
        return Direction.getNearest(sum.x(), sum.y(), sum.z());
    }

    private static float[][] inset(float[][] uv) {
        float[][] inset = new float[uv.length][];
        for (int k = 0; k < uv.length; k++) {
            inset[k] = new float[]{INSET + uv[k][0] * (1 - 2 * INSET), uv[k][1]};
        }
        return inset;
    }

    private static float square(float value) {
        return value * value;
    }
}
