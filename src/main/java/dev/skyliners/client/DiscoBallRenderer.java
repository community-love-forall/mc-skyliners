package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.DiscoBallBlock;
import dev.skyliners.block.DiscoBallBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;

public class DiscoBallRenderer implements BlockEntityRenderer<DiscoBallBlockEntity> {
    private static final ResourceLocation MIRRORS = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/block/disco_ball.png");
    private static final ResourceLocation GLINT = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/disco_glint.png");
    private static final int RINGS = 10;
    private static final int WIDEST = 24;
    private static final int FEWEST = 4;
    private static final float DULLEST = 0.65F;
    private static final float TINT = 0.3F;
    private static final int TILE_COLOURS = 12;
    private static final float[][] CORNER_UVS = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
    private static final long TILES_SEED = 0xD15C0;
    private static final Vector3f[] GLINT_LIGHTS = {
        new Vector3f(-0.6F, 0.7F, -0.4F).normalize(),
        new Vector3f(0.7F, 0.5F, 0.5F).normalize(),
        new Vector3f(0.2F, -0.4F, 0.9F).normalize(),
    };
    private static final float SHARPNESS = 80;
    private static final float GLINT_SIZE = 0.6F;
    private static final float FAINTEST = 0.05F;
    private static final float TWINKLE = 0.35F;
    private static final float TWINKLE_SPEED = 0.9F;
    private static final float OVER_TILE = 0.02F;
    private static final float GLINT_WHITE = 0.5F;
    private static final List<Tile> TILES = tiles();

    private record Tile(Vector3f[] corners, Vector3f middle, Vector3f normal, float shine, int colour) {
    }

    @Override
    public void render(DiscoBallBlockEntity ball, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (ball.getLevel() == null) {
            return;
        }
        if (!Sight.ahead(pose.last())) {
            return;
        }
        float power = ball.power(partialTick);
        float ticks = (float) DrawingClock.ticks(partialTick);
        pose.pushPose();
        Vec3 centre = DiscoBallBlock.centre(ball.getBlockState());
        pose.translate(centre.x, centre.y, centre.z);
        Matrix3f room = new Matrix3f(pose.last().normal());
        pose.mulPose(Axis.YP.rotation(ball.turned(partialTick)));
        PoseStack.Pose turned = pose.last();
        float[][] colours = new float[TILE_COLOURS][];
        for (int i = 0; i < colours.length; i++) {
            colours[i] = rgb(DiscoLights.colour(i, ticks));
        }
        float tint = TINT * power;
        VertexConsumer mirrors = buffers.getBuffer(RenderType.entitySolid(MIRRORS));
        for (Tile tile : TILES) {
            float[] rgb = colours[tile.colour()];
            float r = tile.shine() * Mth.lerp(tint, 1, rgb[0]);
            float g = tile.shine() * Mth.lerp(tint, 1, rgb[1]);
            float b = tile.shine() * Mth.lerp(tint, 1, rgb[2]);
            Vector3f n = tile.normal();
            for (int corner = 0; corner < CORNER_UVS.length; corner++) {
                Vector3f at = tile.corners()[corner];
                mirrors.addVertex(turned, at.x, at.y, at.z).setColor(r, g, b, 1).setUv(CORNER_UVS[corner][0], CORNER_UVS[corner][1])
                    .setOverlay(overlay).setLight(light).setNormal(turned, n.x, n.y, n.z);
            }
        }
        if (power > 0) {
            glints(turned, room, buffers.getBuffer(RenderType.eyes(GLINT)), power, ticks, colours);
        }
        pose.popPose();
    }

