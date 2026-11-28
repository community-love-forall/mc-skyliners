package dev.skyliners.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Runway;
import dev.skyliners.radar.Contact;
import dev.skyliners.radar.PlayerContact;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

final class DestinationMap extends MapWidget {
    private static final double FIRST_SCALE = 8;
    private static final int SAME_AIRLINER = 512;
    private static final Component NAME = Component.translatable("screen.skyliners.autopilot_settings.map");
    private static final int RUNWAY_WIDTH = 1;
    private static final int RUNWAY = 0xF0F2F5;
    private static final List<BiFunction<Level, BlockEntity, List<MapMarker>>> MARKERS = List.of(LookoutFlags::on);

    private final BlockPos at;
    private final Supplier<BlockEntity> autopilot;
    private final IntSupplier radius;
    @Nullable
    private BlockPos pin;

    DestinationMap(int width, int height, BlockPos at, Supplier<BlockEntity> autopilot, @Nullable BlockPos pin, IntSupplier radius) {
        super(width, height, NAME, "autopilot_map/" + at.asLong(), FIRST_SCALE);
        this.at = at;
        this.autopilot = autopilot;
        this.pin = pin;
        this.radius = radius;
        if (pin != null) {
            lookAt(pin.getX(), pin.getZ());
        }
    }

    @Nullable
    BlockPos pin() {
        return pin;
    }

    @Nullable
    @Override
    Level level() {
        BlockEntity blockEntity = autopilot.get();
        return blockEntity != null ? blockEntity.getLevel() : null;
    }

    @Override
    Vec3 home(Level level, float partialTick) {
        return from(level);
    }

    @Override
    Vec3 from(Level level) {
        return SableClient.toWorld(level, Vec3.atCenterOf(at));
    }

    @Override
    List<MapMarker> extras(Level level) {
        BlockEntity blockEntity = autopilot.get();
        if (blockEntity == null) {
            return List.of();
        }
        List<MapMarker> extras = new ArrayList<>();
        for (BiFunction<Level, BlockEntity, List<MapMarker>> source : MARKERS) {
            extras.addAll(source.apply(level, blockEntity));
        }
        return extras;
    }

    @Override
    boolean shows(Contact contact) {
        return !contact.airborne() || !contact.block().closerThan(at, SAME_AIRLINER);
    }

    @Override
    boolean shows(PlayerContact player) {
        Level level = level();
        BlockEntity blockEntity = autopilot.get();
        if (level == null || blockEntity == null) {
            return true;
        }
        return !SableClient.isAboard(level.getPlayerByUUID(player.id()), blockEntity);
    }

    @Override
    void paint(NativeImage image, MapPainter.View view, Level level, float partialTick) {
        if (pin != null) {
            int pinX = view.pixelX(pin.getX());
            int pinY = view.pixelY(pin.getZ());
            int around = radius.getAsInt();
            if (around > 0) {
                MapPainter.circle(image, pinX, pinY, around / view.scale(), MapPainter.PIN);
            }
            MapPainter.dot(image, pinX, pinY, MapPainter.PIN);
        }
        BlockEntity blockEntity = autopilot.get();
        if (blockEntity == null) {
            return;
        }
        runway(image, view, blockEntity);
        Vec3 airliner = from(level);
        Direction nose = blockEntity.getBlockState().getValue(AutopilotBlock.FACING);
        SableClient.Attitude attitude = SableClient.attitude(blockEntity, nose, partialTick);
        MapPainter.airliner(image, view.pixelX(airliner.x), view.pixelY(airliner.z), attitude != null ? attitude.heading() : 0);
    }

    private static void runway(NativeImage image, MapPainter.View view, BlockEntity blockEntity) {
        Runway runway = blockEntity instanceof AutopilotBlockEntity autopilot ? autopilot.runway() : null;
        if (runway == null) {
            return;
        }
        Vec3 start = runway.start();
        Vec3 end = runway.end();
        int x0 = view.pixelX(start.x);
        int y0 = view.pixelY(start.z);
        int x1 = view.pixelX(end.x);
        int y1 = view.pixelY(end.z);
        MapPainter.line(image, x0, y0, x1, y1, RUNWAY_WIDTH + 2, MapPainter.OUTLINE);
        MapPainter.line(image, x0, y0, x1, y1, RUNWAY_WIDTH, RUNWAY);
    }

    @Override
    void readouts(GuiGraphics graphics) {
        super.readouts(graphics);
        if (pin != null) {
            Font font = Minecraft.getInstance().font;
            Component pinned = Component.translatable("screen.skyliners.autopilot_settings.map.pin", pin.getX(), pin.getZ());
            int x = getRight() - READOUT_INSET - font.width(pinned);
            boolean crowded = x < getX() + READOUT_INSET + font.width(middleReadout()) + 2 * READOUT_GAP;
            label(graphics, pinned, x, PanelArt.RED, crowded ? 1 : 0);
        }
    }

    @Override
    void clicked(double x, double z, boolean marked) {
        if (marked) {
            pin = BlockPos.containing(x, 0, z);
            return;
        }
        BlockPos village = village(x, z);
        pin = village != null ? village : BlockPos.containing(x, 0, z);
    }

    @Nullable
    private BlockPos village(double x, double z) {
        Level level = level();
        TerrainMap map = level != null ? TerrainMap.of(level) : null;
        if (map == null) {
            return null;
        }
        BlockPos nearest = null;
        double best = SNAP * scale();
        for (BlockPos village : map.villages()) {
            double distance = Math.hypot(village.getX() - x, village.getZ() - z);
            if (distance <= best) {
                best = distance;
                nearest = village;
            }
        }
        return nearest;
    }
}
