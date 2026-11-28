package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.AirstairFlight;
import dev.skyliners.block.Airstairs;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class AirstairRenderer<T extends BlockEntity & Airstairs> implements BlockEntityRenderer<T> {
    private static final int VIEW_DISTANCE = 256;
    private static final int REACH_MARGIN = 16;
    private static final Map<AirstairFlight.Part, ResourceLocation> TEXTURES = new EnumMap<>(Map.of(
        AirstairFlight.Part.TREAD, texture("airstair_tread"),
        AirstairFlight.Part.NOSING, texture("airstair_nosing"),
        AirstairFlight.Part.STRINGER, texture("airstair_stringer"),
        AirstairFlight.Part.RAIL, texture("airstair_rail"),
        AirstairFlight.Part.POST, texture("airstair_rail"),
        AirstairFlight.Part.HATCH, texture("airstair_hatch"),
        AirstairFlight.Part.TRACK, texture("airlock_post"),
        AirstairFlight.Part.CARRIAGE, texture("airstair_nosing"),
        AirstairFlight.Part.ROD, texture("airstair_rail")
    ));
    private static final ResourceLocation SKIN = texture("airframe_panel");

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "block/" + name);
    }

    @Override
    public void render(T airstairs, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = airstairs.getLevel();
        AirstairFlight.Motion motion = airstairs.motion(partialTick);
        Airstairs.Frame frame = airstairs.frame();
        if (level == null || motion == null || frame == null) {
            return;
        }
        Direction out = frame.out();
        Painter paint = new Painter(buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), level, frame.at(), out, frame.right());
        BlockPos from = frame.at().subtract(airstairs.getBlockPos());
        pose.pushPose();
        pose.translate(from.getX(), from.getY(), from.getZ());
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-out.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        AirstairFlight.draw(motion, (box, min, max, kind) -> paint.box(pose, box, min, max, kind));
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(T airstairs) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(T airstairs) {
        AirstairFlight.Motion motion = airstairs.motion(0);
        int reach = (motion == null ? 0 : motion.rise()) + REACH_MARGIN;
        return new AABB(airstairs.getBlockPos()).inflate(reach);
    }

    private record Painter(VertexConsumer consumer, Level level, BlockPos frame, Direction out, Direction right) {
        TextureAtlasSprite sprite(ResourceLocation texture) {
            return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        }

        int light(Matrix4f box, Vector3f min, Vector3f max) {
            Vector3f middle = box.transformPosition(new Vector3f(min).add(max).mul(0.5F));
            BlockPos at = frame.relative(right, Mth.floor(middle.x)).above(Mth.floor(middle.y)).relative(out, Mth.floor(middle.z));
            return SableClient.light(level, at);
        }

        void box(PoseStack stack, Matrix4f box, Vector3f min, Vector3f max, AirstairFlight.Part part) {
            stack.pushPose();
            stack.mulPose(box);
            PoseStack.Pose pose = stack.last();
            float radius = new Vector3f(max).sub(min).length() / 2;
            if (!Sight.ahead(pose, (min.x + max.x) / 2, (min.y + max.y) / 2, (min.z + max.z) / 2, radius)) {
                stack.popPose();
                return;
            }
            int light = light(box, min, max);
            TextureAtlasSprite face = sprite(TEXTURES.get(part));
            TextureAtlasSprite edge = part == AirstairFlight.Part.HATCH ? sprite(SKIN) : face;
            float x0 = min.x;
            float y0 = min.y;
            float z0 = min.z;
            float x1 = max.x;
            float y1 = max.y;
            float z1 = max.z;
            float dx = x1 - x0;
            float dy = y1 - y0;
            float dz = z1 - z0;
            if (part == AirstairFlight.Part.HATCH) {
                quad(pose, face, light, 0, 0, 1, x0, y0, z1, 0, 1, x1, y0, z1, 1, 1, x1, y1, z1, 1, 0, x0, y1, z1, 0, 0);
            } else {
                quad(pose, face, light, 0, 0, 1, x0, y0, z1, 0, px(dy), x1, y0, z1, px(dx), px(dy), x1, y1, z1, px(dx), 0, x0, y1, z1, 0, 0);
            }
            quad(pose, edge, light, 0, 0, -1, x1, y0, z0, 0, px(dy), x0, y0, z0, px(dx), px(dy), x0, y1, z0, px(dx), 0, x1, y1, z0, 0, 0);
            quad(pose, face, light, 0, 1, 0, x0, y1, z1, 0, px(dz), x1, y1, z1, px(dx), px(dz), x1, y1, z0, px(dx), 0, x0, y1, z0, 0, 0);
            quad(pose, edge, light, 0, -1, 0, x0, y0, z0, 0, px(dz), x1, y0, z0, px(dx), px(dz), x1, y0, z1, px(dx), 0, x0, y0, z1, 0, 0);
            quad(pose, edge, light, 1, 0, 0, x1, y0, z1, 0, px(dy), x1, y0, z0, px(dz), px(dy), x1, y1, z0, px(dz), 0, x1, y1, z1, 0, 0);
            quad(pose, edge, light, -1, 0, 0, x0, y0, z0, 0, px(dy), x0, y0, z1, px(dz), px(dy), x0, y1, z1, px(dz), 0, x0, y1, z0, 0, 0);
            stack.popPose();
        }

        private static float px(float length) {
            return Math.min(1, length);
        }

        void quad(PoseStack.Pose pose, TextureAtlasSprite sprite, int light, float nx, float ny, float nz, float... corners) {
            Vector3f normal = pose.transformNormal(nx, ny, nz, new Vector3f());
            for (int i = 0; i < 4; i++) {
                int at = i * 5;
                consumer.addVertex(pose, corners[at], corners[at + 1], corners[at + 2])
                    .setColor(255, 255, 255, 255)
                    .setUv(sprite.getU(corners[at + 3]), sprite.getV(corners[at + 4]))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(normal.x, normal.y, normal.z);
            }
        }
    }
}
