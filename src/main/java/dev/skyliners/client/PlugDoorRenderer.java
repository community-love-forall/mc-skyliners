package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.PlugDoorBlock;
import dev.skyliners.block.PlugDoorBlockEntity;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

public class PlugDoorRenderer implements BlockEntityRenderer<PlugDoorBlockEntity> {
    private static final float DEPTH = PlugDoorBlock.DEPTH / 16F;
    private static final float LIFT = 1 / 16F;
    private static final float GAP = 0.05F;
    private static final float PLUG_SHARE = 0.25F;
    private static final float TOP_SWING = 110;
    private static final float ARM_THICK = 0.1F;
    private static final float ARM_TALL = 0.3F;
    private static final int VIEW_DISTANCE = 1024;
    private static final ResourceLocation ARM = texture("landing_gear");
    private static final ResourceLocation GLASS_PICTURE = texture("plug_door_glass");
    private static final int FEWEST_ROWS = 2;
    private static final RenderType GLASS = RenderType.create(Skyliners.MOD_ID + "_plug_door_glass", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_CULL_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setOverlayState(RenderStateShard.OVERLAY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "block/" + name);
    }

    @Override
    public void render(PlugDoorBlockEntity door, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = door.getLevel();
        BlockState state = door.getBlockState();
        int rows = door.rows();
        if (level == null || !PlugDoorBlock.isController(state) || rows == 0) {
            return;
        }
        float progress = door.progress(partialTick);
        Direction out = state.getValue(PlugDoorBlock.FACING);
        PlugDoorBlock.Hinge hinge = state.getValue(PlugDoorBlock.HINGE);
        Painter paint = Painter.of(buffers, level, door.getBlockPos(), out, rows, progress > 0);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-out.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        if (hinge == PlugDoorBlock.Hinge.TOP) {
            swingUp(paint, pose, rows, door.standoff(), progress);
        } else {
            swing(paint, pose, rows, hinge, door.standoff(), progress);
        }
        pose.popPose();
    }

    private static void swingUp(Painter paint, PoseStack pose, int rows, float standoff, float progress) {
        boolean recessed = standoff > 0;
        float plug = recessed ? ease(Math.clamp(progress / PLUG_SHARE, 0F, 1F)) : 0;
        float swing = recessed ? ease(Math.clamp((progress - PLUG_SHARE) / (1 - PLUG_SHARE), 0F, 1F)) : ease(progress);
        pose.pushPose();
        pose.translate(0, rows, 1 + standoff * plug);
        pose.mulPose(Axis.XN.rotationDegrees(TOP_SWING * swing));
        pose.translate(0, -rows, -1);
        panel(paint, pose.last(), rows, PlugDoorBlock.Hinge.TOP);
        pose.popPose();
    }

    private static void swing(Painter paint, PoseStack pose, int rows, PlugDoorBlock.Hinge hinge, float standoff, float progress) {
        int side = hinge == PlugDoorBlock.Hinge.RIGHT ? 1 : -1;
        float plug = ease(Math.clamp(progress / PLUG_SHARE, 0F, 1F));
        float turn = (float) Math.PI * ease(Math.clamp((progress - PLUG_SHARE) / (1 - PLUG_SHARE), 0F, 1F));
        float arm = (PlugDoorBlock.COLUMNS + GAP) / 2;
        float dx = side * arm * (1 - (float) Math.cos(turn));
        float dy = LIFT * plug;
        float dz = standoff * plug + arm * (float) Math.sin(turn);
        if (turn > 0) {
            float crown = 1 - DEPTH;
            float hingeX = PlugDoorBlock.COLUMNS / 2F + side * arm;
            arm(paint, pose, hingeX, rows / 2F + dy, crown + standoff, PlugDoorBlock.COLUMNS / 2F + dx, crown + dz);
        }
        pose.pushPose();
        pose.translate(dx, dy, dz);
        panel(paint, pose.last(), rows, hinge);
        pose.popPose();
    }

