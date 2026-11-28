package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.airport.Wind;
import dev.skyliners.block.WindSockBlock;
import dev.skyliners.block.WindSockBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

public class WindSockRenderer implements BlockEntityRenderer<WindSockBlockEntity> {
    private static final float WIND_SOCK_REACH = 3;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/block/wind_sock.png");
    private static final int PIECES = 10;
    private static final int SIDES = 8;
    private static final float LENGTH = 1.6F;
    private static final float MOUTH = 0.2F;
    private static final float TAIL = 0.09F;
    private static final float STANDOFF = 0.1F;
    private static final double LIMP_DROOP = 82;
    private static final double FIRST_DROOP = 0.3;
    private static final float LIMP_NARROWING = 0.45F;
    private static final double SWING_CALM = 3;
    private static final double SWING_STORM = 9;
    private static final double WAVE_CALM = 2.5;
    private static final double WAVE_STORM = 6;
    private static final double WAVE_LAG = 0.7;
    private static final double BOB = 1.3;

    @Override
    public void render(WindSockBlockEntity sock, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = sock.getLevel();
        if (level == null) {
            return;
        }
        if (!Sight.ahead(pose.last(), WIND_SOCK_REACH)) {
            return;
        }
        Wind wind = Wind.at(level, partialTick);
        double seconds = DrawingClock.ticks(partialTick) / 20.0;
        Vector3f[] spine = spine(wind, seconds);
        Vector3f[][] rings = new Vector3f[PIECES + 1][];
        for (int i = 0; i <= PIECES; i++) {
            rings[i] = ring(spine, i, wind.fill());
        }
        VertexConsumer cloth = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int i = 0; i < PIECES; i++) {
            piece(cloth, pose.last(), spine, rings, i, light, overlay);
        }
    }

    private static Vector3f[] spine(Wind wind, double seconds) {
        float fill = wind.fill();
        double toward = Math.toRadians(wind.toward());
        double droop = Math.toRadians(LIMP_DROOP) * (1 - fill);
        double swing = Math.toRadians(SWING_CALM + SWING_STORM * fill);
        double wave = seconds * (WAVE_CALM + WAVE_STORM * fill);
        Vector3f[] spine = new Vector3f[PIECES + 1];
        spine[0] = new Vector3f((float) (0.5 + Math.sin(toward) * STANDOFF), (float) WindSockBlock.HOOK, (float) (0.5 - Math.cos(toward) * STANDOFF));
        for (int i = 0; i < PIECES; i++) {
            double along = (i + 1.0) / PIECES;
            double yaw = toward + Math.sin(wave - i * WAVE_LAG) * swing * along;
            double pitch = droop * (FIRST_DROOP + (1 - FIRST_DROOP) * along) + Math.cos(BOB * wave - i * WAVE_LAG) * swing / 2 * along;
            Vector3f step = new Vector3f((float) (Math.sin(yaw) * Math.cos(pitch)), (float) -Math.sin(pitch), (float) (-Math.cos(yaw) * Math.cos(pitch)));
            spine[i + 1] = step.mul(LENGTH / PIECES).add(spine[i]);
        }
        return spine;
    }

    private static Vector3f[] ring(Vector3f[] spine, int i, float fill) {
        Vector3f along = new Vector3f(spine[Math.min(i + 1, PIECES)]).sub(spine[Math.max(i - 1, 0)]).normalize();
        Vector3f side = new Vector3f(along).cross(0, 1, 0);
        side = side.lengthSquared() < 1e-6F ? new Vector3f(1, 0, 0) : side.normalize();
        Vector3f up = new Vector3f(side).cross(along).normalize();
        float share = (float) i / PIECES;
        float radius = Mth.lerp(share, MOUTH, TAIL) * (1 - (1 - fill) * LIMP_NARROWING * share);
        Vector3f[] ring = new Vector3f[SIDES];
        for (int j = 0; j < SIDES; j++) {
            double angle = 2 * Math.PI * j / SIDES;
            ring[j] = new Vector3f(side).mul((float) Math.cos(angle) * radius).add(new Vector3f(up).mul((float) Math.sin(angle) * radius)).add(spine[i]);
        }
        return ring;
    }

    private static void piece(VertexConsumer cloth, PoseStack.Pose pose, Vector3f[] spine, Vector3f[][] rings, int i, int light, int overlay) {
        float u0 = (float) i / PIECES;
        float u1 = (float) (i + 1) / PIECES;
        for (int j = 0; j < SIDES; j++) {
            int next = (j + 1) % SIDES;
            float v0 = (float) j / SIDES;
            float v1 = (float) (j + 1) / SIDES;
            vertex(cloth, pose, rings[i][j], spine[i], u0, v0, light, overlay);
            vertex(cloth, pose, rings[i][next], spine[i], u0, v1, light, overlay);
            vertex(cloth, pose, rings[i + 1][next], spine[i + 1], u1, v1, light, overlay);
            vertex(cloth, pose, rings[i + 1][j], spine[i + 1], u1, v0, light, overlay);
        }
    }

    private static void vertex(VertexConsumer cloth, PoseStack.Pose pose, Vector3f at, Vector3f middle, float u, float v, int light, int overlay) {
        Vector3f normal = new Vector3f(at).sub(middle).normalize();
        cloth.addVertex(pose, at.x, at.y, at.z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }

    @Override
    public AABB getRenderBoundingBox(WindSockBlockEntity sock) {
        return new AABB(sock.getBlockPos()).inflate(LENGTH + MOUTH);
    }
}
