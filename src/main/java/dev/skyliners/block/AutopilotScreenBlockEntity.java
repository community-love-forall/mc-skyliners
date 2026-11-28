package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AutopilotScreenBlockEntity extends BlockEntity {
    private static final int ROCKET_ROWS = 3;
    private static final List<Shown> ALL_BUTTONS = Arrays.stream(Button.values()).map(button -> new Shown(button, button.box)).toList();
    private static final List<Shown> ROCKET_BUTTONS = List.of(new Shown(Button.ENGAGE, Button.box(0, -1, ROCKET_ROWS)),
        new Shown(Button.ALTITUDE_DOWN, Button.box(1, 0, ROCKET_ROWS)), new Shown(Button.ALTITUDE_UP, Button.box(1, 1, ROCKET_ROWS)),
        new Shown(Button.SPEED_DOWN, Button.box(2, 0, ROCKET_ROWS)), new Shown(Button.SPEED_UP, Button.box(2, 1, ROCKET_ROWS)));

    public static final double WIDTH = AutopilotScreenBlock.COLUMNS;
    public static final double HEIGHT = AutopilotScreenBlock.ROWS;
    public static final double MARGIN = 0.06;
    public static final Box MAP = new Box(MARGIN, MARGIN, 1.9, HEIGHT - 0.32);
    public static final Box HEADER = new Box(MARGIN, HEIGHT - 0.28, 1.9, HEIGHT - MARGIN);
    public static final int[] RANGES = {300, 600, 1200, 2400};
    private static final int DEFAULT_RANGE = 1;
    private static final int TRACK_EVERY = 10;
    private static final int TRACK_POINTS = 480;

    public record Box(double x0, double y0, double x1, double y1) {
        public boolean contains(double x, double y) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1;
        }
    }

    public record Shown(Button button, Box box) {
    }

    public enum Button {
        ENGAGE(0, -1),
        HEADING_LEFT(1, 0),
        HEADING_RIGHT(1, 1),
        ORBIT_LEFT(2, 0),
        ORBIT_RIGHT(2, 1),
        ALTITUDE_DOWN(3, 0),
        ALTITUDE_UP(3, 1),
        SPEED_DOWN(4, 0),
        SPEED_UP(4, 1),
        RADIUS_DOWN(5, 0),
        RADIUS_UP(5, 1);

        private static final double LEFT = 1.96;
        private static final double GAP = 0.04;
        private static final int ROWS = 6;

        public final Box box;

        Button(int row, int column) {
            this.box = box(row, column, ROWS);
        }

        public static Box box(int row, int column, int rows) {
            double right = WIDTH - MARGIN;
            double columnWidth = (right - LEFT - GAP) / 2;
            double rowHeight = (HEIGHT - 2 * MARGIN - (rows - 1) * GAP) / rows;
            double top = HEIGHT - MARGIN - row * (rowHeight + GAP);
            double x0 = column <= 0 ? LEFT : LEFT + columnWidth + GAP;
            double x1 = column == 0 ? LEFT + columnWidth : right;
            return new Box(x0, top - rowHeight, x1, top);
        }

        public String label() {
            return "screen.skyliners.autopilot." + name().toLowerCase(Locale.ROOT);
        }
    }

    @Nullable
    private BlockPos autopilot;
    private boolean linkChecked;
    private int range = DEFAULT_RANGE;
    private final Deque<double[]> track = new ArrayDeque<>();
    private long lastTracked = Long.MIN_VALUE;

    public AutopilotScreenBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.AUTOPILOT_SCREEN_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos offset) {
        autopilot = offset;
        linkChecked = true;
        setChanged();
    }

    @Nullable
    public AutopilotBlockEntity autopilot() {
        if (level == null || autopilot == null) {
            return null;
        }
        mendLink();
        return level.getBlockEntity(worldPosition.offset(autopilot)) instanceof AutopilotBlockEntity found ? found : null;
    }

    private void mendLink() {
        if (!linkChecked && level != null && autopilot != null) {
            linkChecked = true;
            Turning.mend(level, worldPosition, List.of(autopilot), state -> state.getBlock() instanceof AutopilotBlock, this::turnLink);
        }
    }

    private void turnLink(Rotation turn) {
        autopilot = Turning.turn(autopilot, turn);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public int range() {
        return RANGES[range];
    }

    public List<Shown> buttons() {
        AutopilotBlockEntity autopilot = autopilot();
        return autopilot != null && autopilot.craft() == Craft.ROCKET ? ROCKET_BUTTONS : ALL_BUTTONS;
    }

    @Nullable
    public Button buttonAt(double across, double up) {
        for (Shown shown : buttons()) {
            if (shown.box().contains(across, up)) {
                return shown.button();
            }
        }
        return null;
    }

    void touch(int tile, ServerPlayer player) {
        mendLink();
        if (tile == AutopilotScreenBlock.MAP_TILE) {
            zoom();
            return;
        }
        AutopilotBlockEntity target = autopilot();
        if (target != null) {
            target.openScreen(player);
        } else {
            player.displayClientMessage(Component.translatable("message.skyliners.autopilot_screen.unlinked"), true);
        }
    }

    private void zoom() {
        range = (range + 1) % RANGES.length;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void record(Vec3 position, long gameTime) {
        if (gameTime - lastTracked < TRACK_EVERY) {
            return;
        }
        lastTracked = gameTime;
        track.addLast(new double[]{position.x, position.z});
        if (track.size() > TRACK_POINTS) {
            track.removeFirst();
        }
    }

    public Iterable<double[]> track() {
        return track;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (autopilot != null) {
            tag.put("Autopilot", NbtUtils.writeBlockPos(autopilot));
        }
        Turning.save(tag, getBlockState());
        tag.putInt("Range", range);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        autopilot = Turning.turn(NbtUtils.readBlockPos(tag, "Autopilot").orElse(null), Turning.since(tag, getBlockState()));
        range = Math.floorMod(tag.contains("Range") ? tag.getInt("Range") : DEFAULT_RANGE, RANGES.length);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
