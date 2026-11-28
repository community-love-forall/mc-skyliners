package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.block.InstrumentPanelBlock;
import dev.skyliners.block.TouchPanel;
import dev.skyliners.block.TouchPanelBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;

public final class TouchPanelArt {
    private static final double LOOKED_LIGHTER = 0.25;
    private static final double LOOKED_GROW = 0.008;
    private static final double BORDER_WIDTH = 0.05;
    private static final double BORDER_LINE = 0.02;
    private static final float BORDER_LIFT = 0.012F;
    private static final float BORDER_ON_CELL = 0.0015F;
    private static final int BORDER_DARK = 0xFF0B0D10;
    private static final double DIMMED = 0.4;
    private static final float LAYER = 0.001F;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int BLACK = 0xFF000000;

    public record Look(boolean looked, boolean selected, boolean lit) {
        public static Look of(int tile, int looked, int selected, boolean lit) {
            return new Look(tile == looked, tile == selected, lit);
        }
    }

    private TouchPanelArt() {
    }

    public static void tile(VertexConsumer shapes, Matrix4f matrix, TouchPanel.Tile tile, int colour, Look look, float z) {
        TouchPanel.Tile cell = look.looked() ? tile.inset(-LOOKED_GROW) : tile;
        ScreenDrawing.rect(shapes, matrix, cell.left(), cell.bottom(), cell.right(), cell.top(), z + LAYER, colour(colour, look));
        if (look.selected()) {
            border(shapes, matrix, cell, z);
        }
    }

    private static void border(VertexConsumer shapes, Matrix4f matrix, TouchPanel.Tile cell, float z) {
        for (TouchPanel.Tile side : borderSides(cell)) {
            ScreenDrawing.rect(shapes, matrix, side.left(), side.bottom(), side.right(), side.top(), z + BORDER_ON_CELL, WHITE);
            ScreenDrawing.rect(shapes, matrix, side.left(), side.bottom(), side.right(), side.top(), z + BORDER_LIFT + LAYER, WHITE);
        }
        for (TouchPanel.Tile side : borderLine(cell)) {
            ScreenDrawing.rect(shapes, matrix, side.left(), side.bottom(), side.right(), side.top(), z + BORDER_LIFT, BORDER_DARK);
        }
    }

    private static TouchPanel.Tile[] borderSides(TouchPanel.Tile cell) {
        return sides(cell, BORDER_WIDTH * cell.side());
    }

    private static TouchPanel.Tile[] borderLine(TouchPanel.Tile cell) {
        return sides(cell.inset(BORDER_WIDTH * cell.side()), BORDER_LINE * cell.side());
    }

    private static TouchPanel.Tile[] sides(TouchPanel.Tile area, double width) {
        TouchPanel.Tile hole = area.inset(width);
        return new TouchPanel.Tile[]{
            new TouchPanel.Tile(area.left(), area.bottom(), area.right(), hole.bottom()),
            new TouchPanel.Tile(area.left(), hole.top(), area.right(), area.top()),
            new TouchPanel.Tile(area.left(), hole.bottom(), hole.left(), hole.top()),
            new TouchPanel.Tile(hole.right(), hole.bottom(), area.right(), hole.top())};
    }

    public static int colour(int colour, Look look) {
        if (look.looked()) {
            return mix(colour, WHITE, LOOKED_LIGHTER);
        }
        return look.lit() ? colour : mix(0xFF000000, colour, DIMMED);
    }

    public static int lookedAt(BlockEntity panel) {
        Level level = panel.getLevel();
        Minecraft minecraft = Minecraft.getInstance();
        if (level == null || minecraft.player == null || !(minecraft.hitResult instanceof BlockHitResult hit)
            || hit.getType() != HitResult.Type.BLOCK) {
            return -1;
        }
        BlockPos at = hit.getBlockPos();
        BlockState state = level.getBlockState(at);
        if (!(state.getBlock() instanceof TouchPanelBlock touchPanel) || !touchPanel.panelOrigin(state, at).equals(panel.getBlockPos())) {
            return -1;
        }
        return touchPanel.tileAt(level, state, at, hit, SableClient.turnToPlot(at, minecraft.player.getLookAngle()));
    }

    public static void hideOutline(RenderHighlightEvent.Block event) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Block block = level.getBlockState(event.getTarget().getBlockPos()).getBlock();
        if (block instanceof TouchPanelBlock || block instanceof InstrumentPanelBlock) {
            event.setCanceled(true);
        }
    }

    public static void painted(MultiBufferSource buffers, PoseStack.Pose pose, TouchPanel.Tile tile, Look look, float z) {
        if (!look.looked() && !look.selected() && look.lit()) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityTranslucent(FlatQuads.WHITE));
        TouchPanel.Tile cell = look.looked() ? tile.inset(-LOOKED_GROW) : tile;
        if (look.looked()) {
            paintedQuad(consumer, pose, cell, z + LAYER, wash(WHITE, LOOKED_LIGHTER));
        } else if (!look.lit()) {
            paintedQuad(consumer, pose, cell, z + LAYER, wash(BLACK, 1 - DIMMED));
        }
        if (look.selected()) {
            paintedBorder(consumer, pose, cell, z);
        }
    }

    private static void paintedBorder(VertexConsumer consumer, PoseStack.Pose pose, TouchPanel.Tile cell, float z) {
        for (TouchPanel.Tile side : borderSides(cell)) {
            paintedQuad(consumer, pose, side, z + 3 * LAYER, WHITE);
        }
        for (TouchPanel.Tile side : borderLine(cell)) {
            paintedQuad(consumer, pose, side, z + 2 * LAYER, BORDER_DARK);
        }
    }

    private static void paintedQuad(VertexConsumer consumer, PoseStack.Pose pose, TouchPanel.Tile area, float z, int colour) {
        float x0 = (float) area.left();
        float y0 = (float) area.bottom();
        float x1 = (float) area.right();
        float y1 = (float) area.top();
        FlatQuads.quad(consumer, pose, LightTexture.FULL_BRIGHT, colour, 0, 1, 0, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z);
    }

    private static int wash(int colour, double share) {
        return (int) Math.round(share * 0xFF) << 24 | colour & 0xFFFFFF;
    }

    private static int mix(int from, int to, double share) {
        int colour = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            colour |= (int) Math.round(a + (b - a) * share) << shift;
        }
        return colour;
    }
}
