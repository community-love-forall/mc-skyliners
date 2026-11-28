package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.block.WideScreenBlock;
import dev.skyliners.stickers.Sticker;
import dev.skyliners.stickers.StickerMapBlock;
import dev.skyliners.stickers.StickerMapBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class StickerMapRenderer implements BlockEntityRenderer<StickerMapBlockEntity> {
    private static final ResourceLocation BOARD = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/sticker_map/board.png");
    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/sticker_map/stickers.png");
    private static final int SHEET_CELLS = 6;
    private static final double SIDE_MARGIN = 0.1;
    private static final double END_MARGIN = 0.09;
    private static final double HALF = 0.12;
    private static final double EDGING_IN = 0.06;
    private static final float EDGING = 0.018F;
    private static final double POP_TICKS = 10;
    private static final double OVERSHOOT = 1.7;
    private static final double BURST_TICKS = 30;
    private static final int STARS = 8;
    private static final double STAR_FLIGHT = 0.14;
    private static final double STAR_SIZE = 0.025;
    private static final double STAR_TURN = 0.5;
    private static final double HALO_TICKS = 40;
    private static final double HALO = 0.05;
    private static final int HALO_COLOUR = 0xFFF6B0;
    private static final int HALO_ALPHA = 0x90;
    private static final int SHINE_ALPHA = 0xA0;
    private static final int OPAQUE = 0xFF;
    private static final double STAR_SHRINK = 0.6;
    private static final double STAR_WAIST = 0.28;
    private static final double SHINE_APART = 5;
    private static final double SHINE_TICKS = 12;
    private static final double ROW_APART = 20;
    private static final double RAINBOW_TICKS = 140;
    private static final double RAINBOW_CYCLE = 40;
    private static final int LEAST_LIGHT = 9;
    private static final float LAYER = 0.001F;
    private static final int VIEW_DISTANCE = 48;
    private static final float BOARD_REACH = 5;
    private static final double BEHIND_FACE = -0.5;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GOLD = 0xFFF2C440;
    private static final int RIBBON = 0xB0F2C440;
    private static final double RIBBON_IN = 0.06;
    private static final double RIBBON_HEIGHT = 0.7;
    private static final int[] STAR_COLOURS = {0xFFFFF6B0, 0xFFFFFFFF, 0xFF9CF0FF, 0xFFFFB0E0};

    @Override
    public boolean shouldRender(StickerMapBlockEntity board, Vec3 camera) {
        Direction facing = board.getBlockState().getValue(WideScreenBlock.FACING);
        return Sight.facing(board.getBlockPos(), facing, BEHIND_FACE, camera, getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public boolean shouldRenderOffScreen(StickerMapBlockEntity board) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(StickerMapBlockEntity board) {
        return new AABB(board.getBlockPos()).inflate(StickerMapBlock.BOARD_COLUMNS);
    }

    @Override
    public void render(StickerMapBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!Sight.ahead(pose.last(), BOARD_REACH)) {
            return;
        }
        pose.pushPose();
        WideScreenFace.onto(pose, board.getBlockState());
        Matrix4f matrix = pose.last().pose();
        double width = WideScreenFace.width(board.getBlockState());
        double height = WideScreenFace.height(board.getBlockState());
        double now = DrawingClock.gameTime(partialTick);
        int lit = LightTexture.pack(Math.max(LightTexture.block(light), LEAST_LIGHT), LightTexture.sky(light));
        quad(buffers.getBuffer(RenderType.text(BOARD)), matrix, 0, 0, width, height, 0, 0, 1, 1, 0, WHITE, lit);
        VertexConsumer stickers = buffers.getBuffer(RenderType.text(SHEET));
        for (Sticker sticker : Sticker.values()) {
            sticker(stickers, matrix, board, sticker, now, lit);
        }
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        Moments moments = Moments.of(board);
        for (int row = 0; row < Sticker.ROWS; row++) {
            ribbon(shapes, matrix, width, height, row, moments.rowFull()[row] <= now);
        }
        edging(shapes, matrix, width, height, moments.boardFull(), now);
        for (Sticker sticker : Sticker.values()) {
            celebrate(shapes, matrix, board, sticker, moments, now);
        }
        pose.popPose();
    }

    private static double middleX(double width, Sticker sticker) {
        return SIDE_MARGIN + (sticker.column() + 0.5) * (width - 2 * SIDE_MARGIN) / Sticker.ROW;
    }

    private static double middleY(double height, int row) {
        return height - END_MARGIN - (row + 0.5) * (height - 2 * END_MARGIN) / Sticker.ROWS;
    }

    private static void sticker(VertexConsumer stickers, Matrix4f matrix, StickerMapBlockEntity board, Sticker sticker, double now, int light) {
        double age = now - board.upSince(sticker);
        double x = middleX(WideScreenFace.width(board.getBlockState()), sticker);
        double y = middleY(WideScreenFace.height(board.getBlockState()), sticker.row());
        boolean showing = age >= 0;
        double half = showing ? HALF * pop(age) : HALF;
        int sheetRow = sticker.row() + (showing ? 0 : Sticker.ROWS);
        double u0 = (double) sticker.column() / SHEET_CELLS;
        double v0 = (double) sheetRow / SHEET_CELLS;
        double cell = 1.0 / SHEET_CELLS;
        quad(stickers, matrix, x - half, y - half, x + half, y + half, u0, v0, u0 + cell, v0 + cell, 2 * LAYER, WHITE,
            showing ? LightTexture.FULL_BRIGHT : light);
    }

    private static double pop(double age) {
        if (age >= POP_TICKS) {
            return 1;
        }
        double t = age / POP_TICKS - 1;
        return 1 + (OVERSHOOT + 1) * t * t * t + OVERSHOOT * t * t;
    }

    private record Moments(double[] rowFull, double boardFull) {
        static Moments of(StickerMapBlockEntity board) {
            double[] rows = new double[Sticker.ROWS];
            double whole = 0;
            for (Sticker sticker : Sticker.values()) {
                double since = board.upSince(sticker);
                rows[sticker.row()] = Math.max(rows[sticker.row()], since);
                whole = Math.max(whole, since);
            }
            for (int row = 0; row < rows.length; row++) {
                rows[row] = rows[row] == StickerMapBlockEntity.NOT_UP ? Double.MAX_VALUE : rows[row];
            }
            return new Moments(rows, whole == StickerMapBlockEntity.NOT_UP ? Double.MAX_VALUE : whole);
        }
    }

    private static void ribbon(VertexConsumer shapes, Matrix4f matrix, double width, double height, int row, boolean full) {
        if (!full) {
            return;
        }
        double y = middleY(height, row);
        double half = HALF * RIBBON_HEIGHT;
        ScreenDrawing.rect(shapes, matrix, RIBBON_IN, y - half, width - RIBBON_IN, y + half, LAYER, RIBBON);
    }

    private static void edging(VertexConsumer shapes, Matrix4f matrix, double width, double height, double full, double now) {
        double age = now - full;
        if (age < 0) {
            return;
        }
        int colour = age < RAINBOW_TICKS ? 0xFF000000 | Mth.hsvToRgb((float) (age / RAINBOW_CYCLE % 1), 0.7F, 1) : GOLD;
        double x0 = EDGING_IN;
        double y0 = EDGING_IN;
        double x1 = width - EDGING_IN;
        double y1 = height - EDGING_IN;
        float z = 3 * LAYER;
        ScreenDrawing.line(shapes, matrix, x0, y0, x1, y0, z, EDGING, colour);
        ScreenDrawing.line(shapes, matrix, x1, y0, x1, y1, z, EDGING, colour);
        ScreenDrawing.line(shapes, matrix, x1, y1, x0, y1, z, EDGING, colour);
        ScreenDrawing.line(shapes, matrix, x0, y1, x0, y0, z, EDGING, colour);
    }

    private static void celebrate(VertexConsumer shapes, Matrix4f matrix, StickerMapBlockEntity board, Sticker sticker, Moments moments, double now) {
        double x = middleX(WideScreenFace.width(board.getBlockState()), sticker);
        double y = middleY(WideScreenFace.height(board.getBlockState()), sticker.row());
        double age = now - board.upSince(sticker);
        if (age >= 0 && age < HALO_TICKS) {
            int alpha = (int) (HALO_ALPHA * (1 - age / HALO_TICKS));
            double reach = HALF + HALO * Math.min(1, age / POP_TICKS);
            ScreenDrawing.rect(shapes, matrix, x - reach, y - reach, x + reach, y + reach, LAYER, alpha << 24 | HALO_COLOUR);
        }
        burst(shapes, matrix, x, y, age);
        double rowAge = now - moments.rowFull()[sticker.row()] - sticker.column() * SHINE_APART;
        double boardAge = now - moments.boardFull() - sticker.row() * ROW_APART - sticker.column() * SHINE_APART;
        shine(shapes, matrix, x, y, rowAge);
        burst(shapes, matrix, x, y, rowAge);
        shine(shapes, matrix, x, y, boardAge);
        burst(shapes, matrix, x, y, boardAge);
    }

    private static void shine(VertexConsumer shapes, Matrix4f matrix, double x, double y, double age) {
        if (age < 0 || age >= SHINE_TICKS) {
            return;
        }
        int alpha = (int) (SHINE_ALPHA * Math.sin(Math.PI * age / SHINE_TICKS));
        ScreenDrawing.rect(shapes, matrix, x - HALF, y - HALF, x + HALF, y + HALF, 4 * LAYER, alpha << 24 | 0xFFFFFF);
    }

    private static void burst(VertexConsumer shapes, Matrix4f matrix, double x, double y, double age) {
        if (age < 0 || age >= BURST_TICKS) {
            return;
        }
        double along = age / BURST_TICKS;
        double out = HALF + STAR_FLIGHT * Math.sqrt(along);
        double size = STAR_SIZE * (1 - along * STAR_SHRINK);
        int alpha = (int) (OPAQUE * (1 - along * along));
        for (int star = 0; star < STARS; star++) {
            double angle = 2 * Math.PI * star / STARS + along * STAR_TURN;
            int colour = alpha << 24 | (STAR_COLOURS[star % STAR_COLOURS.length] & 0xFFFFFF);
            star(shapes, matrix, x + Math.cos(angle) * out, y + Math.sin(angle) * out, size, along * 2 * Math.PI * STAR_TURN, colour);
        }
    }

    private static void star(VertexConsumer shapes, Matrix4f matrix, double x, double y, double size, double turn, int colour) {
        float z = 5 * LAYER;
        double thin = size * STAR_WAIST;
        for (int arm = 0; arm < 2; arm++) {
            double a = turn + arm * Math.PI / 2;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            ScreenDrawing.vertex(shapes, matrix, x + cos * size, y + sin * size, z, colour);
            ScreenDrawing.vertex(shapes, matrix, x - sin * thin, y + cos * thin, z, colour);
            ScreenDrawing.vertex(shapes, matrix, x - cos * size, y - sin * size, z, colour);
            ScreenDrawing.vertex(shapes, matrix, x + sin * thin, y - cos * thin, z, colour);
        }
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, double x0, double y0, double x1, double y1, double u0, double v0, double u1,
                             double v1, float z, int tint, int light) {
        consumer.addVertex(matrix, (float) x0, (float) y0, z).setColor(tint).setUv((float) u0, (float) v1).setLight(light);
        consumer.addVertex(matrix, (float) x1, (float) y0, z).setColor(tint).setUv((float) u1, (float) v1).setLight(light);
        consumer.addVertex(matrix, (float) x1, (float) y1, z).setColor(tint).setUv((float) u1, (float) v0).setLight(light);
        consumer.addVertex(matrix, (float) x0, (float) y1, z).setColor(tint).setUv((float) u0, (float) v0).setLight(light);
    }
}
