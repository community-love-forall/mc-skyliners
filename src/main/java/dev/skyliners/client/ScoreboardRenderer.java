package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.block.HoopBlock;
import dev.skyliners.block.ScoreboardBlock;
import dev.skyliners.block.ScoreboardBlockEntity;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

public class ScoreboardRenderer implements BlockEntityRenderer<ScoreboardBlockEntity> {
    private static final float SURFACE = 1.002F;
    private static final float NAME = 1 / 96F;
    private static final float DIGITS = 1 / 40F;
    private static final float COUNTDOWN = 1 / 14F;
    private static final int NAME_COLOUR = 0xFFE8ECF0;
    private static final int DIGIT_COLOUR = 0xFFFFB020;
    private static final int LAST_SECONDS = 3;
    private static final int LAST_COLOUR = 0xFFFF4030;
    private static final int GO_COLOUR = 0xFF40E060;

    @Override
    public void render(ScoreboardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!Sight.ahead(pose.last())) {
            return;
        }
        Direction facing = board.getBlockState().getValue(ScoreboardBlock.FACING);
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, -0.5, SURFACE - 0.5);
        OptionalInt countdown = board.countdown();
        if (countdown.isPresent()) {
            int number = countdown.getAsInt();
            int colour = number == 0 ? GO_COLOUR : number <= LAST_SECONDS ? LAST_COLOUR : DIGIT_COLOUR;
            text(font, pose, buffers, Component.literal(String.valueOf(number)), 0.5, 0.5, COUNTDOWN, colour);
        } else {
            text(font, pose, buffers, HoopBlock.Team.HOME.label(), 0.27, 0.8, NAME, NAME_COLOUR);
            text(font, pose, buffers, HoopBlock.Team.GUEST.label(), 0.73, 0.8, NAME, NAME_COLOUR);
            text(font, pose, buffers, Component.literal(String.valueOf(board.home())), 0.27, 0.42, DIGITS, DIGIT_COLOUR);
            text(font, pose, buffers, Component.literal(":"), 0.5, 0.42, DIGITS, DIGIT_COLOUR);
            text(font, pose, buffers, Component.literal(String.valueOf(board.guest())), 0.73, 0.42, DIGITS, DIGIT_COLOUR);
        }
        pose.popPose();
    }

    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, Component text, double x, double y, float size, int colour) {
        ScreenDrawing.text(font, pose, buffers, text, x, y, 0, size, colour, ScreenDrawing.Align.CENTRE);
    }
}
