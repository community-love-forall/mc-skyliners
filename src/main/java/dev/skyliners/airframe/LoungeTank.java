package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.GalleyUnitBlockEntity;
import dev.skyliners.block.HabitatGlassBlock;
import dev.skyliners.block.HabitatHatchBlock;
import dev.skyliners.block.HabitatHatchBlockEntity;
import dev.skyliners.block.LabInstrumentBlock;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class LoungeTank {
    private static final double SIZE = 0.25;
    private static final int WEST = 17;
    private static final int MIDDLE = 18;
    private static final int EAST = 19;
    private static final int NORTH = 1;
    private static final int SOUTH = 5;
    private static final int MOSS_PAD = WEST - 1;
    private static final int FEED = 16;
    private static final double LINE_X = MIDDLE + 0.5;
    private static final double LINE_FROM = NORTH + 0.9;
    private static final double LINE_TO = SOUTH - 0.575;
    private static final Vec3 TURN = new Vec3(LINE_X, 0, (NORTH + SOUTH + 1) / 2.0);

    private final HullLayout layout;
    private final int deck;

    private LoungeTank(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck) {
        LoungeTank tank = new LoungeTank(layout, deck);
        if (SkylinersConfig.FREIGHTER_TARDIGRADE.get() && tank.fits()) {
            tank.lay();
        }
    }

    private boolean fits() {
        boolean free = IntStream.rangeClosed(WEST, EAST).allMatch(x -> IntStream.rangeClosed(NORTH, SOUTH).allMatch(z -> columnFree(x, z)));
        return free && columnFree(MOSS_PAD, SOUTH) && columnFree(MIDDLE, SOUTH + 1);
    }

    private boolean columnFree(int x, int z) {
        boolean open = layout.isOpen(x, deck + 1, z) && layout.isOpen(x, deck + 2, z) && layout.isOpen(x, deck + 3, z);
        return open && !layout.isOpen(x, deck, z);
    }

    private void lay() {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = NORTH; z <= SOUTH; z++) {
                layColumn(x, z);
            }
        }
        BlockPos hatch = new BlockPos(MIDDLE, deck + 2, SOUTH);
        layout.set(hatch.getX(), hatch.getY(), hatch.getZ(), SkylinersRegistry.HABITAT_HATCH.get().defaultBlockState()
            .setValue(HabitatHatchBlock.FACING, Direction.SOUTH));
        layout.set(MIDDLE, deck + 3, SOUTH, SkylinersRegistry.LAB_INSTRUMENT.get().of(LabInstrumentBlock.Kind.VITALS, Direction.SOUTH));
        layout.fit(new BlockPos(MIDDLE, deck + 1, SOUTH), LoungeTank::stockFeed);
        BlockState worktop = SkylinersRegistry.GALLEY_WORKTOP.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, Direction.SOUTH);
        layout.set(MOSS_PAD, deck + 1, SOUTH, worktop);
        layout.set(MOSS_PAD, deck + 2, SOUTH, Blocks.MOSS_CARPET.defaultBlockState());
        keep(hatch);
    }

    private void layColumn(int x, int z) {
        Direction out = z == SOUTH ? Direction.SOUTH : x == WEST ? Direction.WEST : Direction.EAST;
        layout.set(x, deck + 1, z, SkylinersRegistry.GALLEY_STOWAGE.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, out));
        HabitatGlassBlock glass = SkylinersRegistry.HABITAT_GLASS.get();
        Set<Direction> sides = panes(x, z);
        layout.set(x, deck + 2, z, glass.panes(sides, HabitatGlassBlock.Row.FLOOR));
        layout.set(x, deck + 3, z, glass.panes(sides, HabitatGlassBlock.Row.TOP));
        if (layout.isOpen(x, deck + 4, z)) {
            layout.set(x, deck + 4, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        }
    }

    private static Set<Direction> panes(int x, int z) {
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int besideX = x + side.getStepX();
            int besideZ = z + side.getStepZ();
            if (besideX < WEST || besideX > EAST || besideZ < NORTH || besideZ > SOUTH) {
                sides.add(side);
            }
        }
        return sides;
    }

    private void keep(BlockPos hatch) {
        Vec3 middle = Vec3.atCenterOf(hatch);
        double feet = deck + 2;
        Vec3 from = new Vec3(LINE_X, feet, LINE_FROM).subtract(middle);
        Vec3 to = new Vec3(LINE_X, feet, LINE_TO).subtract(middle);
        Vec3 turn = TURN.add(0, feet, 0).subtract(middle);
        layout.fit(hatch, (blockEntity, rotation) -> keeper(blockEntity, rotation, from, to, turn));
    }

    private static void keeper(BlockEntity blockEntity, Rotation rotation, Vec3 from, Vec3 to, Vec3 turn) {
        if (blockEntity instanceof HabitatHatchBlockEntity keeper) {
            keeper.configure(from, to, turn, rotation, SIZE);
        }
    }

    private static void stockFeed(BlockEntity blockEntity, Rotation rotation) {
        if (blockEntity instanceof GalleyUnitBlockEntity cabinet) {
            cabinet.setItem(0, new ItemStack(Items.MOSS_CARPET, FEED));
        }
    }
}
