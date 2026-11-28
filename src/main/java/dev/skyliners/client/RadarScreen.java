package dev.skyliners.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyliners.block.TowerRadarBlockEntity;
import dev.skyliners.client.PanelArt.CloseButton;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.radar.MarkerIcon;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class RadarScreen extends Screen {
    private static final int MAX_WIDTH = 440;
    private static final int MAX_HEIGHT = 300;
    private static final int MARGIN = 10;
    private static final int PADDING = 8;
    private static final int MAP_Y = PanelArt.BORDER + PanelArt.TITLE_HEIGHT + 1 + PADDING;
    private static final int CLOSE_INSET = 3;
    private static final Icon TOWER = MarkerArt.icon(MarkerIcon.TOWER);

    private final BlockPos pos;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    @Nullable
    private RadarMap map;

    private RadarScreen(BlockPos pos) {
        super(Component.translatable("screen.skyliners.radar.title"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new RadarScreen(pos));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(MAX_WIDTH, width - 2 * MARGIN);
        panelHeight = Math.min(MAX_HEIGHT, height - 2 * MARGIN);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int inset = PanelArt.BORDER + PADDING;
        RadarMap old = map;
        map = new RadarMap(panelWidth - 2 * inset, panelHeight - MAP_Y - inset, pos);
        if (old != null) {
            MapPainter.View view = old.view();
            map.lookAt(view.x(), view.z());
            old.close();
        }
        map.setPosition(left + inset, top + MAP_Y);
        addRenderableWidget(map);
        int closeX = left + panelWidth - PanelArt.BORDER - CLOSE_INSET - CloseButton.SIZE;
        addRenderableWidget(new CloseButton(closeX, top + PanelArt.BORDER + CLOSE_INSET, this::onClose));
    }

    @Override
    public void tick() {
        Level level = minecraft != null ? minecraft.level : null;
        if (level == null || !(level.getBlockEntity(pos) instanceof TowerRadarBlockEntity)) {
            onClose();
            return;
        }
        TerrainMap terrain = TerrainMap.of(level);
        if (terrain != null) {
            Vec3 tower = SableClient.toWorld(level, Vec3.atCenterOf(pos));
            terrain.see(level, tower.x, tower.z);
        }
    }

    @Override
    public void removed() {
        if (map != null) {
            map.close();
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        PanelArt.drawFrame(graphics, left, top, left + panelWidth, top + panelHeight);
        PanelArt.drawTitleBar(graphics, font, TOWER, title, left, top, left + panelWidth);
    }

    private static final class RadarMap extends MapWidget {
        private static final double FIRST_SCALE = 8;
        private static final int RING = 250;
        private static final int RINGS = 8;
        private static final int RING_COLOUR = 0x2EB84A;

        private final BlockPos pos;

        RadarMap(int width, int height, BlockPos pos) {
            super(width, height, Component.translatable("screen.skyliners.radar.map"), "radar_map/" + pos.asLong(), FIRST_SCALE);
            this.pos = pos;
        }

        @Nullable
        @Override
        Level level() {
            return Minecraft.getInstance().level;
        }

        @Override
        Vec3 home(Level level, float partialTick) {
            return from(level);
        }

        @Override
        Vec3 from(Level level) {
            return SableClient.toWorld(level, Vec3.atCenterOf(pos));
        }

        @Override
        void paint(NativeImage image, MapPainter.View view, Level level, float partialTick) {
            Vec3 tower = from(level);
            int x = view.pixelX(tower.x);
            int y = view.pixelY(tower.z);
            for (int ring = 1; ring <= RINGS; ring++) {
                MapPainter.circle(image, x, y, ring * RING / view.scale(), RING_COLOUR);
            }
        }

        @Override
        void clicked(double x, double z, boolean marked) {
            if (marked) {
                lookAt(x, z);
            }
        }
    }
}
