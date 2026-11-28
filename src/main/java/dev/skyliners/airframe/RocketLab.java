package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BioreactorBlock;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.GalleyUnitBlockEntity;
import dev.skyliners.block.HabitatFloorBlock;
import dev.skyliners.block.HabitatGlassBlock;
import dev.skyliners.block.HabitatHatchBlock;
import dev.skyliners.block.HabitatHatchBlockEntity;
import dev.skyliners.block.LabGrowerBlock;
import dev.skyliners.block.LabInstrumentBlock;
import dev.skyliners.block.LabPartitionBlock;
import dev.skyliners.block.LavatoryBasinBlock;
import dev.skyliners.block.SampleCentrifugeBlock;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

final class RocketLab extends RocketRoom {
    static final int STORY = 7;
    private static final int FEED = 16;
    private static final double CREATURE_SIZE = 1;

    RocketLab(RocketLayout layout) {
        super(layout, STORY);
    }

    @Override
    public boolean wanted() {
        return super.wanted() && SkylinersConfig.ROCKET_LAB.get();
    }

    @Override
    public void build() {
        LabPlan.Plan plan = LabPlan.of(room(), floor(), top(), wall(), scatter());
        for (LabPlan.Placed placed : plan.parts()) {
            BlockPos at = placed.at();
            layout.set(at.getX(), at.getY(), at.getZ(), state(placed));
            if (placed.part() == LabPlan.Part.FEED_CABINET) {
                layout.fit(at, RocketLab::stockFeed);
            }
        }
        if (plan.hatch() != null && plan.track() != null) {
            keep(plan.hatch(), plan.track());
        }
    }

    private LabPlan.Room room() {
        return new LabPlan.Room() {
            @Override
            public boolean open(int x, int y, int z) {
                return layout.isOpen(x, y, z);
            }

            @Override
            public boolean free(int x, int y, int z) {
                return RocketLab.this.free(x, y, z);
            }

            @Override
            public boolean within(int x, int y, int z) {
                return inRoom(x, y, z, 0);
            }

            @Override
            public boolean inside(int x, int y, int z) {
                return layout.inFrom(x, y, z, 0);
            }

            @Override
            public boolean beforeWindow(int x, int y, int z) {
                return RocketLab.this.beforeWindow(x, y, z);
            }
        };
    }

