package dev.skyliners.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.math.Transformation;
import dev.skyliners.Skyliners;
import dev.skyliners.block.CabinArchBlock;
import dev.skyliners.client.ArchwayFaces.Face;
import dev.skyliners.client.ArchwayFaces.Ring;
import dev.skyliners.client.ArchwayFaces.Stretch;
import dev.skyliners.client.ModelQuads.Corner;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.SimpleUnbakedGeometry;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class CabinArchModel extends SimpleUnbakedGeometry<CabinArchModel> {
    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "cabin_arch");
    public static final IGeometryLoader<CabinArchModel> READER = (json, context) -> read(json);
    private static final float BLOCK = 16;
    private static final float SWATCH = 4.5F / 16;
    private static final float ON_SIDE = 1e-4F;

    @Nullable
    private final CabinArchBlock.Part part;
    private final int span;

    private CabinArchModel(@Nullable CabinArchBlock.Part part, int span) {
        this.part = part;
        this.span = span;
    }

    private static CabinArchModel read(JsonObject json) {
        if (!json.has("part")) {
            return new CabinArchModel(null, GsonHelper.getAsInt(json, "span"));
        }
        String name = GsonHelper.getAsString(json, "part");
        CabinArchBlock.Part part = CabinArchBlock.PART.getValue(name).filter(found -> found != CabinArchBlock.Part.JAMB)
            .orElseThrow(() -> new JsonParseException("No piece of a cabin arch's arch is called " + name));
        return new CabinArchModel(part, part.span());
    }

    @Override
    protected void addQuads(IGeometryBakingContext owner, IModelBuilder<?> modelBuilder, ModelBaker baker,
                            Function<Material, TextureAtlasSprite> spriteGetter, ModelState modelTransform) {
        Map<Ring, TextureAtlasSprite> sprites = new EnumMap<>(Ring.class);
        for (Ring ring : Ring.values()) {
            sprites.put(ring, spriteGetter.apply(owner.getMaterial(ring.texture)));
        }
        if (part == null) {
            whole(modelBuilder, sprites);
        } else {
            piece(modelBuilder, sprites, modelTransform.getRotation().blockCenterToCorner());
        }
    }

    private void piece(IModelBuilder<?> builder, Map<Ring, TextureAtlasSprite> sprites, Transformation turn) {
        Stretch stretch = new Stretch(BLOCK * part.out() - BLOCK / 2, BLOCK * (part.over() - 1), BLOCK, BLOCK);
        for (Face face : ArchwayFaces.of(span, stretch, true)) {
            Direction facing = facing(face);
            List<Corner> corners = new ArrayList<>();
            for (int i = 0; i < face.corners().size(); i++) {
                corners.add(corner(face.corners().get(i), face.normals().get(i), facing, turn));
            }
            boolean onSide = onSide(corners);
            add(builder, corners, sprites.get(face.ring()), !face.alongWall() && !onSide, onSide);
        }
    }

    private static boolean onSide(List<Corner> corners) {
        Direction side = facing(corners);
        float edge = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        for (Corner corner : corners) {
            Vector3f at = corner.at();
            if (Math.abs(side.getAxis().choose(at.x(), at.y(), at.z()) - edge) > ON_SIDE) {
                return false;
            }
        }
        return true;
    }

    private static Corner corner(double[] p, double[] n, Direction facing, Transformation turn) {
        Vector3f at = new Vector3f((float) p[2], (float) p[1], BLOCK - (float) p[0]).div(BLOCK);
        float[] uv = uv(at, facing);
        Vector4f turned = new Vector4f(at, 1);
        turn.transformPosition(turned);
        Vector3f normal = inBlock(n);
        turn.transformNormal(normal);
        return new Corner(new Vector3f(turned.x(), turned.y(), turned.z()), normal, uv[0], uv[1]);
    }

    private static Vector3f inBlock(double[] n) {
        return new Vector3f((float) n[2], (float) n[1], (float) -n[0]);
    }

    private void whole(IModelBuilder<?> builder, Map<Ring, TextureAtlasSprite> sprites) {
        float width = BLOCK * (2 * span + 3);
        float height = BLOCK * (CabinArchBlock.JAMB_ROWS + CabinArchBlock.rows(span));
        float scale = 1 / Math.max(width, height);
        float lift = (1 - height * scale) / 2;
        Stretch stretch = new Stretch(-width / 2, -BLOCK * CabinArchBlock.JAMB_ROWS, width, height);
        for (Face face : ArchwayFaces.of(span, stretch, true)) {
            List<Corner> corners = new ArrayList<>();
            for (int i = 0; i < face.corners().size(); i++) {
                double[] p = face.corners().get(i);
                double[] n = face.normals().get(i);
                Vector3f at = new Vector3f((float) p[0] * scale, lift + (float) p[1] * scale, 0.5F + (float) (p[2] - ArchwayFaces.WALL / 2) * scale);
                corners.add(new Corner(at, new Vector3f((float) n[0], (float) n[1], (float) n[2]), SWATCH, SWATCH));
            }
            add(builder, corners, sprites.get(face.ring()), false, false);
        }
    }

    private static void add(IModelBuilder<?> builder, List<Corner> corners, TextureAtlasSprite sprite, boolean round, boolean culled) {
        Direction side = facing(corners);
        for (int i = 1; i + 1 < corners.size(); i += 2) {
            Corner[] quad = {corners.getFirst(), corners.get(i), corners.get(i + 1), corners.get(Math.min(i + 2, corners.size() - 1))};
            BakedQuad baked = round ? ModelQuads.bake(quad, sprite, side, true) : ModelQuads.bakeEven(quad, sprite, side);
            if (culled) {
                builder.addCulledFace(side, baked);
            } else {
                builder.addUnculledFace(baked);
            }
        }
    }

    private static float[] uv(Vector3f p, Direction facing) {
        return switch (facing) {
            case UP -> new float[]{p.x(), p.z()};
            case DOWN -> new float[]{p.x(), 1 - p.z()};
            case NORTH -> new float[]{1 - p.x(), 1 - p.y()};
            case SOUTH -> new float[]{p.x(), 1 - p.y()};
            case WEST -> new float[]{p.z(), 1 - p.y()};
            case EAST -> new float[]{1 - p.z(), 1 - p.y()};
        };
    }

    private static Direction facing(Face face) {
        Vector3f sum = new Vector3f();
        for (double[] normal : face.normals()) {
            sum.add(inBlock(normal));
        }
        return Direction.getNearest(sum.x(), sum.y(), sum.z());
    }

    private static Direction facing(List<Corner> corners) {
        Vector3f sum = new Vector3f();
        for (Corner corner : corners) {
            sum.add(corner.normal());
        }
        return Direction.getNearest(sum.x(), sum.y(), sum.z());
    }
}
