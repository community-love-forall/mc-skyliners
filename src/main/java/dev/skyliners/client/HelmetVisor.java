package dev.skyliners.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.client.HudLayout.Box;
import dev.skyliners.client.HudLayout.Point;
import dev.skyliners.item.PilotHelmetItem;
import dev.skyliners.item.SpaceHelmetItem;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

public final class HelmetVisor {
    private static final float PADDING = 2;
    private static final float CELL = 6;
    private static final float GLOW_OFFSET = 1.5F;
    private static final float GLOW = 0.18F;
    private static final float[][] GLOW_DIRECTIONS = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    private static final float OUTLINE_OFFSET = 1;
    private static final float[][] OUTLINE_DIRECTIONS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private static final Visor PILOT = new Visor(0x3A2A10, 0.06F, 0.55F, 1.35F, 0.32F, 0.16F, 0x12FFF4DC);
    private static final Visor SPACE = new Visor(0x6A4A14, 0.05F, 0.8F, 1.5F, 0.2F, 0.12F, 0x10FFF4DC);
    private static final int VIGNETTE_COLUMNS = 16;
    private static final int VIGNETTE_ROWS = 10;

    @Nullable
    private static TextureTarget picture;
    @Nullable
    private static Cut cut;
    private static float[] mesh = new float[0];
    private static final Coat OUTLINE_COAT = new Coat();
    private static final Coat GLOW_COAT = new Coat();
    private static final Coat FACE_COAT = new Coat();

    private HelmetVisor() {
    }

    private record Visor(int tint, float tintAlpha, float rimFrom, float rimTo, float rimAlpha, float glintDepth, int glint) {
    }

    @FunctionalInterface
    interface Painter {
        void paint();
    }

    record Part(Point at, Box reach, Painter painter) {
    }

    private record Cut(List<Box> areas, VisorCurve curve, float width, float height) {
    }

    static void draw(GuiGraphics graphics, VisorCurve curve, float opacity, float outline, List<Part> parts) {
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        if (window.getWidth() == 0 || window.getHeight() == 0) {
            return;
        }
        float guiScale = (float) window.getGuiScale();
        float unit = curve.unit();
        Box[] areas = new Box[parts.size()];

        graphics.flush();
        TextureTarget target = picture(window.getWidth(), window.getHeight());
        target.setClearColor(0, 0, 0, 0);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        PoseStack pose = graphics.pose();
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            Point at = new Point(Math.round(part.at().x() * guiScale) / guiScale, Math.round(part.at().y() * guiScale) / guiScale);
            areas[i] = part.reach().scaled(unit).at(at).grown(PADDING);
            pose.pushPose();
            pose.translate(at.x(), at.y(), 0);
            pose.scale(unit, unit, 1);
            part.painter().paint();
            graphics.flush();
            pose.popPose();
        }
        minecraft.getMainRenderTarget().bindWrite(true);

        Cut current = recut(new Cut(List.of(areas), curve, window.getWidth() / guiScale, window.getHeight() / guiScale));
        Matrix4f matrix = graphics.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        OUTLINE_COAT.colour(current, 0, outline);
        float outlineOffset = OUTLINE_OFFSET / guiScale;
        for (float[] direction : OUTLINE_DIRECTIONS) {
            OUTLINE_COAT.lay(matrix, direction[0] * outlineOffset, direction[1] * outlineOffset);
        }
        GLOW_COAT.colour(current, 1, opacity * GLOW);
        float glowOffset = GLOW_OFFSET / guiScale;
        for (float[] direction : GLOW_DIRECTIONS) {
            GLOW_COAT.lay(matrix, direction[0] * glowOffset, direction[1] * glowOffset);
        }
        FACE_COAT.colour(current, 1, opacity);
        FACE_COAT.lay(matrix, 0, 0);
        VertexBuffer.unbind();
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static Cut recut(Cut wanted) {
        if (!wanted.equals(cut)) {
            mesh = mesh(wanted.areas(), wanted.curve(), wanted.width(), wanted.height());
            cut = wanted;
        }
        return cut;
    }

