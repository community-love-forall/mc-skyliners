package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.Skyliners;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

final class ScreenDrawing {
    enum Align {
        LEFT, CENTRE, RIGHT
    }

    private ScreenDrawing() {
    }

    private static final RenderType LAYERED = RenderType.create(Skyliners.MOD_ID + "_screen_layers", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, false, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(RenderStateShard.NO_TEXTURE)
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false));

    static VertexConsumer shapes(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.textBackground());
    }

    static VertexConsumer layers(MultiBufferSource buffers) {
        return buffers.getBuffer(LAYERED);
    }

    static void vertex(VertexConsumer shapes, Matrix4f matrix, double x, double y, float z, int colour) {
        shapes.addVertex(matrix, (float) x, (float) y, z).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
    }

    static void rect(VertexConsumer shapes, Matrix4f matrix, double x0, double y0, double x1, double y1, float z, int colour) {
        vertex(shapes, matrix, x0, y0, z, colour);
        vertex(shapes, matrix, x1, y0, z, colour);
        vertex(shapes, matrix, x1, y1, z, colour);
        vertex(shapes, matrix, x0, y1, z, colour);
    }

    static void picture(MultiBufferSource buffers, Matrix4f matrix, ResourceLocation texture, double x, double y, double half, float z, int tint) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.text(texture));
        consumer.addVertex(matrix, (float) (x - half), (float) (y - half), z).setColor(tint).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, (float) (x + half), (float) (y - half), z).setColor(tint).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, (float) (x + half), (float) (y + half), z).setColor(tint).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, (float) (x - half), (float) (y + half), z).setColor(tint).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
    }

    static void disc(VertexConsumer shapes, Matrix4f matrix, double x, double y, double radius, int pieces, float z, int colour) {
        for (int i = 0; i < pieces; i++) {
            double a = 2 * Math.PI * i / pieces;
            double b = 2 * Math.PI * (i + 1) / pieces;
            vertex(shapes, matrix, x, y, z, colour);
            vertex(shapes, matrix, x + Math.sin(b) * radius, y + Math.cos(b) * radius, z, colour);
            vertex(shapes, matrix, x + Math.sin(a) * radius, y + Math.cos(a) * radius, z, colour);
            vertex(shapes, matrix, x, y, z, colour);
        }
    }

    static void line(VertexConsumer shapes, Matrix4f matrix, double x0, double y0, double x1, double y1, float z, float width, int colour) {
        double length = Math.max(1e-6, Math.hypot(x1 - x0, y1 - y0));
        double nx = -(y1 - y0) / length * width / 2;
        double ny = (x1 - x0) / length * width / 2;
        vertex(shapes, matrix, x0 + nx, y0 + ny, z, colour);
        vertex(shapes, matrix, x0 - nx, y0 - ny, z, colour);
        vertex(shapes, matrix, x1 - nx, y1 - ny, z, colour);
        vertex(shapes, matrix, x1 + nx, y1 + ny, z, colour);
    }

    static void text(Font font, PoseStack pose, MultiBufferSource buffers, Component text, double x, double y, float z, float size, int colour, Align align) {
        Label.of(font, text, x, y, size, colour, align).draw(font, pose, buffers, z);
    }

    record Label(FormattedCharSequence text, float left, double x, double y, float size, int colour) {
        static Label of(Font font, Component text, double x, double y, float size, int colour, Align align) {
            FormattedCharSequence laid = text.getVisualOrderText();
            float left = switch (align) {
                case LEFT -> 0;
                case CENTRE -> -font.width(laid) / 2F;
                case RIGHT -> -font.width(laid);
            };
            return new Label(laid, left, x, y, size, colour);
        }

        void draw(Font font, PoseStack pose, MultiBufferSource buffers, float z) {
            draw(font, pose, buffers, z, colour >>> 24);
        }

        void draw(Font font, PoseStack pose, MultiBufferSource buffers, float z, int alpha) {
            pose.pushPose();
            pose.translate(x, y, z);
            pose.scale(size, -size, size);
            font.drawInBatch(text, left, -font.lineHeight / 2F, alpha << 24 | colour & 0xFFFFFF, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }
}