    private BlockState state(LabPlan.Placed placed) {
        LabInstrumentBlock instruments = SkylinersRegistry.LAB_INSTRUMENT.get();
        HabitatFloorBlock patches = SkylinersRegistry.HABITAT_FLOOR.get();
        return switch (placed.part()) {
            case TANK_GLASS -> SkylinersRegistry.HABITAT_GLASS.get().panes(placed.sides(), row(placed.at().getY()));
            case HATCH -> SkylinersRegistry.HABITAT_HATCH.get().defaultBlockState().setValue(HabitatHatchBlock.FACING, placed.facing());
            case VITALS -> instruments.of(LabInstrumentBlock.Kind.VITALS, placed.facing());
            case MICROSCOPE -> instruments.of(LabInstrumentBlock.Kind.MICROSCOPE, placed.facing());
            case SAMPLES -> instruments.of(LabInstrumentBlock.Kind.SAMPLES, placed.facing());
            case SCAN -> instruments.of(LabInstrumentBlock.Kind.SCAN, placed.facing());
            case MOSS -> Blocks.MOSS_CARPET.defaultBlockState();
            case POOL -> patches.of(HabitatFloorBlock.Kind.POOL);
            case PEBBLES -> patches.of(HabitatFloorBlock.Kind.PEBBLES);
            case ROCK -> (Math.floorMod(placed.at().getX() + placed.at().getZ(), 2) == 0 ? Blocks.TUFF : Blocks.MOSSY_COBBLESTONE).defaultBlockState();
            case BENCH -> SkylinersRegistry.GALLEY_WORKTOP.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, placed.facing());
            case STOOL -> SkylinersRegistry.BAR_STOOL.get().defaultBlockState();
            case CENTRIFUGE -> SkylinersRegistry.SAMPLE_CENTRIFUGE.get().defaultBlockState().setValue(SampleCentrifugeBlock.FACING, placed.facing());
            case SPECIMENS -> instruments.of(LabInstrumentBlock.Kind.SPECIMENS, placed.facing());
            case BIOREACTOR -> SkylinersRegistry.BIOREACTOR.get().defaultBlockState().setValue(BioreactorBlock.FACING, placed.facing());
            case HYDROPONICS -> SkylinersRegistry.HYDROPONIC_RACK.get().defaultBlockState().setValue(LabGrowerBlock.FACING, placed.facing());
            case ALGAE -> SkylinersRegistry.ALGAE_COLUMN.get().defaultBlockState().setValue(LabGrowerBlock.FACING, placed.facing());
            case TOP -> upperHalf(placed.at());
            case PARTITION -> SkylinersRegistry.LAB_PARTITION.get().of(partitionRow(placed.at().getY()), placed.facing());
            case PIPE -> SkylinersRegistry.LAB_PIPE.get().running(placed.sides());
            case CABINET, FEED_CABINET -> SkylinersRegistry.GALLEY_STOWAGE.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, placed.facing());
            case SINK -> SkylinersRegistry.LAVATORY_BASIN.get().defaultBlockState().setValue(LavatoryBasinBlock.FACING, placed.facing())
                .setValue(LavatoryBasinBlock.MIRROR, false);
            case MOSS_BED -> Blocks.MOSS_BLOCK.defaultBlockState();
            case FERN -> Blocks.FERN.defaultBlockState();
            case LARGE_FERN -> Blocks.LARGE_FERN.defaultBlockState();
            case AZALEA -> Blocks.AZALEA.defaultBlockState();
            case FLOWERING_AZALEA -> Blocks.FLOWERING_AZALEA.defaultBlockState();
            case BOULDER -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case LICHEN -> lichen(placed.sides());
            case SPORE_BLOSSOM -> Blocks.SPORE_BLOSSOM.defaultBlockState();
        };
    }

    private static BlockState lichen(Set<Direction> sides) {
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState();
        for (Direction side : sides) {
            lichen = lichen.setValue(MultifaceBlock.getFaceProperty(side), true);
        }
        return lichen;
    }

    private BlockState upperHalf(BlockPos at) {
        return layout.stateAt(at.getX(), at.getY() - 1, at.getZ()).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
    }

    private LabPartitionBlock.Row partitionRow(int y) {
        if (y == floor() + 1) {
            return LabPartitionBlock.Row.BOTTOM;
        }
        return y == floor() + LabBays.PARTITION_ROWS ? LabPartitionBlock.Row.TOP : LabPartitionBlock.Row.MIDDLE;
    }

    private static void stockFeed(BlockEntity blockEntity, Rotation rotation) {
        if (blockEntity instanceof GalleyUnitBlockEntity cabinet) {
            cabinet.setItem(0, new ItemStack(Items.MOSS_CARPET, FEED));
        }
    }

    private HabitatGlassBlock.Row row(int y) {
        if (y == floor() + 1) {
            return HabitatGlassBlock.Row.FLOOR;
        }
        return y == top() ? HabitatGlassBlock.Row.TOP : HabitatGlassBlock.Row.MIDDLE;
    }

    private void keep(BlockPos hatch, LabPlan.Track track) {
        Vec3 middle = Vec3.atCenterOf(hatch);
        Vec3 from = track.from().subtract(middle);
        Vec3 to = track.to().subtract(middle);
        Vec3 turn = track.turn() == null ? null : track.turn().subtract(middle);
        layout.fit(hatch, (blockEntity, rotation) -> {
            if (blockEntity instanceof HabitatHatchBlockEntity keeper) {
                keeper.configure(from, to, turn, rotation, CREATURE_SIZE);
            }
        });
    }
}
