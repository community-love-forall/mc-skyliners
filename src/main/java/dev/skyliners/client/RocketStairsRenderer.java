package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AirlockDoorBlock;
import dev.skyliners.block.AirlockDoors;
import dev.skyliners.block.RocketStairsBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class RocketStairsRenderer implements BlockEntityRenderer<RocketStairsBlockEntity> {
    private static final ResourceLocation SKIN = block("airlock_door_skin");
    private static final ResourceLocation STRIPE = block("airlock_door_stripe");
    private static final ResourceLocation TRIM = block("airlock_door_trim");
    private static final ResourceLocation INSIDE = block("airlock_door_inside");
    private static final ResourceLocation EDGE = block("airlock_post");
    private static final int OPAQUE = 0xFF000000;
    private static final int PLAIN = 0xFFFFFFFF;
    private static final float BACK = (8 - AirlockDoorBlock.THICKNESS / 2F) / 16;
    private static final float FRONT = (8 + AirlockDoorBlock.THICKNESS / 2F) / 16;
    private static final float LAYER = 0.004F;
    private static final float GONE = 0.001F;

    private final AirstairRenderer<RocketStairsBlockEntity> airstairs = new AirstairRenderer<>();

    @Override
    public void render(RocketStairsBlockEntity stairs, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        airstairs.render(stairs, partialTick, pose, buffers, light, overlay);
        AirlockDoors doors = stairs.doors();
        Level level = stairs.getLevel();
        if (doors == null || level == null) {
            return;
        }
        float half = doors.width() / 2F;
        float slid = half * doors.openness(partialTick);
        if (slid >= half - GONE) {
            return;
        }
        BlockPos corner = doors.corner();
        BlockPos from = corner.subtract(stairs.getBlockPos());
        BlockPos over = corner.above(doors.rows());
        int lit = SableClient.light(level, corner.relative(doors.right(), doors.width() / 2).above());
        int skin = OPAQUE | ZeppelinPaint.tint(SkylinersRegistry.ZEPPELIN_COVER.get().defaultBlockState(), level, over, 0);
        int stripe = OPAQUE | ZeppelinPaint.tint(SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState(), level, over, 0);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.translate(from.getX(), from.getY(), from.getZ());
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-doors.out().toYRot()));
        pose.translate(-0.5, 0, -0.5);
        Look look = new Look(skin, stripe);
        new Leaf(pose.last(), consumer, lit, 0, half, -slid, doors.width(), doors.rows()).draw(look);
        new Leaf(pose.last(), consumer, lit, half, doors.width(), slid, doors.width(), doors.rows()).draw(look);
        pose.popPose();
    }

    private record Look(int skin, int stripe) {
    }

    private record Leaf(PoseStack.Pose pose, VertexConsumer consumer, int light, float from, float to, float slid, float width, int rows) {
        void draw(Look look) {
            float left = Math.max(from, from + slid);
            float right = Math.min(to, to + slid);
            if (right - left <= GONE) {
                return;
            }
            float u0 = (left - slid) / width;
            float u1 = (right - slid) / width;
            outside(sprite(SKIN), look.skin(), left, right, u0, u1, FRONT);
            outside(sprite(STRIPE), look.stripe(), left, right, u0, u1, FRONT + LAYER);
            outside(sprite(TRIM), PLAIN, left, right, u0, u1, FRONT + 2 * LAYER);
            inside(sprite(INSIDE), left, right, 1 - u0, 1 - u1);
            edges(sprite(EDGE), left, right);
        }

        private void outside(TextureAtlasSprite sprite, int colour, float left, float right, float u0, float u1, float z) {
            vertex(sprite, colour, left, 0, z, u0, 1, 0, 0, 1);
            vertex(sprite, colour, right, 0, z, u1, 1, 0, 0, 1);
            vertex(sprite, colour, right, rows, z, u1, 0, 0, 0, 1);
            vertex(sprite, colour, left, rows, z, u0, 0, 0, 0, 1);
        }

        private void inside(TextureAtlasSprite sprite, float left, float right, float uLeft, float uRight) {
            vertex(sprite, PLAIN, right, 0, BACK, uRight, 1, 0, 0, -1);
            vertex(sprite, PLAIN, left, 0, BACK, uLeft, 1, 0, 0, -1);
            vertex(sprite, PLAIN, left, rows, BACK, uLeft, 0, 0, 0, -1);
            vertex(sprite, PLAIN, right, rows, BACK, uRight, 0, 0, 0, -1);
        }

        private void edges(TextureAtlasSprite sprite, float left, float right) {
            vertex(sprite, PLAIN, left, rows, FRONT, 0, 0, 0, 1, 0);
            vertex(sprite, PLAIN, right, rows, FRONT, 1, 0, 0, 1, 0);
            vertex(sprite, PLAIN, right, rows, BACK, 1, 1, 0, 1, 0);
            vertex(sprite, PLAIN, left, rows, BACK, 0, 1, 0, 1, 0);
            vertex(sprite, PLAIN, left, 0, BACK, 0, 0, 0, -1, 0);
            vertex(sprite, PLAIN, right, 0, BACK, 1, 0, 0, -1, 0);
            vertex(sprite, PLAIN, right, 0, FRONT, 1, 1, 0, -1, 0);
            vertex(sprite, PLAIN, left, 0, FRONT, 0, 1, 0, -1, 0);
            side(sprite, left, -1);
            side(sprite, right, 1);
        }

        private void side(TextureAtlasSprite sprite, float x, float facing) {
            float near = facing > 0 ? FRONT : BACK;
            float far = facing > 0 ? BACK : FRONT;
            vertex(sprite, PLAIN, x, 0, near, 0, 1, facing, 0, 0);
            vertex(sprite, PLAIN, x, 0, far, 1, 1, facing, 0, 0);
            vertex(sprite, PLAIN, x, rows, far, 1, 0, facing, 0, 0);
            vertex(sprite, PLAIN, x, rows, near, 0, 0, facing, 0, 0);
        }

        private void vertex(TextureAtlasSprite sprite, int colour, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
            consumer.addVertex(pose, x, y, z).setColor(colour).setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    private static ResourceLocation block(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "block/" + name);
    }

    @Override
    public boolean shouldRenderOffScreen(RocketStairsBlockEntity stairs) {
        return airstairs.shouldRenderOffScreen(stairs);
    }

    @Override
    public int getViewDistance() {
        return airstairs.getViewDistance();
    }

    @Override
    public AABB getRenderBoundingBox(RocketStairsBlockEntity stairs) {
        return airstairs.getRenderBoundingBox(stairs);
    }
}
