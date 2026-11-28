package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class Sight {
    private static final float NEAR_ITS_BLOCK = 3;

    private Sight() {
    }

    static boolean facing(BlockPos pos, Direction facing, double face, Vec3 camera, double reach) {
        double dx = camera.x - (pos.getX() + 0.5);
        double dy = camera.y - (pos.getY() + 0.5);
        double dz = camera.z - (pos.getZ() + 0.5);
        return dx * facing.getStepX() + dy * facing.getStepY() + dz * facing.getStepZ() > face && dx * dx + dy * dy + dz * dz < reach * reach;
    }

    static boolean ahead(PoseStack.Pose pose, float x, float y, float z, float radius) {
        Vector3f inView = pose.pose().transformPosition(x, y, z, new Vector3f());
        RenderSystem.getModelViewMatrix().transformPosition(inView);
        return inView.z < radius;
    }

    static boolean ahead(PoseStack.Pose pose, float radius) {
        return ahead(pose, 0.5F, 0.5F, 0.5F, radius);
    }

    static boolean ahead(PoseStack.Pose pose) {
        return ahead(pose, NEAR_ITS_BLOCK);
    }

    static Vector3f eye(PoseStack.Pose pose) {
        return pose.pose().invertAffine(new Matrix4f()).getTranslation(new Vector3f());
    }

    static float pixels(PoseStack.Pose pose, float height) {
        float zoom = Math.abs(RenderSystem.getProjectionMatrix().m11());
        return height / eye(pose).length() * zoom * Minecraft.getInstance().getWindow().getHeight() / 2;
    }
}
