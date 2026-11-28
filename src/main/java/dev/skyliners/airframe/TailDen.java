package dev.skyliners.airframe;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BeanBagBlock;
import dev.skyliners.block.BunkBlock;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.DiscoBallBlock;
import dev.skyliners.block.LightStripBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;

final class TailDen {
    private static final int BOOKCASE_ROWS = 4;
    private static final int HEADROOM = 2;
    private static final int LEAST_STATIONS = 4;
    private static final int PIT_DEPTH = 2;
    private static final int BALL_ABOVE = 5;
    private static final int LEAST_BALL_ABOVE = 4;
    private static final int LIGHTS_ABOVE = 3;
    private static final int BUNK_ROOM = 2;
    private static final DyeColor[] RAINBOW = {
        DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.LIME, DyeColor.LIGHT_BLUE, DyeColor.PURPLE, DyeColor.MAGENTA
    };
    private static final DyeColor[] SOFT_COLOURS = {DyeColor.PINK, DyeColor.CYAN, DyeColor.YELLOW, DyeColor.LIME};
    private static final ResourceKey<LootTable> TREASURE =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "chests/den_treasure"));

    private final AirframeLayout layout;
    private final int floor;
    private final int reach;
    private int softColours;

    TailDen(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
        this.reach = (int) Math.ceil(AirframeShape.WIDTH / 2 * layout.scale()) + 1;
    }

    private record Station(int z, int y) {
    }

    void apply(int loungeFrom, int loungeTo) {
        int wall = loungeTo + 1;
        while (wall > loungeFrom && layout.isOpen(0, floor + 1, wall - 1)) {
            wall--;
        }
        List<Station> den = stations(wall + 1);
        if (wall <= loungeFrom || den.size() < LEAST_STATIONS || !layout.isOpen(0, floor + 1, wall) || !layout.isOpen(0, floor + 2, wall)) {
            return;
        }
        bookcase(wall);
        den.forEach(station -> unhang(station.z()));
        int pitEnd = 1;
        while (pitEnd + 1 < den.size() && den.get(pitEnd + 1).y() == den.get(1).y()) {
            pitEnd++;
        }
        Station landing = den.getFirst();
        for (int side : new int[]{1, -1}) {
            beanBag(side, landing);
        }
        carpet(landing, RAINBOW[0]);
        for (int i = 1; i <= pitEnd; i++) {
            pit(den.get(i));
        }
        discoBall(den.get((1 + pitEnd) / 2));
        List<Station> steps = den.subList(pitEnd + 1, den.size());
        treasure(den.getLast());
        for (int side : new int[]{1, -1}) {
            bunks(side, steps);
        }
        int step = 0;
        for (int i = 0; i < steps.size(); i++) {
            if (i == 0 || steps.get(i).y() != steps.get(i - 1).y()) {
                step++;
            }
            carpet(steps.get(i), RAINBOW[step % RAINBOW.length]);
        }
        den.forEach(this::fairyLights);
    }

    private List<Station> stations(int from) {
        List<Station> den = new ArrayList<>();
        int y = floor + 1;
        for (int z = from; ; z++) {
            if (!layout.isOpen(0, y, z)) {
                y++;
            }
            int room = 0;
            while (layout.isOpen(0, y + room, z)) {
                room++;
            }
            if (room < HEADROOM) {
                return den;
            }
            den.add(new Station(z, y));
        }
    }

    private void bookcase(int z) {
        int crown = layout.ceiling(0, z);
        BlockState door = SkylinersRegistry.SECRET_BOOKSHELF.get().defaultBlockState()
            .setValue(DoorBlock.FACING, Direction.SOUTH)
            .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        layout.furnish(0, floor + 1, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        layout.furnish(0, floor + 2, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int y = floor + 1; y <= crown; y++) {
            BlockState shelf = y <= floor + BOOKCASE_ROWS ? Blocks.BOOKSHELF.defaultBlockState() : layout.palette().hull();
            for (int x = -reach; x <= reach; x++) {
                layout.furnish(x, y, z, shelf);
            }
        }
    }

    private void unhang(int z) {
        int top = floor + (int) Math.ceil(AirframeShape.HEIGHT * layout.scale());
        for (int y = floor + 1; y <= top; y++) {
            BlockState state = layout.stateAt(0, y, z);
            if (state.is(SkylinersRegistry.PENDANT_LIGHT.get()) || state.is(SkylinersRegistry.LIGHT_CABLE.get())) {
                layout.set(0, y, z, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private void carpet(Station station, DyeColor colour) {
        BlockState carpet = CabinCarpetBlock.carpet(SkylinersRegistry.CABIN_CARPET.get(), colour);
        for (int x = -reach; x <= reach; x++) {
            if (!layout.isOpen(x, station.y() - 1, station.z())) {
                layout.furnish(x, station.y(), station.z(), carpet);
            }
        }
    }

    private void pit(Station station) {
        BlockState balls = SkylinersRegistry.BALL_PIT.get().defaultBlockState();
        for (int y = station.y(); y < station.y() + PIT_DEPTH; y++) {
            for (int x = -reach; x <= reach; x++) {
                if (!layout.isOpen(x, y - 1, station.z())) {
                    layout.furnish(x, y, station.z(), balls);
                }
            }
        }
    }

    private void discoBall(Station over) {
        int z = over.z();
        int top = over.y() + PIT_DEPTH;
        if (!layout.isOpen(0, top, z)) {
            return;
        }
        while (layout.isOpen(0, top + 1, z)) {
            top++;
        }
        int ball = Math.min(over.y() + BALL_ABOVE, top);
        if (ball < over.y() + LEAST_BALL_ABOVE) {
            return;
        }
        for (int y = top; y > ball; y--) {
            layout.furnish(0, y, z, SkylinersRegistry.LIGHT_CABLE.get().defaultBlockState());
        }
        layout.furnish(0, ball, z, SkylinersRegistry.DISCO_BALL.get().defaultBlockState().setValue(DiscoBallBlock.LIT, true));
    }

    private void bunks(int side, List<Station> steps) {
        List<Station> run = new ArrayList<>();
        for (Station station : steps) {
            boolean roomy = Math.abs(layout.besideWall(side, station.y(), station.z())) >= BUNK_ROOM;
            if (!run.isEmpty() && (!roomy || station.y() != run.getFirst().y())) {
                furnishRun(side, run);
                run.clear();
            }
            if (roomy) {
                run.add(station);
            }
        }
        if (!run.isEmpty()) {
            furnishRun(side, run);
        }
    }

    private void furnishRun(int side, List<Station> run) {
        int y = run.getFirst().y();
        int i = 0;
        while (i < run.size()) {
            if (i + 1 < run.size() && bunk(side, y, run.get(i).z(), run.get(i + 1).z())) {
                i += 2;
            } else {
                beanBag(side, run.get(i));
                i++;
            }
        }
    }

    private boolean bunk(int side, int y, int fore, int aft) {
        int x = layout.besideWall(side, y, fore);
        if (x != layout.besideWall(side, y, aft)) {
            return false;
        }
        for (int z : new int[]{fore, aft}) {
            for (int dy = 0; dy <= HEADROOM; dy++) {
                if (!layout.isOpen(x, y + dy, z)) {
                    return false;
                }
            }
        }
        Direction facing = side > 0 ? Direction.WEST : Direction.EAST;
        boolean footAft = BunkBlock.footward(facing) == Direction.SOUTH;
        BlockState head = SkylinersRegistry.BUNK.get().defaultBlockState()
            .setValue(BunkBlock.FACING, facing).setValue(BunkBlock.COLOR, softColour()).setValue(BunkBlock.LIT, true);
        layout.set(x, y, footAft ? fore : aft, head);
        layout.set(x, y, footAft ? aft : fore, head.setValue(BunkBlock.PART, BedPart.FOOT));
        return true;
    }

    private void beanBag(int side, Station station) {
        DyeColor colour = softColour();
        int x = layout.besideWall(side, station.y(), station.z());
        if (x != 0) {
            layout.furnish(x, station.y(), station.z(), SkylinersRegistry.BEAN_BAG.get().defaultBlockState()
                .setValue(BeanBagBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST).setValue(BeanBagBlock.COLOR, colour));
        }
    }

    private DyeColor softColour() {
        return SOFT_COLOURS[softColours++ % SOFT_COLOURS.length];
    }

    private void fairyLights(Station station) {
        for (int side : new int[]{1, -1}) {
            BlockState lights = SkylinersRegistry.FAIRY_LIGHTS.get().defaultBlockState().setValue(LightStripBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST);
            for (int y = station.y() + LIGHTS_ABOVE; y > station.y(); y--) {
                int x = layout.besideWall(side, y, station.z());
                if (x != 0 && layout.isOpen(x, y, station.z())) {
                    layout.furnish(x, y, station.z(), lights);
                    break;
                }
            }
        }
    }

    private void treasure(Station top) {
        if (!layout.isOpen(0, top.y(), top.z())) {
            return;
        }
        layout.set(0, top.y(), top.z(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        layout.fittings().put(new BlockPos(0, top.y(), top.z()), (blockEntity, rotation) -> {
            if (blockEntity instanceof RandomizableContainerBlockEntity chest) {
                chest.setLootTable(TREASURE, 0);
            }
        });
    }
}
