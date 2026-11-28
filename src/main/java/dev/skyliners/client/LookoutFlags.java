package dev.skyliners.client;

import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.LookoutGlassBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

final class LookoutFlags {
    private static final int CLOTH_HALF = 6;
    private static final int STREAM = 9;
    private static final int NOTCH = 4;
    private static final int FACE_HALF = 4;
    private static final int CLOTH = 0xFF7A1F2B;
    private static final int EDGE = 0xFFF3E9D2;
    private static final int POLE = 0xFFD9B24C;
    private static final int POLE_SHADE = 0xFF3A2A10;

    private LookoutFlags() {
    }

    static List<MapMarker> on(Level level, BlockEntity autopilot) {
        List<MapMarker> flags = new ArrayList<>();
        long now = level.getGameTime();
        for (LookoutGlassBlockEntity glass : LookoutGlassBlockEntity.loaded(level)) {
            if (AutopilotBlockEntity.zeppelinFraming(level, glass.getBlockPos()) == autopilot) {
                flags.addAll(glass.flags(now).stream().map(Pennant::new).toList());
            }
        }
        return flags;
    }

    private record Pennant(LookoutGlassBlockEntity.Flag flag) implements MapMarker {
        @Override
        public double x() {
            return flag.x() + 0.5;
        }

        @Override
        public double z() {
            return flag.z() + 0.5;
        }

        @Override
        public void draw(GuiGraphics graphics, int x, int y) {
            int hoist = x - FACE_HALF - 1;
            graphics.fill(hoist - 2, y - CLOTH_HALF - 1, hoist, y + CLOTH_HALF + 3, POLE_SHADE);
            graphics.fill(hoist - 1, y - CLOTH_HALF - 1, hoist, y + CLOTH_HALF + 3, POLE);
            for (int row = 0; row < CLOTH_HALF * 2; row++) {
                float fromMiddle = Math.abs(row + 0.5F - CLOTH_HALF) / CLOTH_HALF;
                int fly = x + FACE_HALF + 1 + STREAM - Math.round(NOTCH * (1 - fromMiddle));
                graphics.fill(hoist, y - CLOTH_HALF + row, fly, y - CLOTH_HALF + row + 1, row == 0 || row == CLOTH_HALF * 2 - 1 ? EDGE : CLOTH);
                graphics.fill(fly - 1, y - CLOTH_HALF + row, fly, y - CLOTH_HALF + row + 1, EDGE);
            }
            graphics.fill(x - FACE_HALF - 1, y - FACE_HALF - 1, x + FACE_HALF + 1, y + FACE_HALF + 1, EDGE);
            PlayerFaceRenderer.draw(graphics, MarkerArt.skin(flag.lookout()), x - FACE_HALF, y - FACE_HALF, FACE_HALF * 2);
        }

        @Override
        public List<Component> describe(double fromX, double fromZ) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("screen.skyliners.map.lookout_flag", flag.name()).withColor(EDGE & 0xFFFFFF));
            MarkerArt.where(lines, x(), z(), fromX, fromZ);
            return lines;
        }
    }
}
