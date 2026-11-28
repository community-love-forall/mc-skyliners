package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

public class JetBridgeBlockEntity extends AirstairControllerBlockEntity {
    private static final int REACH = 32;
    private static final int SEARCH = 8;
    private static final int CANOPY = 3;
    private static final int WALL = 2;
    private static final int ROOF = 4;
    private static final int LAMP_EVERY = 4;
    private static final double MOVING = 0.5;
    private static final int WATCH_TICKS = 10;

    private static final BlockState FLOOR = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState PANEL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState WINDOW = Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
    private static final BlockState LAMP = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState BELLOWS = Blocks.BLACK_CONCRETE.defaultBlockState();

    private static final Predicate<BlockState> SOLID = state -> !state.isAir() && !state.canBeReplaced();
    private static final Predicate<BlockState> DOOR = state -> PlugDoorBlock.isSill(state)
        || state.is(SkylinersRegistry.AIRLINER_DOOR.get()) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;

    @Nullable
    private BlockPos dock;
    private boolean arrived;
    @Nullable
    private BlockPos opened;

    public JetBridgeBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.JET_BRIDGE_ENTITY.get(), pos, state);
    }

    public void operate(@Nullable Player player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!folded()) {
            toggle();
            return;
        }
        Door door = nearestDoor(server);
        if (door == null) {
            refuse(player, Component.translatable("message.skyliners.jet_bridge.no_door", REACH));
            return;
        }
        Component misaligned = door.misalignment();
        if (misaligned != null) {
            refuse(player, misaligned);
            return;
        }
        BlockPos at = worldPosition.offset(offset(door.d(), door.s(), door.h()));
        if (!still(server, at)) {
            refuse(player, Component.translatable("message.skyliners.jet_bridge.moving"));
            return;
        }
        int end = end(server, door);
        if (door.d() - end > CANOPY) {
            refuse(player, Component.translatable("message.skyliners.jet_bridge.blocked", end, door.d()));
            return;
        }
        replan(tunnel(server, door, end));
        dock = at;
        tell(player, Component.translatable("message.skyliners.jet_bridge.docking", door.d()));
        toggle();
    }

    private void refuse(@Nullable Player player, Component why) {
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
        }
        tell(player, why);
    }

    @Override
    protected void tick(ServerLevel level) {
        super.tick(level);
        if (dock != null && unfolding() && level.getGameTime() % WATCH_TICKS == 0 && !still(level, dock)) {
            toggle();
        }
        if (dock != null && !arrived && extended()) {
            arrived = true;
            BlockPos foot = SableFlight.find(level, Vec3.atCenterOf(dock), PlugDoorBlock::isSill);
            PlugDoorBlockEntity door = foot == null ? null : PlugDoorBlockEntity.of(level, foot);
            if (door != null) {
                door.set(true);
                opened = door.getBlockPos();
            }
            setChanged();
        }
    }

    @Override
    public void toggle() {
        super.toggle();
        arrived = false;
        if (!unfolding()) {
            shutDoor();
        }
    }

    @Override
    protected void foldAway() {
        super.foldAway();
        shutDoor();
    }

    private void shutDoor() {
        PlugDoorBlockEntity door = opened == null || level == null ? null : PlugDoorBlockEntity.of(level, opened);
        if (door != null) {
            door.set(false);
        }
        opened = null;
        setChanged();
    }

    private static boolean still(ServerLevel level, BlockPos at) {
        BlockPos door = SableFlight.find(level, Vec3.atCenterOf(at), DOOR);
        return door != null && SableFlight.velocity(level, Vec3.atCenterOf(door)).length() <= MOVING;
    }

    private record Door(int d, int s, int h) {
        int miss() {
            return Math.max(Math.abs(s) - 1, 0) + Math.abs(h - 1);
        }

        @Nullable
        Component misalignment() {
            if (miss() == 0) {
                return null;
            }
            MutableComponent moves = Component.empty();
            move(moves, Math.abs(s) > 1 ? s : 0, "left", "right");
            move(moves, h - 1, "up", "down");
            return Component.translatable("message.skyliners.jet_bridge.misaligned", d, moves);
        }

        private static void move(MutableComponent moves, int by, String positive, String negative) {
            if (by == 0) {
                return;
            }
            if (!moves.getSiblings().isEmpty()) {
                moves.append(", ");
            }
            moves.append(Component.translatable("message.skyliners.jet_bridge." + (by > 0 ? positive : negative), Math.abs(by)));
        }
    }

    @Nullable
    private Door nearestDoor(ServerLevel level) {
        for (int d = 1; d <= REACH; d++) {
            Door nearest = nearestDoorAt(level, d);
            if (nearest != null) {
                return nearest;
            }
        }
        return null;
    }

    @Nullable
    private Door nearestDoorAt(ServerLevel level, int d) {
        Door nearest = null;
        for (int s = -SEARCH; s <= SEARCH; s++) {
            for (int h = 1 - SEARCH; h <= 1 + SEARCH; h++) {
                Door door = new Door(d, s, h);
                if ((nearest == null || door.miss() < nearest.miss()) && SableFlight.find(level, centre(d, s, h), DOOR) != null) {
                    nearest = door;
                }
            }
        }
        return nearest;
    }

    private int end(ServerLevel level, Door door) {
        int end = 1;
        while (end < door.d() && !blocked(level, end)) {
            end++;
        }
        return end;
    }

    private List<List<Step>> tunnel(ServerLevel level, Door door, int end) {
        List<List<Step>> stages = new ArrayList<>();
        for (int d = 1; d < end; d++) {
            List<Step> slice = new ArrayList<>();
            for (int[] cell : shell()) {
                slice.add(new Step(offset(d, cell[0], cell[1]), part(d, cell[0], cell[1])));
            }
            stages.add(List.copyOf(slice));
        }
        List<Step> canopy = new ArrayList<>();
        for (int[] cell : shell()) {
            for (int d = end; d < door.d() && SableFlight.find(level, centre(d, cell[0], cell[1]), SOLID) == null; d++) {
                canopy.add(new Step(offset(d, cell[0], cell[1]), cell[1] == 0 ? FLOOR : BELLOWS));
            }
        }
        if (!canopy.isEmpty()) {
            stages.add(List.copyOf(canopy));
        }
        return List.copyOf(stages);
    }

    private boolean blocked(ServerLevel level, int d) {
        for (int s = -WALL; s <= WALL; s++) {
            for (int h = 0; h <= ROOF; h++) {
                if (SableFlight.find(level, centre(d, s, h), SOLID) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<int[]> shell() {
        List<int[]> cells = new ArrayList<>();
        for (int s = -WALL; s <= WALL; s++) {
            cells.add(new int[] {s, 0});
            cells.add(new int[] {s, ROOF});
        }
        for (int h = 1; h < ROOF; h++) {
            cells.add(new int[] {-WALL, h});
            cells.add(new int[] {WALL, h});
        }
        return cells;
    }

    private static BlockState part(int d, int s, int h) {
        if (h == 0) {
            return FLOOR;
        }
        if (h == ROOF) {
            return s == 0 && d % LAMP_EVERY == 0 ? LAMP : PANEL;
        }
        return h == 2 ? WINDOW : PANEL;
    }

    private BlockPos offset(int d, int s, int h) {
        Direction ahead = getBlockState().getValue(AirstairControllerBlock.FACING);
        return BlockPos.ZERO.relative(ahead, d).relative(ahead.getCounterClockWise(), s).above(h);
    }

    private Vec3 centre(int d, int s, int h) {
        return Vec3.atCenterOf(worldPosition.offset(offset(d, s, h)));
    }

    private static void tell(@Nullable Player player, Component message) {
        if (player != null) {
            player.displayClientMessage(message, true);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (dock != null) {
            tag.put("Dock", NbtUtils.writeBlockPos(dock));
        }
        tag.putBoolean("Arrived", arrived);
        if (opened != null) {
            tag.put("Opened", NbtUtils.writeBlockPos(opened));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dock = NbtUtils.readBlockPos(tag, "Dock").orElse(null);
        arrived = tag.getBoolean("Arrived");
        opened = NbtUtils.readBlockPos(tag, "Opened").orElse(null);
    }
}
