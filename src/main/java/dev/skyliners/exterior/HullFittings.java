package dev.skyliners.exterior;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;

public final class HullFittings {
    public static final HullFittingBlock.Outline SATELLITE_DISH = new HullFittingBlock.Outline(Block.box(3, 0, 3, 13, 14, 13),
        Block.box(4, 2, 1, 12, 14, 16), Block.box(3, 2, 3, 13, 16, 13));
    public static final SatelliteDishBlock.Dish SMALL_DISH = new SatelliteDishBlock.Dish(new float[]{8, 10.5F, 8}, new float[]{8, 10, 5.5F},
        new float[]{8, 9, 8}, 1, 35, 60);
    public static final HullFittingBlock.Outline BIG_SATELLITE_DISH = new HullFittingBlock.Outline(
        Shapes.or(Block.box(1, 0, 1, 15, 16, 15), Block.box(2, 16, 2, 14, 28, 14)), Block.box(3, 2, 1, 13, 14, 16), Block.box(2, 0, 2, 14, 16, 14));
    public static final SatelliteDishBlock.Dish BIG_DISH = new SatelliteDishBlock.Dish(new float[]{8, 16, 8}, new float[]{8, 12, 3},
        new float[]{8, 1, 8}, 3, 45, 20);
    public static final HullFittingBlock.Outline ANTENNA_MAST = new HullFittingBlock.Outline(Block.box(6, 0, 6, 10, 16, 10),
        Block.box(5, 2, 2, 11, 12, 16), Block.box(6, 0, 3, 10, 16, 14));
    public static final HullFittingBlock.Outline SENSOR_DOME = new HullFittingBlock.Outline(Block.box(2.5, 0, 2.5, 13.5, 12, 13.5),
        Block.box(2.5, 2.5, 5, 13.5, 13.5, 16), Block.box(2.5, 4, 2.5, 13.5, 16, 13.5));
    public static final HullFittingBlock.Outline HEAT_SINK = new HullFittingBlock.Outline(Block.box(0, 0, 0.5, 16, 14, 14),
        Block.box(1, 0, 3.5, 15, 15, 16), Block.box(0, 2, 0.5, 16, 16, 14));
    public static final HullFittingBlock.Outline EXHAUST_VENT = new HullFittingBlock.Outline(Block.box(3, 0, 3, 13, 16, 13),
        Block.box(1.5, 2, 8.5, 14.5, 15, 16), Block.box(3, 4.5, 3, 13, 16, 13));
    public static final HullFittingBlock.Outline VENT_GRILLE = new HullFittingBlock.Outline(Block.box(1, 0, 1, 15, 2, 15),
        Block.box(1, 1, 13.5, 15, 15, 16), Block.box(2, 13.5, 2, 14, 16, 14));
    public static final HullFittingBlock.Outline HULL_MACHINERY = new HullFittingBlock.Outline(Block.box(0, 0, 1.5, 16, 8, 16),
        Block.box(0, 0, 10.5, 16, 16, 16), Block.box(0, 5.5, 4.5, 16, 16, 14));
    public static final HullFittingBlock.Outline HULL_FLOODLIGHT = new HullFittingBlock.Outline(Block.box(3, 0, 3, 13, 12, 13),
        Block.box(4, 3, 3, 12, 12, 16), Block.box(3, 8, 3, 13, 16, 13));

    public static final HullFittingBlock.Outline HULL_LIGHT_STRIP = new HullFittingBlock.Outline(Block.box(0, 0, 6, 16, 2, 10),
        Block.box(0, 6, 12.5, 16, 10, 16), Block.box(0, 14, 6, 16, 16, 10));

    private HullFittings() {
    }
}
