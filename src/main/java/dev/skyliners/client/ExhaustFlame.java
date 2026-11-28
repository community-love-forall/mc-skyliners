package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.EngineFlames;
import dev.skyliners.block.EngineCoreBlockEntity;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class ExhaustFlame {
    private static final ResourceLocation FLAME = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/exhaust_flame.png");
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/exhaust_glow.png");
    static final float NOZZLE_BEHIND = 1.5F;
    private static final float HALF_WIDTH = 0.7F;
    private static final float IDLE_LENGTH = 0.8F;
    private static final float FULL_LENGTH = 4F;
    private static final float INNER = 0.6F;
    private static final float INNER_FLICKER = 1.3F;
    private static final float FLICKER = 0.1F;
    private static final float FLICKER_SPEED = 1.7F;
    private static final float FLICKER_RIPPLE = 2.7F;
    private static final float HALO_RADIUS = 0.8F;
    private static final int HALO_COLOUR = 0x5AC8FF;
    private static final float HALO_BEHIND = 0.05F;
    private static final float HOT_RADIUS = 0.4F;
    private static final int HOT_COLOUR = 0xE0FAFF;
    private static final float HOT_BEHIND = 0.1F;
    private static final float BURNING = 0.02F;
    private static final float FADE_IN = 0.1F;
    private static final float IDLE_BRIGHTNESS = 0.5F;
    private static final float ON_AXIS = 1.0E-3F;
    private static final float END_ON = 0.5F;

    private ExhaustFlame() {
    }

    static boolean burning(EngineCoreBlockEntity engine, Level level, Direction nose) {
        return SkylinersConfig.ENGINE_FLAMES.get() == EngineFlames.LIGHTWEIGHT_FLAME
            && Minecraft.getInstance().options.graphicsMode().get() != GraphicsStatus.FAST
            && engine.spool() > BURNING
            && !level.getBlockState(engine.getBlockPos().relative(nose.getOpposite())).isAir();
    }

    static void draw(EngineCoreBlockEntity engine, Level level, float radius, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        float spool = engine.spool();
        float brightness = Math.min(1, spool / FADE_IN) * (IDLE_BRIGHTNESS + (1 - IDLE_BRIGHTNESS) * spool);
        float length = radius * (IDLE_LENGTH + (FULL_LENGTH - IDLE_LENGTH) * spool);
        float time = (float) DrawingClock.ticks(partialTick) + Math.floorMod(engine.getBlockPos().hashCode(), 100);
        pose.pushPose();
        pose.translate(0, 0, -NOZZLE_BEHIND);
        PoseStack.Pose nozzle = pose.last();
        Vector3f eye = Sight.eye(nozzle);
        float off = (float) Math.hypot(eye.x, eye.y);
        float sideX = off < ON_AXIS ? 1 : -eye.y / off;
        float sideY = off < ON_AXIS ? 0 : eye.x / off;
        float side = off < ON_AXIS ? 0 : Math.min(1, off / eye.length() / END_ON);
        float half = radius * HALF_WIDTH;
        VertexConsumer flame = buffers.getBuffer(RenderType.eyes(FLAME));
        strip(flame, nozzle, sideX * half, sideY * half, length * flicker(time), brightness * side);
        strip(flame, nozzle, sideX * half * INNER, sideY * half * INNER, length * INNER * flicker(time * INNER_FLICKER), brightness * side);
        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GLOW));
        glow(glow, nozzle, radius * HALO_RADIUS, HALO_BEHIND, HALO_COLOUR, brightness);
        glow(glow, nozzle, radius * HOT_RADIUS, HOT_BEHIND, HOT_COLOUR, brightness);
        pose.popPose();
    }

    private static float flicker(float time) {
        return 1 + FLICKER * (0.6F * Mth.sin(time * FLICKER_SPEED) + 0.4F * Mth.sin(time * FLICKER_SPEED * FLICKER_RIPPLE));
    }

    private static void strip(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float length, float brightness) {
        vertex(consumer, pose, -x, -y, 0, 0, 0, brightness, brightness, brightness);
        vertex(consumer, pose, x, y, 0, 1, 0, brightness, brightness, brightness);
        vertex(consumer, pose, x, y, -length, 1, 1, brightness, brightness, brightness);
        vertex(consumer, pose, -x, -y, -length, 0, 1, brightness, brightness, brightness);
        vertex(consumer, pose, -x, -y, -length, 0, 1, brightness, brightness, brightness);
        vertex(consumer, pose, x, y, -length, 1, 1, brightness, brightness, brightness);
        vertex(consumer, pose, x, y, 0, 1, 0, brightness, brightness, brightness);
        vertex(consumer, pose, -x, -y, 0, 0, 0, brightness, brightness, brightness);
    }

    private static void glow(VertexConsumer consumer, PoseStack.Pose pose, float radius, float behind, int colour, float brightness) {
        float red = (colour >> 16 & 0xFF) / 255F * brightness;
        float green = (colour >> 8 & 0xFF) / 255F * brightness;
        float blue = (colour & 0xFF) / 255F * brightness;
        vertex(consumer, pose, -radius, -radius, -behind, 0, 1, red, green, blue);
        vertex(consumer, pose, radius, -radius, -behind, 1, 1, red, green, blue);
        vertex(consumer, pose, radius, radius, -behind, 1, 0, red, green, blue);
        vertex(consumer, pose, -radius, radius, -behind, 0, 0, red, green, blue);
        vertex(consumer, pose, -radius, radius, -behind, 0, 0, red, green, blue);
        vertex(consumer, pose, radius, radius, -behind, 1, 0, red, green, blue);
        vertex(consumer, pose, radius, -radius, -behind, 1, 1, red, green, blue);
        vertex(consumer, pose, -radius, -radius, -behind, 0, 1, red, green, blue);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               float red, float green, float blue) {
        consumer.addVertex(pose, x, y, z)
            .setColor(red, green, blue, 1)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, 0, 0, -1);
    }

    static AABB bounds(Vec3 nozzle, Direction back, float radius) {
        Vec3 tip = nozzle.add(Vec3.atLowerCornerOf(back.getNormal()).scale(radius * FULL_LENGTH * (1 + FLICKER)));
        return new AABB(nozzle, tip).inflate(radius * Math.max(HALF_WIDTH, HALO_RADIUS));
    }
}
