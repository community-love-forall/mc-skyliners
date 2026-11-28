package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CargoCrateBlock;
import dev.skyliners.block.PalletRackBlock;
import dev.skyliners.block.ParcelScannerBlock;
import dev.skyliners.block.ShelfUnitBlock;
import dev.skyliners.block.UldContainerBlock;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

final class RocketCargoHold extends RocketRoom {
    static final int STORY = 1;
    private static final double CONTAINERS_IN = 3.5;
    private static final double CRATES_IN = 2.5;
    private static final double[] CONTAINERS = {42, 318};
    private static final double[] CRATES = {56, 64, 296, 304};
    private static final int ROVER_LANE = 2;
    private static final int STACKED = 3;
    private static final int RACK_BAYS = 3;
    private static final int TOOL_SHELVES = 2;
    private static final double TOOLS_FROM = 100;
    private static final double TOOLS_TO = 132;
    private static final int PILE_GAPS = 3;
    private static final PalletRackBlock.Load[] LOADS = {PalletRackBlock.Load.BOXES, PalletRackBlock.Load.BOXES, PalletRackBlock.Load.CRATES,
        PalletRackBlock.Load.DRUMS, PalletRackBlock.Load.CRATES, PalletRackBlock.Load.BOXES, PalletRackBlock.Load.EMPTY};

    RocketCargoHold(RocketLayout layout) {
        super(layout, STORY);
    }

    @Override
    protected boolean free(int x, int y, int z) {
        return super.free(x, y, z) && !(Math.abs(x) <= ROVER_LANE && z > 0);
    }

    @Override
    public void build() {
        int y = floor() + 1;
        RandomSource random = scatter();
        int arm = reach(0);
        int corner = corner();
        double out = wall() - CONTAINERS_IN;
        for (int k = 0; k < CONTAINERS.length; k++) {
            double round = CONTAINERS[k];
            container(new BlockPos(across(out, round), y, along(out, round)), inward(round), k);
        }
        scanner(RocketQuarter.FRONT_LEFT, y, random);
        lightsRoundShaft();
        double crates = wall() - CRATES_IN;
        for (double round : CRATES) {
            stack(across(crates, round), y, along(crates, round), crate(random), 1 + random.nextInt(STACKED));
        }
        for (RocketQuarter quarter : new RocketQuarter[]{RocketQuarter.FRONT_RIGHT, RocketQuarter.FRONT_LEFT}) {
            racks(quarter, y, arm, random);
        }
        workbench(RocketQuarter.BACK_RIGHT, y, corner);
        pile(RocketQuarter.BACK_LEFT, y, corner, random);
    }

    private void scanner(RocketQuarter quarter, int y, RandomSource random) {
        int across = RocketQuarter.INNER - 2;
        if (put(quarter.x(across), y, quarter.z(RocketQuarter.INNER), SkylinersRegistry.PARCEL_SCANNER.get().defaultBlockState()
            .setValue(ParcelScannerBlock.FACING, quarter.side().getOpposite()))) {
            standing(quarter.x(across), y + 1, quarter.z(RocketQuarter.INNER), crate(random));
        }
    }

    private static BlockState crate(RandomSource random) {
        return SkylinersRegistry.CARGO_CRATE.get().defaultBlockState().setValue(CargoCrateBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));
    }

    private void container(BlockPos origin, Direction facing, int number) {
        BlockState state = SkylinersRegistry.ULD_CONTAINER.get().defaultBlockState().setValue(UldContainerBlock.FACING, facing)
            .setValue(UldContainerBlock.NUMBER, number % (UldContainerBlock.NUMBER.getPossibleValues().size()));
        Map<BlockPos, BlockState> corners = UldContainerBlock.corners(origin, state);
        if (corners.keySet().stream().allMatch(at -> free(at.getX(), at.getY(), at.getZ()))) {
            corners.forEach((at, corner) -> layout.set(at.getX(), at.getY(), at.getZ(), corner));
        }
    }

    private void racks(RocketQuarter quarter, int y, int arm, RandomSource random) {
        int gap = RocketQuarter.gap(arm, random);
        for (int across = RocketQuarter.INNER; across <= arm; across++) {
            if (across != gap) {
                rack(quarter.x(across), y, quarter.end(), random);
            }
        }
    }

    private void rack(int x, int y, Direction facing, RandomSource random) {
        for (int bay = 0; bay < RACK_BAYS; bay++) {
            PalletRackBlock.Load load = LOADS[random.nextInt(LOADS.length)];
            if (!standing(x, y + bay, 0, PalletRackBlock.loaded(SkylinersRegistry.PALLET_RACK.get(), load, facing))) {
                return;
            }
        }
    }

    private void workbench(RocketQuarter quarter, int y, int corner) {
        List<BlockPos> run = run(y, wall() - CRATES_IN, TOOLS_FROM, TOOLS_TO);
        for (BlockPos at : run) {
            BlockState tools = ShelfUnitBlock.stocked(SkylinersRegistry.SHELF_UNIT.get(), ShelfUnitBlock.Kind.TOOLS, facingOff(run, at));
            stack(at.getX(), y, at.getZ(), tools, TOOL_SHELVES);
        }
        int middle = RocketQuarter.middle(corner);
        put(quarter.x(middle), y, quarter.z(middle), Blocks.CRAFTING_TABLE.defaultBlockState());
        put(quarter.x(middle - 1), y, quarter.z(middle), SkylinersRegistry.BAR_STOOL.get().defaultBlockState());
        BlockState grindstone = Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
            .setValue(GrindstoneBlock.FACING, quarter.side());
        int[][] spots = {{middle, middle + 1}, {middle, middle - 1}, {middle - 1, middle + 1}, {middle - 1, middle - 1}};
        for (int[] spot : spots) {
            if (put(quarter.x(spot[0]), y, quarter.z(spot[1]), grindstone)) {
                return;
            }
        }
    }

    private void pile(RocketQuarter quarter, int y, int corner, RandomSource random) {
        for (BlockPos at : BlockPos.betweenClosed(RocketQuarter.INNER, y, RocketQuarter.INNER, corner, y, corner)) {
            if (random.nextInt(PILE_GAPS) > 0) {
                stack(quarter.x(at.getX()), y, quarter.z(at.getZ()), crate(random), 1 + random.nextInt(STACKED));
            }
        }
    }
}
