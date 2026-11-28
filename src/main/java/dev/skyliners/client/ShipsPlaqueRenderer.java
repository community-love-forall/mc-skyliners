package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.block.ShipsPlaqueBlock;
import dev.skyliners.block.ShipsPlaqueBlockEntity;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

public class ShipsPlaqueRenderer implements BlockEntityRenderer<ShipsPlaqueBlockEntity> {
    private static final float LIFT = 0.002F;
    private static final float LEFT = -6;
    private static final float RIGHT = 6;
    private static final float CREST_HEIGHT = 7;
    private static final float GAP = 1;
    private static final float LETTERS = 2.5F;
    private static final int ENGRAVED = 0xFF3B2A12;

    @Override
    public void render(ShipsPlaqueBlockEntity plaque, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!plaque.christened()) {
            return;
        }
        if (!Sight.ahead(pose.last())) {
            return;
        }
        Direction facing = plaque.getBlockState().getValue(ShipsPlaqueBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0, 0, ShipsPlaqueBlock.THICKNESS / 16F - 0.5F + LIFT);
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        float textLeft = LEFT + GAP;
        if (plaque.hasCrest()) {
            float crestRight = LEFT + GAP + CREST_HEIGHT / 2;
            BannerQuads.flat(pose.last(), buffers, plaque.crestBase(), plaque.crestPatterns(), LEFT + GAP, CREST_HEIGHT / 2, crestRight, -CREST_HEIGHT / 2, light);
            textLeft = crestRight + GAP;
        }
        engrave(plaque, pose, buffers, textLeft, light);
        pose.popPose();
    }

    private static void engrave(ShipsPlaqueBlockEntity plaque, PoseStack pose, MultiBufferSource buffers, float left, int light) {
        Font font = Minecraft.getInstance().font;
        String text = plaque.name().isEmpty() ? Component.translatable("block.skyliners.ships_plaque.christened_by", plaque.by()).getString()
            : plaque.name();
        float room = RIGHT - GAP - left;
        List<String> lines = List.of(text);
        float scale = scale(font, lines, room);
        int space = text.lastIndexOf(' ', text.length() / 2);
        int after = text.indexOf(' ', text.length() / 2);
        int split = after < 0 || space >= 0 && text.length() / 2 - space <= after - text.length() / 2 ? space : after;
        List<String> broken = split <= 0 ? lines : List.of(text.substring(0, split), text.substring(split + 1));
        if (scale(font, broken, room) > scale) {
            lines = broken;
            scale = scale(font, broken, room);
        }
        for (int line = 0; line < lines.size(); line++) {
            String words = lines.get(line);
            pose.pushPose();
            pose.translate(left + (room - font.width(words) * scale) / 2, font.lineHeight * scale * (lines.size() / 2F - line), 0);
            pose.scale(scale, -scale, scale);
            font.drawInBatch(words, 0, 0, ENGRAVED, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }
    }

    private static float scale(Font font, List<String> lines, float room) {
        int widest = lines.stream().mapToInt(font::width).max().orElse(1);
        return Math.min(room / Math.max(1, widest), Math.min(LETTERS, CREST_HEIGHT / lines.size()) / font.lineHeight);
    }
}
