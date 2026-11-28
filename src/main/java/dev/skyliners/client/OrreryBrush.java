package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Vector3f;

record OrreryBrush(VertexConsumer consumer, PoseStack.Pose pose) {
    private static final float[][] FACING_CORNERS = {{1, -1, 0, 1}, {-1, -1, 1, 1}, {-1, 1, 1, 0}, {1, 1, 0, 0}};

    void vertex(float x, float y, float z, float u, float v, float r, float g, float b) {
        consumer.addVertex(pose, x, y, z)
            .setColor(r, g, b, 1)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, 0, 1, 0);
    }

    void facingCamera(Facing facing, float x, float y, float z, float half, Patch patch, float r, float g, float b) {
        Vector3f left = facing.left();
        Vector3f up = facing.up();
        for (float[] corner : FACING_CORNERS) {
            vertex(x + (left.x * corner[0] + up.x * corner[1]) * half, y + (left.y * corner[0] + up.y * corner[1]) * half,
                z + (left.z * corner[0] + up.z * corner[1]) * half, patch.u(corner[2]), patch.v(corner[3]), r, g, b);
        }
    }

    record Facing(Vector3f left, Vector3f up) {
        static Facing of(PoseStack.Pose pose) {
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            Matrix3f back = new Matrix3f(pose.normal()).transpose();
            return new Facing(back.transform(camera.getLeftVector(), new Vector3f()), back.transform(camera.getUpVector(), new Vector3f()));
        }

        Facing turned(float angle) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            Vector3f turnedLeft = new Vector3f(left).mul(cos).add(new Vector3f(up).mul(sin));
            Vector3f turnedUp = new Vector3f(up).mul(cos).sub(new Vector3f(left).mul(sin));
            return new Facing(turnedLeft, turnedUp);
        }
    }

    record Patch(float u0, float v0, float u1, float v1) {
        static Patch of(int x, int y, int width, int height, int sheetWidth, int sheetHeight) {
            return new Patch((x + 0.5F) / sheetWidth, (y + 0.5F) / sheetHeight, (x + width - 0.5F) / sheetWidth, (y + height - 0.5F) / sheetHeight);
        }

        float u(float across) {
            return u0 + (u1 - u0) * across;
        }

        float v(float down) {
            return v0 + (v1 - v0) * down;
        }
    }
}