    private static void arm(Painter paint, PoseStack pose, float x, float y, float z, float toX, float toZ) {
        float length = (float) Math.hypot(toX - x, toZ - z);
        pose.pushPose();
        pose.translate(x, y - ARM_TALL / 2, z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(-(toZ - z), toX - x)));
        paint.box(pose.last(), 0, 0, -ARM_THICK / 2, length, ARM_TALL, ARM_THICK / 2, paint.sprite(ARM));
        pose.popPose();
    }

    private static void panel(Painter paint, PoseStack.Pose pose, int rows, PlugDoorBlock.Hinge hinge) {
        TextureAtlasSprite outside = paint.sprite(face(hinge, rows, ""));
        TextureAtlasSprite inside = paint.sprite(face(hinge, rows, "_inside"));
        TextureAtlasSprite glass = paint.sprite(GLASS_PICTURE);
        List<PlugDoorMesh.Quad> quads = PlugDoorMesh.of(hinge, rows);
        Vector3f eye = Sight.eye(pose);
        for (PlugDoorMesh.Quad quad : quads) {
            if (quad.glass() || quad.side() == PlugDoorMesh.Side.EDGE && !paint.moved() || !quad.faces(eye)) {
                continue;
            }
            boolean in = quad.side() == PlugDoorMesh.Side.INSIDE;
            paint.quad(paint.solid(), pose, in ? inside : outside, paint.light(quad.column(), quad.row(), !in), quad.shade(),
                quad.nx(), quad.ny(), quad.nz(), quad.corners());
        }
        VertexConsumer see = paint.glass();
        for (PlugDoorMesh.Quad quad : quads) {
            if (quad.glass() && quad.faces(eye)) {
                boolean in = quad.side() == PlugDoorMesh.Side.INSIDE;
                paint.quad(see, pose, glass, paint.light(quad.column(), quad.row(), !in), quad.shade(),
                    quad.nx(), quad.ny(), quad.nz(), quad.corners());
            }
        }
    }

    private static ResourceLocation face(PlugDoorBlock.Hinge hinge, int rows, String side) {
        String kind = hinge == PlugDoorBlock.Hinge.TOP ? "top" : "side";
        return texture("plug_door_" + kind + "_" + Math.clamp(rows, FEWEST_ROWS, PlugDoorBlock.MOST_ROWS) + side);
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    @Override
    public boolean shouldRenderOffScreen(PlugDoorBlockEntity door) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(PlugDoorBlockEntity door) {
        float reach = 2 * PlugDoorBlock.COLUMNS + 1;
        return new AABB(door.getBlockPos()).expandTowards(0, PlugDoorBlock.MOST_ROWS, 0).inflate(reach, 1, reach);
    }

    private record Painter(MultiBufferSource buffers, VertexConsumer solid, int[] lights, boolean moved) {
        static Painter of(MultiBufferSource buffers, Level level, BlockPos door, Direction out, int rows, boolean moved) {
            int[] lights = new int[rows * PlugDoorBlock.COLUMNS * 2];
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < PlugDoorBlock.COLUMNS; column++) {
                    BlockPos part = door.relative(out.getCounterClockWise(), column).above(row);
                    int at = (row * PlugDoorBlock.COLUMNS + column) * 2;
                    lights[at] = SableClient.light(level, part.relative(moved ? out : out.getOpposite()));
                    lights[at + 1] = SableClient.light(level, part.relative(out));
                }
            }
            return new Painter(buffers, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), lights, moved);
        }

        TextureAtlasSprite sprite(ResourceLocation texture) {
            return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        }

        VertexConsumer glass() {
            return buffers.getBuffer(GLASS);
        }

        int light(int column, int row, boolean outside) {
            return lights[(row * PlugDoorBlock.COLUMNS + column) * 2 + (outside ? 1 : 0)];
        }

        void quad(VertexConsumer consumer, PoseStack.Pose pose, TextureAtlasSprite sprite, int light, float shade, float nx, float ny, float nz, float... corners) {
            for (int i = 0; i < 4; i++) {
                int at = i * 5;
                consumer.addVertex(pose, corners[at], corners[at + 1], corners[at + 2])
                    .setColor(shade, shade, shade, 1)
                    .setUv(sprite.getU(corners[at + 3]), sprite.getV(corners[at + 4]))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
            }
        }

        void box(PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, TextureAtlasSprite sprite) {
            int light = light(0, 0, true);
            quad(solid, pose, sprite, light, 1, 0, 0, 1, x0, y0, z1, 0, 1, x1, y0, z1, 1, 1, x1, y1, z1, 1, 0, x0, y1, z1, 0, 0);
            quad(solid, pose, sprite, light, 1, 0, 0, -1, x1, y0, z0, 0, 1, x0, y0, z0, 1, 1, x0, y1, z0, 1, 0, x1, y1, z0, 0, 0);
            quad(solid, pose, sprite, light, 1, 0, 1, 0, x0, y1, z1, 0, 1, x1, y1, z1, 1, 1, x1, y1, z0, 1, 0, x0, y1, z0, 0, 0);
            quad(solid, pose, sprite, light, 1, 0, -1, 0, x0, y0, z0, 0, 1, x1, y0, z0, 1, 1, x1, y0, z1, 1, 0, x0, y0, z1, 0, 0);
            quad(solid, pose, sprite, light, 1, 1, 0, 0, x1, y0, z1, 0, 1, x1, y0, z0, 1, 1, x1, y1, z0, 1, 0, x1, y1, z1, 0, 0);
            quad(solid, pose, sprite, light, 1, -1, 0, 0, x0, y0, z0, 0, 1, x0, y0, z1, 1, 1, x0, y1, z1, 1, 0, x0, y1, z0, 0, 0);
        }
    }
}
