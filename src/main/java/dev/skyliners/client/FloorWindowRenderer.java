package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.floorwindow.FloorWindowBlock;
import dev.skyliners.floorwindow.FloorWindowBlockEntity;
import dev.skyliners.floorwindow.WindowDisc;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class FloorWindowRenderer implements BlockEntityRenderer<FloorWindowBlockEntity> {
    private static final double IRIS_PER_TICK = 1.0 / 24;
    private static final int FACES = 64;
    private static final double[] COS = new double[FACES + 1];
    private static final double[] SIN = new double[FACES + 1];
    private static final int STRIPS = 16;
    private static final double RING = 1.5 / 16;
    private static final float GLASS_Y = 0.994F;
    private static final float PROUD = 0.002F;
    private static final double SHUT = 0.01;
    private static final double[] GLINTS = {-1.4, 0.9};
    private static final double GLINT_HALF = 0.22;
    private static final int STEEL = 0xFF9AA1A8;
    private static final int STEEL_DARK = 0xFF5C636B;
    private static final int GLASS = 0x40A8D8F0;
    private static final int GLINT = 0x70F4FCFF;
    private static final long LIGHT_EVERY = 10;
    private static final Map<FloorWindowBlockEntity, Lit> LIT = new WeakHashMap<>();
    private static final Map<Direction, Frame> FRAMES = new EnumMap<>(Direction.class);
    private static final RandomSource SAME = RandomSource.create();

    static {
        for (int face = 0; face <= FACES; face++) {
            COS[face] = Math.cos(Mth.TWO_PI * face / FACES);
            SIN[face] = Math.sin(Mth.TWO_PI * face / FACES);
        }
        for (Direction out : Direction.values()) {
            FRAMES.put(out, Frame.of(out));
        }
    }

    private record Frame(Quaternionf turn, Direction alongX, Direction alongZ, Direction out, Vector3f worldUp) {
        static Frame of(Direction out) {
            Quaternionf turn = out.getRotation();
            Vector3f x = turn.transform(new Vector3f(1, 0, 0));
            Vector3f z = turn.transform(new Vector3f(0, 0, 1));
            Vector3f up = new Quaternionf(turn).conjugate().transform(new Vector3f(0, 1, 0));
            return new Frame(turn, Direction.getNearest(x.x, x.y, x.z), Direction.getNearest(z.x, z.y, z.z), out, up);
        }

        void apply(PoseStack pose) {
            pose.translate(0.5F, 0.5F, 0.5F);
            pose.mulPose(turn);
            pose.translate(-0.5F, -0.5F, -0.5F);
        }

        Vector3f toWorld(float x, float y, float z) {
            return turn.transform(new Vector3f(x - 0.5F, y - 0.5F, z - 0.5F)).add(0.5F, 0.5F, 0.5F);
        }

        float x(BlockPos halfBlocks) {
            return 0.5F + WindowDisc.halfBlocks(halfBlocks, alongX) / 2F;
        }

        float z(BlockPos halfBlocks) {
            return 0.5F + WindowDisc.halfBlocks(halfBlocks, alongZ) / 2F;
        }
    }

    private record Lit(Corners over, Corners under, List<Side> sides, long at) {
    }

    private record Side(Direction toward, Corners light) {
    }

    private record Cover(float u, float uX, float uZ, float v, float vX, float vZ, int colour, Corners light) {
        static Cover of(FloorWindowBlockEntity window, Frame frame, Direction face, float y, Corners light) {
            BlockState floor = window.floor();
            Level level = window.getLevel();
            FaceLook look = FaceLook.of(floor, face);
            int colour = shaded(look.colour(floor, level, window.getBlockPos()), shade(level, face));
            Vector3f corner = frame.toWorld(0, y, 0);
            Vector3f alongX = frame.toWorld(1, y, 0);
            Vector3f alongZ = frame.toWorld(0, y, 1);
            float u = look.u(corner.x, corner.y, corner.z);
            float v = look.v(corner.x, corner.y, corner.z);
            return new Cover(u, look.u(alongX.x, alongX.y, alongX.z) - u, look.u(alongZ.x, alongZ.y, alongZ.z) - u, v,
                look.v(alongX.x, alongX.y, alongX.z) - v, look.v(alongZ.x, alongZ.y, alongZ.z) - v, colour, light);
        }
    }

    private record Strip(float near, float far, float nearFrom, float nearTo, float farFrom, float farTo) {
    }

    @Override
    public void render(FloorWindowBlockEntity window, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = window.getBlockState();
        boolean middle = window.toMiddle().equals(BlockPos.ZERO);
        double full = window.radius();
        float reach = middle ? (float) (full + 1 + window.shaft()) : 1;
        if (!(state.getBlock() instanceof FloorWindowBlock) || !Sight.ahead(pose.last(), reach)) {
            return;
        }
        FloorWindowBlockEntity middleBlock = middleOf(window);
        boolean open = middleBlock.getBlockState().getValue(FloorWindowBlock.OPEN);
        double opened = middleBlock.toward(DrawingClock.ticks(partialTick), open, IRIS_PER_TICK);
        double radius = full * opened * opened * (3 - 2 * opened);
        Frame frame = FRAMES.get(FloorWindowBlock.out(state));
        Lit lit = lit(window, frame, light);
        VertexConsumer cover = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        sides(cover, pose.last(), window, lit);
        pose.pushPose();
        frame.apply(pose);
        PoseStack.Pose at = pose.last();
        float middleX = frame.x(window.toCentre());
        float middleZ = frame.z(window.toCentre());
        floor(cover, at, window, frame, lit, middleX, middleZ, radius);
        if (middle) {
            middleParts(buffers, at, window, frame, lit.over().at(middleX, middleZ), middleX, middleZ, radius);
        }
        pose.popPose();
    }

    private static void middleParts(MultiBufferSource buffers, PoseStack.Pose at, FloorWindowBlockEntity window, Frame frame, int light,
                                    float middleX, float middleZ, double radius) {
        int shade = shade(window.getLevel(), frame.out());
        VertexConsumer steel = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
        Round round = new Round(middleX, middleZ, frame.worldUp());
        ring(steel, at, light, shaded(STEEL, shade), round, window.radius());
        if (radius < SHUT) {
            return;
        }
        irisWall(steel, at, light, round, radius);
        shaft(steel, at, light, round, window.radius(), window.shaft());
        VertexConsumer glass = buffers.getBuffer(RenderType.entityTranslucent(FlatQuads.WHITE));
        glass(glass, at, light, shaded(GLASS, shade), round, radius);
        double scale = window.radius() / FloorWindowBlock.RADIUS;
        for (double glint : GLINTS) {
            glint(glass, at, light, shaded(GLINT, shade), round, radius, glint * scale, GLINT_HALF * scale);
        }
    }

    private record Round(float x, float z, Vector3f up) {
        float x(int face, double out) {
            return (float) (x + COS[face] * out);
        }

        float z(int face, double out) {
            return (float) (z + SIN[face] * out);
        }
    }

    private static FloorWindowBlockEntity middleOf(FloorWindowBlockEntity window) {
        Level level = window.getLevel();
        return level != null && level.getBlockEntity(window.middle()) instanceof FloorWindowBlockEntity middle ? middle : window;
    }

    @Override
    public AABB getRenderBoundingBox(FloorWindowBlockEntity window) {
        AABB own = new AABB(window.getBlockPos());
        double across = window.radius() + 1;
        return window.toMiddle().equals(BlockPos.ZERO) ? own.inflate(across).expandTowards(0, -window.shaft(), 0) : own;
    }

    private static void floor(VertexConsumer cover, PoseStack.Pose at, FloorWindowBlockEntity window, Frame frame, Lit lit, float middleX,
                              float middleZ, double radius) {
        Cover over = Cover.of(window, frame, frame.out(), 1, lit.over());
        Cover under = Cover.of(window, frame, frame.out().getOpposite(), 0, lit.under());
        for (Strip strip : strips(middleX, middleZ, radius)) {
            strip(cover, at, frame.worldUp(), over, under, strip);
        }
    }

    private static List<Strip> strips(double middleX, double middleZ, double iris) {
        if (iris < SHUT) {
            return List.of(new Strip(0, 1, 0, 1, 0, 1));
        }
        double[] cuts = cuts(middleX, middleZ, iris);
        List<Strip> strips = new ArrayList<>();
        for (int cut = 0; cut + 1 < cuts.length; cut++) {
            if (cuts[cut + 1] <= cuts[cut]) {
                continue;
            }
            float near = (float) cuts[cut];
            float far = (float) cuts[cut + 1];
            double nearHalf = halfWidth(middleZ, iris, near);
            double farHalf = halfWidth(middleZ, iris, far);
            if (nearHalf <= 0 && farHalf <= 0) {
                strips.add(new Strip(near, far, 0, 1, 0, 1));
                continue;
            }
            strips.add(new Strip(near, far, 0, clamp(middleX - nearHalf), 0, clamp(middleX - farHalf)));
            strips.add(new Strip(near, far, clamp(middleX + nearHalf), 1, clamp(middleX + farHalf), 1));
        }
        return strips;
    }

    private static double[] cuts(double middleX, double middleZ, double iris) {
        double[] cuts = new double[STRIPS + 7];
        int count = 0;
        for (int strip = 0; strip <= STRIPS; strip++) {
            cuts[count++] = (double) strip / STRIPS;
        }
        cuts[count++] = middleZ - iris;
        cuts[count++] = middleZ + iris;
        for (int edge = 0; edge <= 1; edge++) {
            double across = Math.max(0, iris * iris - (edge - middleX) * (edge - middleX));
            cuts[count++] = middleZ - Math.sqrt(across);
            cuts[count++] = middleZ + Math.sqrt(across);
        }
        for (int cut = 0; cut < count; cut++) {
            cuts[cut] = Mth.clamp(cuts[cut], 0, 1);
        }
        Arrays.sort(cuts, 0, count);
        return Arrays.copyOf(cuts, count);
    }

    private static double halfWidth(double middleZ, double iris, double along) {
        double across = iris * iris - (along - middleZ) * (along - middleZ);
        return across > 0 ? Math.sqrt(across) : 0;
    }

    private static float clamp(double across) {
        return (float) Mth.clamp(across, 0, 1);
    }

    private static void strip(VertexConsumer cover, PoseStack.Pose at, Vector3f up, Cover over, Cover under, Strip strip) {
        if (strip.nearTo() <= strip.nearFrom() && strip.farTo() <= strip.farFrom()) {
            return;
        }
        corner(cover, at, up, over, strip.nearFrom(), 1, strip.near());
        corner(cover, at, up, over, strip.farFrom(), 1, strip.far());
        corner(cover, at, up, over, strip.farTo(), 1, strip.far());
        corner(cover, at, up, over, strip.nearTo(), 1, strip.near());
        corner(cover, at, up, under, strip.nearFrom(), 0, strip.near());
        corner(cover, at, up, under, strip.nearTo(), 0, strip.near());
        corner(cover, at, up, under, strip.farTo(), 0, strip.far());
        corner(cover, at, up, under, strip.farFrom(), 0, strip.far());
    }

    private static void corner(VertexConsumer cover, PoseStack.Pose at, Vector3f up, Cover face, float x, float y, float z) {
        float u = face.u() + face.uX() * x + face.uZ() * z;
        float v = face.v() + face.vX() * x + face.vZ() * z;
        cover.addVertex(at, x, y, z).setColor(face.colour()).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(face.light().at(x, z))
            .setNormal(at, up.x, up.y, up.z);
    }

    private static void sides(VertexConsumer cover, PoseStack.Pose at, FloorWindowBlockEntity window, Lit lit) {
        if (lit.sides().isEmpty()) {
            return;
        }
        BlockState floor = window.floor();
        Level level = window.getLevel();
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(floor);
        for (Side side : lit.sides()) {
            SAME.setSeed(0);
            int shade = shade(level, side.toward());
            for (BakedQuad quad : model.getQuads(floor, side.toward(), SAME, ModelData.EMPTY, null)) {
                sideQuad(cover, at, quad, shaded(tint(quad, floor, level, window.getBlockPos()), shade), side);
            }
        }
    }

    private static int tint(BakedQuad quad, BlockState block, @Nullable Level level, BlockPos at) {
        if (!quad.isTinted() || level == null) {
            return 0xFFFFFFFF;
        }
        return 0xFF000000 | Minecraft.getInstance().getBlockColors().getColor(block, level, at, quad.getTintIndex());
    }

    private static void sideQuad(VertexConsumer cover, PoseStack.Pose at, BakedQuad quad, int colour, Side side) {
        int[] data = quad.getVertices();
        Direction[] axes = sideAxes(side.toward());
        for (int corner = 0; corner < 4; corner++) {
            int from = corner * IQuadTransformer.STRIDE;
            float x = Float.intBitsToFloat(data[from + IQuadTransformer.POSITION]);
            float y = Float.intBitsToFloat(data[from + IQuadTransformer.POSITION + 1]);
            float z = Float.intBitsToFloat(data[from + IQuadTransformer.POSITION + 2]);
            float u = Float.intBitsToFloat(data[from + IQuadTransformer.UV0]);
            float v = Float.intBitsToFloat(data[from + IQuadTransformer.UV0 + 1]);
            int light = side.light().at(along(axes[0], x, y, z), along(axes[1], x, y, z));
            cover.addVertex(at, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
        }
    }

    private static Direction[] sideAxes(Direction toward) {
        return switch (toward.getAxis()) {
            case X -> new Direction[] {Direction.SOUTH, Direction.UP};
            case Y -> new Direction[] {Direction.EAST, Direction.SOUTH};
            case Z -> new Direction[] {Direction.EAST, Direction.UP};
        };
    }

    private static float along(Direction way, float x, float y, float z) {
        return switch (way.getAxis()) {
            case X -> x;
            case Y -> y;
            case Z -> z;
        };
    }

    private static Lit lit(FloorWindowBlockEntity window, Frame frame, int own) {
        long now = DrawingClock.wholeTicks();
        Lit known = LIT.get(window);
        if (known == null || now - known.at() >= LIGHT_EVERY || now < known.at()) {
            BlockPos pos = window.getBlockPos();
            Level level = window.getLevel();
            Corners over = corners(level, pos.relative(frame.out()), frame.alongX(), frame.alongZ(), own);
            Corners under = corners(level, pos.relative(frame.out().getOpposite()), frame.alongX(), frame.alongZ(), own);
            known = new Lit(over, under, openSides(window, frame, own), now);
            LIT.put(window, known);
        }
        return known;
    }

    private static List<Side> openSides(FloorWindowBlockEntity window, Frame frame, int own) {
        Level level = window.getLevel();
        if (level == null) {
            return List.of();
        }
        BlockPos pos = window.getBlockPos();
        List<Side> open = new ArrayList<>();
        for (Direction toward : new Direction[] {frame.alongX(), frame.alongX().getOpposite(), frame.alongZ(), frame.alongZ().getOpposite()}) {
            BlockPos beside = pos.relative(toward);
            boolean windowBeside = level.getBlockState(beside).getBlock() instanceof FloorWindowBlock;
            if (!windowBeside && Block.shouldRenderFace(window.floor(), level, pos, toward, beside)) {
                Direction[] axes = sideAxes(toward);
                open.add(new Side(toward, corners(level, beside, axes[0], axes[1], own)));
            }
        }
        return open;
    }

    private static Corners corners(@Nullable Level level, BlockPos before, Direction first, Direction second, int own) {
        int[] blocks = new int[9];
        int[] sky = new int[9];
        for (int cell = 0; cell < 9; cell++) {
            BlockPos at = before.relative(first, cell % 3 - 1).relative(second, cell / 3 - 1);
            int light = level == null ? own : LevelRenderer.getLightColor(level, at);
            blocks[cell] = LightTexture.block(light);
            sky[cell] = LightTexture.sky(light);
        }
        return new Corners(cornerMean(blocks), cornerMean(sky));
    }

    private static float[] cornerMean(int[] grid) {
        float[] corners = new float[4];
        for (int corner = 0; corner < 4; corner++) {
            int x = corner % 2;
            int z = corner / 2;
            corners[corner] = (grid[z * 3 + x] + grid[z * 3 + x + 1] + grid[(z + 1) * 3 + x] + grid[(z + 1) * 3 + x + 1]) / 4F;
        }
        return corners;
    }

    private record Corners(float[] block, float[] sky) {
        private static final float LEVEL = 16;
        private static final int SKY_SHIFT = 16;

        int at(float x, float z) {
            return Math.round(blend(block, x, z) * LEVEL) | Math.round(blend(sky, x, z) * LEVEL) << SKY_SHIFT;
        }

        private static float blend(float[] corners, float x, float z) {
            return Mth.lerp(z, Mth.lerp(x, corners[0], corners[1]), Mth.lerp(x, corners[2], corners[3]));
        }
    }

    private static int shade(@Nullable Level level, Direction facing) {
        return level == null ? 255 : Math.round(level.getShade(facing, true) * 255);
    }

    private static int shaded(int colour, int shade) {
        return FastColor.ARGB32.color(FastColor.ARGB32.alpha(colour), FastColor.ARGB32.red(colour) * shade / 255,
            FastColor.ARGB32.green(colour) * shade / 255, FastColor.ARGB32.blue(colour) * shade / 255);
    }

    private static void ring(VertexConsumer steel, PoseStack.Pose at, int light, int colour, Round round, double inner) {
        double outer = inner + RING;
        float y = 1 + PROUD;
        Vector3f up = round.up();
        for (int face = 0; face < FACES; face++) {
            FlatQuads.quad(steel, at, light, colour, up.x, up.y, up.z, round.x(face, inner), y, round.z(face, inner), round.x(face, outer), y,
                round.z(face, outer), round.x(face + 1, outer), y, round.z(face + 1, outer), round.x(face + 1, inner), y, round.z(face + 1, inner));
        }
    }

    private static void irisWall(VertexConsumer steel, PoseStack.Pose at, int light, Round round, double iris) {
        tube(steel, at, light, round, iris, 0, GLASS_Y);
    }

    private static void shaft(VertexConsumer steel, PoseStack.Pose at, int light, Round round, double out, int depth) {
        if (depth > 0) {
            tube(steel, at, light, round, out, -depth, 0);
        }
    }

    private static void tube(VertexConsumer steel, PoseStack.Pose at, int light, Round round, double out, float foot, float head) {
        for (int face = 0; face < FACES; face++) {
            tubeCorner(steel, at, light, round, face, out, foot);
            tubeCorner(steel, at, light, round, face, out, head);
            tubeCorner(steel, at, light, round, face + 1, out, head);
            tubeCorner(steel, at, light, round, face + 1, out, foot);
        }
    }

    private static void tubeCorner(VertexConsumer steel, PoseStack.Pose at, int light, Round round, int face, double out, float y) {
        steel.addVertex(at, round.x(face, out), y, round.z(face, out)).setColor(STEEL_DARK).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(at, (float) -COS[face], 0, (float) -SIN[face]);
    }

    private static void glass(VertexConsumer glass, PoseStack.Pose at, int light, int colour, Round round, double iris) {
        Vector3f up = round.up();
        for (int face = 0; face < FACES; face++) {
            FlatQuads.quad(glass, at, light, colour, up.x, up.y, up.z, round.x(), GLASS_Y, round.z(), round.x(face, iris), GLASS_Y,
                round.z(face, iris), round.x(face + 1, iris), GLASS_Y, round.z(face + 1, iris), round.x(face + 1, iris), GLASS_Y, round.z(face + 1, iris));
        }
    }

    private static void glint(VertexConsumer glass, PoseStack.Pose at, int light, int colour, Round round, double iris, double off, double half) {
        double from = off - half;
        double to = off + half;
        if (Math.abs(from) >= iris || Math.abs(to) >= iris) {
            return;
        }
        double fromHalf = Math.sqrt(iris * iris - from * from);
        double toHalf = Math.sqrt(iris * iris - to * to);
        float y = GLASS_Y + PROUD;
        Vector3f up = round.up();
        FlatQuads.quad(glass, at, light, colour, up.x, up.y, up.z, glintX(round, from, -fromHalf), y, glintZ(round, from, -fromHalf),
            glintX(round, from, fromHalf), y, glintZ(round, from, fromHalf), glintX(round, to, toHalf), y, glintZ(round, to, toHalf),
            glintX(round, to, -toHalf), y, glintZ(round, to, -toHalf));
    }

    private static float glintX(Round round, double across, double along) {
        return (float) (round.x() + (across + along) * Mth.SQRT_OF_TWO / 2);
    }

    private static float glintZ(Round round, double across, double along) {
        return (float) (round.z() + (along - across) * Mth.SQRT_OF_TWO / 2);
    }
}
