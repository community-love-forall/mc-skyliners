package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.EdgeOfSpace;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class HeightGauge {
    private static final int BANDS = 24;
    private static final double PLANET = 0.06;
    private static final double LAND = 0.35;
    private static final int DASHES = 5;
    private static final double LINE = 0.006;
    private static final double ROCKET = 0.32;
    private static final double STAR = 0.16;
    private static final int STARS = 9;
    private static final double STAR_DOT = 0.035;
    private static final int TWINKLE = 8;
    private static final double FLAME_FROM = 0.7;
    private static final double FLAME_LONG = 1.8;
    private static final double FLAME_WIDE = 0.4;
    private static final double FLAME_CORE = 0.5;
    private static final double FLICKER = 0.15;
    private static final int FLICKER_TICKS = 6;
    private static final int FLAME_ORANGE = 0xFFFF8A1A;
    private static final int FLAME_YELLOW = 0xFFFFE070;
    private static final float LAYER = 0.001F;
    private static final int SEA = 0xFF2E6B99;
    private static final int LAND_GREEN = 0xFF4C9A55;
    private static final int WHITE = 0xFFF2F6FB;
    private static final ResourceLocation ROCKET_ICON = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/lift/rocket.png");
    private static final ResourceLocation STAR_ICON = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/lift/star.png");

    record Column(double left, double bottom, double right, double top) {
        double width() {
            return right - left;
        }

        double height() {
            return top - bottom;
        }

        double at(double worldY, double sea, double ceiling) {
            double planet = height() * PLANET;
            return bottom + planet + (height() - planet) * Mth.clamp((worldY - sea) / (ceiling - sea), 0, 1);
        }
    }

    private HeightGauge() {
    }

    static void draw(Matrix4f matrix, VertexConsumer shapes, MultiBufferSource buffers, Column column, Level level, double height, boolean boosting) {
        double sea = level.getSeaLevel();
        double ceiling = Math.max(sea + 1, SkylinersConfig.ROCKET_CEILING.get());
        sky(matrix, shapes, column, sea, ceiling);
        double edge = column.at(EdgeOfSpace.HEIGHT, sea, ceiling);
        double dash = column.width() / (2 * DASHES - 1);
        for (int k = 0; k < DASHES; k++) {
            double from = column.left() + 2 * k * dash;
            ScreenDrawing.rect(shapes, matrix, from, edge - LINE * column.height(), from + dash, edge + LINE * column.height(), 3 * LAYER, WHITE);
        }
        if (height >= EdgeOfSpace.HEIGHT) {
            stars(matrix, shapes, column, edge, level.getGameTime());
        }
        double half = column.width() * ROCKET;
        double rocketY = Mth.clamp(column.at(height, sea, ceiling), column.bottom() + column.height() * PLANET + half, column.top() - half);
        double middle = (column.left() + column.right()) / 2;
        if (boosting) {
            flame(matrix, shapes, middle, rocketY - half * FLAME_FROM, half, level.getGameTime());
        }
        ScreenDrawing.picture(buffers, matrix, STAR_ICON, column.right() - column.width() * STAR, edge + column.width() * STAR, column.width() * STAR,
            4 * LAYER, WHITE);
        ScreenDrawing.picture(buffers, matrix, ROCKET_ICON, middle, rocketY, half, 5 * LAYER, WHITE);
    }

    private static void flame(Matrix4f matrix, VertexConsumer shapes, double middle, double top, double half, long now) {
        double length = half * FLAME_LONG * (1 + FLICKER * Math.sin(Mth.TWO_PI * now / FLICKER_TICKS));
        double wide = half * FLAME_WIDE;
        ScreenDrawing.rect(shapes, matrix, middle - wide, top - length, middle + wide, top, 3 * LAYER, FLAME_ORANGE);
        ScreenDrawing.rect(shapes, matrix, middle - wide * FLAME_CORE, top - length * FLAME_CORE, middle + wide * FLAME_CORE, top, 4 * LAYER, FLAME_YELLOW);
    }

    private static void sky(Matrix4f matrix, VertexConsumer shapes, Column column, double sea, double ceiling) {
        double planet = column.bottom() + column.height() * PLANET;
        double band = (column.top() - planet) / BANDS;
        for (int k = 0; k < BANDS; k++) {
            double worldY = sea + (ceiling - sea) * (k + 0.5) / BANDS;
            int colour = 0xFF000000 | rgb(SpaceSky.skyAt(worldY));
            ScreenDrawing.rect(shapes, matrix, column.left(), planet + k * band, column.right(), planet + (k + 1) * band, LAYER, colour);
        }
        double land = column.bottom() + (planet - column.bottom()) * (1 - LAND);
        ScreenDrawing.rect(shapes, matrix, column.left(), column.bottom(), column.right(), land, LAYER, SEA);
        ScreenDrawing.rect(shapes, matrix, column.left(), land, column.right(), planet, LAYER, LAND_GREEN);
    }

    private static void stars(Matrix4f matrix, VertexConsumer shapes, Column column, double edge, long now) {
        double dot = column.width() * STAR_DOT;
        for (int k = 0; k < STARS; k++) {
            double across = column.left() + column.width() * ((k * 0.618034) % 1);
            double up = edge + (column.top() - edge) * ((k * 0.41421 + 0.2) % 1);
            boolean lit = (now / TWINKLE + k) % 3 != 0;
            ScreenDrawing.rect(shapes, matrix, across - dot, up - dot, across + dot, up + dot, 2 * LAYER, lit ? WHITE : 0xFF8090A0);
        }
    }

    private static int rgb(Vec3 colour) {
        return (int) (colour.x * 255) << 16 | (int) (colour.y * 255) << 8 | (int) (colour.z * 255);
    }
}
