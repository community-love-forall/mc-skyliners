package dev.skyliners.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.SkylinersClientConfig;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public final class Aurora {
    private static final double FROM = 600;
    private static final double FULL = 700;
    private static final float SPAN = 120;
    private static final int COLUMNS = 60;
    private static final float TALL = 4.5F;
    private static final float SWELL = 1.0F;
    private static final float RIPPLE = 0.5F;
    private static final float SWELLS = 1.3F;
    private static final float RIPPLES = 2.7F;
    private static final float FOOT_OVER = 0.6F;
    private static final float FOOT_SWAY = 0.3F;
    private static final float FOOT_SWAYS = 1.9F;
    private static final float DIMMEST = 0.4F;
    private static final float FOLD_SHARE = 0.4F;
    private static final float RAY_SHARE = 0.2F;
    private static final float FOLDS = 3.5F;
    private static final float RAYS = 9;
    private static final int WAVE = 20 * 20;
    private static final float OPACITY = 0.35F;
    private static final float DISTANCE = 100;
    private static final float SKIRT = 0.5F;
    private static final int FOOT = 0x3DFF7A;
    private static final int LOW = 0x5CFFA8;
    private static final int HIGH = 0x9A5CFF;
    private static final float[] ROW_UP = {0, 0, 0.3F, 0.7F, 1};
    private static final float[] ROW_UNDER = {SKIRT, 0, 0, 0, 0};
    private static final int[] ROW_COLOURS = {FOOT, FOOT, LOW, HIGH, HIGH};
    private static final float[] ROW_OPACITY = {0, 1, 0.85F, 0.55F, 0};

    private static final float[] EAST = new float[COLUMNS + 1];
    private static final float[] SOUTH = new float[COLUMNS + 1];
    private static final float[] FOOT_UP = new float[COLUMNS + 1];
    private static final float[] TALLNESS = new float[COLUMNS + 1];
    private static final float[] LIGHT = new float[COLUMNS + 1];

    static {
        for (int column = 0; column <= COLUMNS; column++) {
            double bearing = Math.toRadians(((double) column / COLUMNS - 0.5) * SPAN);
            EAST[column] = (float) Math.sin(bearing);
            SOUTH[column] = (float) -Math.cos(bearing);
        }
    }

    private Aurora() {
    }

    static void draw(Matrix4f pose, float partialTick, double height, double dip, float day) {
        float light = (1 - day) * SpaceSky.ramp(height, FROM, FULL);
        if (light <= 0 || !SkylinersClientConfig.AURORA.get()) {
            return;
        }
        float wave = (float) (DrawingClock.ticks(partialTick) % WAVE / WAVE * Mth.TWO_PI);
        for (int column = 0; column <= COLUMNS; column++) {
            shape(column, wave, (float) dip);
        }
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, OPACITY * light);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int column = 0; column < COLUMNS; column++) {
            for (int row = 0; row + 1 < ROW_UP.length; row++) {
                vertex(builder, pose, column, row);
                vertex(builder, pose, column + 1, row);
                vertex(builder, pose, column + 1, row + 1);
                vertex(builder, pose, column, row + 1);
            }
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void shape(int column, float wave, float dip) {
        float along = (float) column / COLUMNS;
        float across = Mth.TWO_PI * along;
        FOOT_UP[column] = -dip + FOOT_OVER + FOOT_SWAY * Mth.sin(across * FOOT_SWAYS + wave);
        TALLNESS[column] = TALL + SWELL * Mth.sin(across * SWELLS + wave) + RIPPLE * Mth.sin(across * RIPPLES - 2 * wave);
        float folds = 0.5F + 0.5F * Mth.sin(across * FOLDS - wave);
        float rays = 0.5F + 0.5F * Mth.sin(across * RAYS + 2 * wave);
        LIGHT[column] = Mth.sin(Mth.PI * along) * (DIMMEST + FOLD_SHARE * folds + RAY_SHARE * rays);
    }

    private static void vertex(BufferBuilder builder, Matrix4f pose, int column, int row) {
        float up = (FOOT_UP[column] + ROW_UP[row] * TALLNESS[column] - ROW_UNDER[row]) * Mth.DEG_TO_RAD;
        float out = Mth.cos(up) * DISTANCE;
        int colour = FastColor.ARGB32.color(Math.round(ROW_OPACITY[row] * LIGHT[column] * 255), ROW_COLOURS[row]);
        builder.addVertex(pose, EAST[column] * out, Mth.sin(up) * DISTANCE, SOUTH[column] * out).setColor(colour);
    }
}