    private static TextureTarget picture(int width, int height) {
        TextureTarget target = picture;
        if (target == null) {
            target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_LINEAR);
            picture = target;
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        }
        return target;
    }

    private static float[] mesh(List<Box> areas, VisorCurve curve, float width, float height) {
        int[] columns = new int[areas.size()];
        int[] rows = new int[areas.size()];
        int cells = 0;
        for (int i = 0; i < areas.size(); i++) {
            Box area = areas.get(i);
            columns[i] = Math.max(1, Mth.ceil((area.right() - area.left()) / CELL));
            rows[i] = Math.max(1, Mth.ceil((area.bottom() - area.top()) / CELL));
            cells += columns[i] * rows[i];
        }
        float[] mesh = new float[cells * 16];
        float[] point = new float[2];
        int at = 0;
        for (int i = 0; i < areas.size(); i++) {
            Box area = areas.get(i);
            float cellWidth = (area.right() - area.left()) / columns[i];
            float cellHeight = (area.bottom() - area.top()) / rows[i];
            for (int row = 0; row < rows[i]; row++) {
                float top = area.top() + row * cellHeight;
                for (int column = 0; column < columns[i]; column++) {
                    float left = area.left() + column * cellWidth;
                    at = corner(mesh, at, curve, area, left, top, width, height, point);
                    at = corner(mesh, at, curve, area, left, top + cellHeight, width, height, point);
                    at = corner(mesh, at, curve, area, left + cellWidth, top + cellHeight, width, height, point);
                    at = corner(mesh, at, curve, area, left + cellWidth, top, width, height, point);
                }
            }
        }
        return mesh;
    }

    private static int corner(float[] mesh, int at, VisorCurve curve, Box area, float x, float y, float width, float height, float[] point) {
        curve.bend(x, y, area, point);
        mesh[at] = point[0];
        mesh[at + 1] = point[1];
        mesh[at + 2] = x / width;
        mesh[at + 3] = 1 - y / height;
        return at + 4;
    }

    private static final class Coat {
        private static final Matrix4f MOVED = new Matrix4f();

        @Nullable
        private VertexBuffer buffer;
        @Nullable
        private Cut cut;
        private float light;
        private float opacity;

        void colour(Cut cut, float light, float opacity) {
            if (buffer != null && cut == this.cut && light == this.light && opacity == this.opacity) {
                return;
            }
            float shade = light * opacity;
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int at = 0; at < mesh.length; at += 4) {
                builder.addVertex(mesh[at], mesh[at + 1], 0).setUv(mesh[at + 2], mesh[at + 3]).setColor(shade, shade, shade, opacity);
            }
            if (buffer == null) {
                buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            }
            buffer.bind();
            buffer.upload(builder.buildOrThrow());
            this.cut = cut;
            this.light = light;
            this.opacity = opacity;
        }

        void lay(Matrix4f pose, float offsetX, float offsetY) {
            VertexBuffer ready = Objects.requireNonNull(buffer);
            ready.bind();
            MOVED.set(RenderSystem.getModelViewMatrix()).mul(pose).translate(offsetX, offsetY, 0);
            ready.drawWithShader(MOVED, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        }

        void close() {
            if (buffer != null) {
                buffer.close();
                buffer = null;
            }
            cut = null;
        }
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Visor visor = player == null ? null : worn(player);
        if (visor == null || !minecraft.options.getCameraType().isFirstPerson() || minecraft.getCameraEntity() != player
            || PassengerCameras.looking()) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        VertexConsumer shade = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        for (int row = 0; row < VIGNETTE_ROWS; row++) {
            for (int column = 0; column < VIGNETTE_COLUMNS; column++) {
                shade(shade, matrix, visor, column, row, width, height);
                shade(shade, matrix, visor, column, row + 1, width, height);
                shade(shade, matrix, visor, column + 1, row + 1, width, height);
                shade(shade, matrix, visor, column + 1, row, width, height);
            }
        }
        graphics.fillGradient(0, 0, width, Math.round(height * visor.glintDepth()), visor.glint(), visor.glint() & 0xFFFFFF);
        graphics.flush();
    }

    @Nullable
    private static Visor worn(LocalPlayer player) {
        if (PilotHelmetItem.worn(player)) {
            return PILOT;
        }
        return SpaceHelmetItem.worn(player) ? SPACE : null;
    }

    private static void shade(VertexConsumer shade, Matrix4f matrix, Visor visor, int column, int row, int width, int height) {
        float x = (float) column / VIGNETTE_COLUMNS;
        float y = (float) row / VIGNETTE_ROWS;
        float out = (float) Math.hypot(2 * x - 1, 2 * y - 1);
        float darkening = Mth.clamp((out - visor.rimFrom()) / (visor.rimTo() - visor.rimFrom()), 0, 1);
        float alpha = visor.tintAlpha() + visor.rimAlpha() * darkening * darkening * (3 - 2 * darkening);
        shade.addVertex(matrix, x * width, y * height, 0).setColor(Math.round(alpha * 255) << 24 | visor.tint());
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (picture != null) {
            picture.destroyBuffers();
            picture = null;
        }
        OUTLINE_COAT.close();
        GLOW_COAT.close();
        FACE_COAT.close();
        cut = null;
        mesh = new float[0];
    }
}
