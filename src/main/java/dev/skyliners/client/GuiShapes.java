package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

final class GuiShapes {
    private GuiShapes() {
    }

    static void quad(GuiGraphics graphics, Matrix4f matrix, float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy,
        int colour) {
        if (colour >>> 24 == 0) {
            return;
        }
        float turning = ax * by - bx * ay + bx * cy - cx * by + cx * dy - dx * cy + dx * ay - ax * dy;
        VertexConsumer shapes = graphics.bufferSource().getBuffer(RenderType.gui());
        if (turning > 0) {
            shapes.addVertex(matrix, dx, dy, 0).setColor(colour);
            shapes.addVertex(matrix, cx, cy, 0).setColor(colour);
            shapes.addVertex(matrix, bx, by, 0).setColor(colour);
            shapes.addVertex(matrix, ax, ay, 0).setColor(colour);
        } else {
            shapes.addVertex(matrix, ax, ay, 0).setColor(colour);
            shapes.addVertex(matrix, bx, by, 0).setColor(colour);
            shapes.addVertex(matrix, cx, cy, 0).setColor(colour);
            shapes.addVertex(matrix, dx, dy, 0).setColor(colour);
        }
    }

    static void triangle(GuiGraphics graphics, Matrix4f matrix, float ax, float ay, float bx, float by, float cx, float cy, int colour) {
        quad(graphics, matrix, ax, ay, bx, by, cx, cy, cx, cy, colour);
    }

    static void line(GuiGraphics graphics, Matrix4f matrix, float ax, float ay, float bx, float by, float width, int colour) {
        float length = (float) Math.hypot(bx - ax, by - ay);
        if (length < 1e-4F) {
            return;
        }
        float nx = -(by - ay) / length * width / 2;
        float ny = (bx - ax) / length * width / 2;
        quad(graphics, matrix, ax - nx, ay - ny, bx - nx, by - ny, bx + nx, by + ny, ax + nx, ay + ny, colour);
    }

    static void arc(GuiGraphics graphics, Matrix4f matrix, float x, float y, float radius, double from, double to, int pieces, float width,
        int colour) {
        for (int piece = 0; piece < pieces; piece++) {
            double a = from + (to - from) * piece / pieces;
            double b = from + (to - from) * (piece + 1) / pieces;
            line(graphics, matrix, x + radius * (float) Math.sin(a), y - radius * (float) Math.cos(a), x + radius * (float) Math.sin(b),
                y - radius * (float) Math.cos(b), width, colour);
        }
    }

    static void disc(GuiGraphics graphics, Matrix4f matrix, float x, float y, float radius, int pieces, int colour) {
        for (int piece = 0; piece < pieces; piece++) {
            double a = 2 * Math.PI * piece / pieces;
            double b = 2 * Math.PI * (piece + 1) / pieces;
            triangle(graphics, matrix, x, y, x + radius * (float) Math.sin(a), y - radius * (float) Math.cos(a), x + radius * (float) Math.sin(b),
                y - radius * (float) Math.cos(b), colour);
        }
    }
}