    private static void glints(PoseStack.Pose turned, Matrix3f room, VertexConsumer glints, float power, float ticks, float[][] colours) {
        Vector3f[] lights = new Vector3f[GLINT_LIGHTS.length];
        for (int i = 0; i < lights.length; i++) {
            lights[i] = room.transform(GLINT_LIGHTS[i], new Vector3f());
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Matrix3f back = new Matrix3f(turned.normal()).transpose();
        Vector3f left = back.transform(camera.getLeftVector(), new Vector3f());
        Vector3f up = back.transform(camera.getUpVector(), new Vector3f());
        Vector3f toCamera = new Vector3f();
        Vector3f facing = new Vector3f();
        Vector3f half = new Vector3f();
        for (Tile tile : TILES) {
            turned.pose().transformPosition(tile.middle(), toCamera).negate().normalize();
            turned.normal().transform(tile.normal(), facing);
            if (facing.dot(toCamera) <= 0) {
                continue;
            }
            float glint = 0;
            int brightest = 0;
            for (int i = 0; i < lights.length; i++) {
                float seen = (float) Math.pow(Math.max(0, facing.dot(half.set(lights[i]).add(toCamera).normalize())), SHARPNESS);
                if (seen > glint) {
                    glint = seen;
                    brightest = i;
                }
            }
            float twinkle = 1 - TWINKLE * (0.5F + 0.5F * Mth.sin(ticks * TWINKLE_SPEED + tile.colour()));
            float strength = glint * power * twinkle;
            if (strength >= FAINTEST) {
                glint(glints, turned, tile, left, up, strength, colours[brightest]);
            }
        }
    }

    private static void glint(VertexConsumer glints, PoseStack.Pose turned, Tile tile, Vector3f left, Vector3f up, float strength, float[] rgb) {
        Vector3f middle = new Vector3f(tile.normal()).mul(OVER_TILE).add(tile.middle());
        float size = GLINT_SIZE / 2 * strength;
        float r = strength * Mth.lerp(GLINT_WHITE, rgb[0], 1);
        float g = strength * Mth.lerp(GLINT_WHITE, rgb[1], 1);
        float b = strength * Mth.lerp(GLINT_WHITE, rgb[2], 1);
        float[][] corners = {{1, -1, 0, 1}, {-1, -1, 1, 1}, {-1, 1, 1, 0}, {1, 1, 0, 0}};
        for (float[] corner : corners) {
            float x = middle.x + (left.x * corner[0] + up.x * corner[1]) * size;
            float y = middle.y + (left.y * corner[0] + up.y * corner[1]) * size;
            float z = middle.z + (left.z * corner[0] + up.z * corner[1]) * size;
            glints.addVertex(turned, x, y, z).setColor(r, g, b, 1).setUv(corner[2], corner[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(turned, tile.normal().x, tile.normal().y, tile.normal().z);
        }
    }

    private static float[] rgb(int colour) {
        return new float[]{(colour >> 16 & 0xFF) / 255F, (colour >> 8 & 0xFF) / 255F, (colour & 0xFF) / 255F};
    }

    private static List<Tile> tiles() {
        RandomSource random = RandomSource.create(TILES_SEED);
        List<Tile> tiles = new ArrayList<>();
        for (int ring = 0; ring < RINGS; ring++) {
            float bottom = Mth.PI * ring / RINGS - Mth.HALF_PI;
            float top = bottom + Mth.PI / RINGS;
            int count = Math.max(FEWEST, Math.round(WIDEST * Mth.cos((bottom + top) / 2)));
            float offset = ring % 2 == 0 ? 0 : 0.5F;
            for (int i = 0; i < count; i++) {
                float from = Mth.TWO_PI * (i + offset) / count;
                float to = Mth.TWO_PI * (i + 1 + offset) / count;
                Vector3f[] corners = {point(bottom, from), point(bottom, to), point(top, to), point(top, from)};
                Vector3f middle = new Vector3f();
                for (Vector3f corner : corners) {
                    middle.add(corner);
                }
                middle.div(corners.length);
                tiles.add(new Tile(corners, middle, new Vector3f(middle).normalize(), Mth.lerp(random.nextFloat(), DULLEST, 1),
                    random.nextInt(TILE_COLOURS)));
            }
        }
        return tiles;
    }

    private static Vector3f point(float up, float round) {
        float radius = (float) DiscoBallBlock.RADIUS;
        float level = Mth.cos(up);
        return new Vector3f(radius * level * Mth.sin(round), radius * Mth.sin(up), radius * level * Mth.cos(round));
    }

    @Override
    public AABB getRenderBoundingBox(DiscoBallBlockEntity ball) {
        return new AABB(ball.getBlockPos()).inflate(GLINT_SIZE / 2);
    }
}
