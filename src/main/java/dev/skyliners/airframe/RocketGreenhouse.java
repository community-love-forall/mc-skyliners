package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.GreenhousePlan.Bed;
import dev.skyliners.airframe.GreenhousePlan.Cell;
import dev.skyliners.airframe.GreenhousePlan.Planting;
import dev.skyliners.airframe.GreenhousePlan.Spot;
import dev.skyliners.block.BeanBagBlock;
import dev.skyliners.block.GardenBedBlock;
import dev.skyliners.block.GrowLightBlock;
import dev.skyliners.block.IrrigationValveBlock;
import dev.skyliners.block.SprinklerBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

final class RocketGreenhouse extends RocketRoom {
    static final int STORY = 4;
    private static final int GROW_LIGHT_UP = 5;
    private static final int LIT_WITHIN = 2;
    private static final int SHORT_BAR = 3;
    private static final int PICKED_ONE_IN = 9;
    private static final int FRUIT_EVERY = 3;
    private static final int FRUIT_AT = 1;
    private static final int COMPOST_FROM = 2;
    private static final int COMPOST_TO = ComposterBlock.MAX_LEVEL;
    private static final int TRUNK = 5;
    private static final int CROWN = 2;
    private static final int CROWN_ROWS = 3;
    private static final int FLOWERING_EVERY = 3;
    private static final int VINE_ONE_IN = 5;
    private static final int VINE_LONGEST = 4;
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Block[] FLOWERS = {
        Blocks.FERN, Blocks.CORNFLOWER, Blocks.AZALEA, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.FERN, Blocks.LILY_OF_THE_VALLEY,
        Blocks.FLOWERING_AZALEA, Blocks.BLUE_ORCHID, Blocks.POPPY};
    private static final Block[] POTTED = {
        Blocks.POTTED_FERN, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_AZALEA, Blocks.POTTED_RED_MUSHROOM, Blocks.POTTED_LILY_OF_THE_VALLEY,
        Blocks.POTTED_CACTUS, Blocks.POTTED_FLOWERING_AZALEA, Blocks.POTTED_BAMBOO, Blocks.FLOWER_POT, Blocks.POTTED_OXEYE_DAISY};

    RocketGreenhouse(RocketLayout layout) {
        super(layout, STORY);
    }

    @Override
    public void build() {
        RandomSource random = scatter();
        GreenhousePlan.Plan plan = GreenhousePlan.of(room(), wall(), random::nextInt);
        List<Cell> sprinklers = plan.beds().stream().map(Bed::sprinkler).filter(Objects::nonNull).toList();
        Set<Long> lit = new HashSet<>();
        for (Bed bed : plan.beds()) {
            growLight(bed, random, lit);
        }
        for (Bed bed : plan.beds()) {
            bed(bed, sprinklers, lit, random);
        }
        for (Spot spot : plan.spots()) {
            spot(spot, random);
        }
        int reach = (int) Math.ceil(wall());
        for (BlockPos at : BlockPos.betweenClosed(-reach, top(), -reach, reach, top(), reach)) {
            vine(at.getX(), at.getZ(), random);
        }
        for (Cell cell : plan.moss()) {
            put(cell.x(), floor() + 1, cell.z(), Blocks.MOSS_CARPET.defaultBlockState());
        }
    }

    private GreenhousePlan.Room room() {
        int y = floor() + 1;
        return new GreenhousePlan.Room() {
            @Override
            public boolean free(int x, int z) {
                return RocketGreenhouse.this.free(x, y, z);
            }

            @Override
            public boolean plantable(int x, int z) {
                return RocketGreenhouse.this.free(x, y, z) && RocketGreenhouse.this.free(x, y + 1, z);
            }
        };
    }

    private static long column(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    private void growLight(Bed bed, RandomSource random, Set<Long> lit) {
        int row = random.nextInt(bed.width());
        int y = floor() + GROW_LIGHT_UP;
        List<Cell> stretch = new ArrayList<>();
        for (int along = 0; along <= bed.length(); along++) {
            Cell cell = along < bed.length() ? bed.at(along, row) : null;
            if (cell != null && free(cell.x(), y, cell.z())) {
                stretch.add(cell);
            } else {
                hangBar(stretch, bed.alongX(), lit);
                stretch.clear();
            }
        }
    }

    private void hangBar(List<Cell> stretch, boolean alongX, Set<Long> lit) {
        if (stretch.isEmpty()) {
            return;
        }
        int y = floor() + GROW_LIGHT_UP;
        List<Cell> hangers = hangers(stretch, y + 1);
        if (hangers.isEmpty()) {
            return;
        }
        BlockState bar = SkylinersRegistry.GROW_LIGHT.get().defaultBlockState()
            .setValue(GrowLightBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        for (Cell cell : stretch) {
            layout.set(cell.x(), y, cell.z(), bar);
            lit.add(column(cell.x(), cell.z()));
        }
        for (Cell cell : hangers) {
            hang(cell, y + 1);
        }
    }

    private List<Cell> hangers(List<Cell> stretch, int from) {
        if (stretch.size() <= SHORT_BAR) {
            Cell middle = stretch.get(stretch.size() / 2);
            return Stream.of(middle, stretch.getFirst(), stretch.getLast()).filter(cell -> hangable(cell, from)).limit(1).toList();
        }
        return Stream.of(stretch.getFirst(), stretch.getLast()).filter(cell -> hangable(cell, from)).toList();
    }

    private boolean hangable(Cell cell, int from) {
        for (int y = from; y <= top(); y++) {
            if (!layout.isOpen(cell.x(), y, cell.z())) {
                return true;
            }
            if (!free(cell.x(), y, cell.z())) {
                return false;
            }
        }
        return true;
    }

    private void hang(Cell cell, int from) {
        BlockState cable = SkylinersRegistry.LIGHT_CABLE.get().defaultBlockState();
        for (int y = from; y <= top() && layout.isOpen(cell.x(), y, cell.z()); y++) {
            layout.set(cell.x(), y, cell.z(), cable);
        }
    }

    private static boolean lit(Cell cell, Set<Long> lit) {
        int side = 2 * LIT_WITHIN + 1;
        for (int i = 0; i < side * side; i++) {
            int dx = i % side - LIT_WITHIN;
            int dz = i / side - LIT_WITHIN;
            if (Math.abs(dx) + Math.abs(dz) <= LIT_WITHIN && lit.contains(column(cell.x() + dx, cell.z() + dz))) {
                return true;
            }
        }
        return false;
    }

    private void bed(Bed bed, List<Cell> sprinklers, Set<Long> lit, RandomSource random) {
        int y = floor() + 1;
        for (Cell cell : bed.cells()) {
            if (cell.equals(bed.sprinkler())) {
                layout.set(cell.x(), y, cell.z(), SkylinersRegistry.SPRINKLER.get().defaultBlockState().setValue(SprinklerBlock.WATERLOGGED, true));
            } else {
                layout.set(cell.x(), y, cell.z(), soil(bed, cell, sprinklers));
                plant(bed, cell, lit, random);
            }
        }
    }

    private static BlockState soil(Bed bed, Cell cell, List<Cell> sprinklers) {
        boolean moist = sprinklers.stream().anyMatch(sprinkler -> sprinkler.reach(cell) <= GreenhousePlan.WATERED);
        BlockState soil = SkylinersRegistry.GARDEN_BED.get().defaultBlockState().setValue(FarmBlock.MOISTURE, moist ? FarmBlock.MAX_MOISTURE : 0);
        for (int side = 0; side < FACINGS.length; side++) {
            soil = GardenBedBlock.joined(soil, FACINGS[side], bed.contains(cell.step(side)));
        }
        return soil;
    }

    private void plant(Bed bed, Cell cell, Set<Long> lit, RandomSource random) {
        Planting planting = bed.planting(cell);
        boolean vine = planting == Planting.PUMPKINS || planting == Planting.MELONS;
        if (!vine && random.nextInt(PICKED_ONE_IN) == 0) {
            return;
        }
        boolean dark = planting.vegetable() && !lit(cell, lit);
        BlockState state = dark ? flower(random) : grown(bed, cell, planting, random);
        put(cell.x(), floor() + 2, cell.z(), state);
    }

    private static BlockState grown(Bed bed, Cell cell, Planting planting, RandomSource random) {
        return switch (planting) {
            case CARROTS -> crop(Blocks.CARROTS, random);
            case POTATOES -> crop(Blocks.POTATOES, random);
            case BEETROOTS -> crop(Blocks.BEETROOTS, random);
            case WHEAT -> crop(Blocks.WHEAT, random);
            case BERRIES -> Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, random.nextInt(SweetBerryBushBlock.MAX_AGE + 1));
            case PUMPKINS -> vine(bed, cell, Blocks.PUMPKIN, Blocks.PUMPKIN_STEM, Blocks.ATTACHED_PUMPKIN_STEM, random);
            case MELONS -> vine(bed, cell, Blocks.MELON, Blocks.MELON_STEM, Blocks.ATTACHED_MELON_STEM, random);
            case FLOWERS -> flower(random);
        };
    }

    private static BlockState crop(Block block, RandomSource random) {
        CropBlock crop = (CropBlock) block;
        return crop.getStateForAge(random.nextInt(crop.getMaxAge() + 1));
    }

    private static BlockState flower(RandomSource random) {
        return FLOWERS[random.nextInt(FLOWERS.length)].defaultBlockState();
    }

    private static BlockState vine(Bed bed, Cell cell, Block fruit, Block stem, Block attached, RandomSource random) {
        if (bearsFruit(bed, cell)) {
            return fruit.defaultBlockState();
        }
        int toFruit = (bed.width() > 1) == bed.alongX() ? GreenhousePlan.SOUTH : GreenhousePlan.EAST;
        if (bed.contains(cell.step(toFruit)) && bearsFruit(bed, cell.step(toFruit))) {
            return attached.defaultBlockState().setValue(AttachedStemBlock.FACING, FACINGS[toFruit]);
        }
        return stem.defaultBlockState().setValue(StemBlock.AGE, random.nextInt(StemBlock.MAX_AGE + 1));
    }

    private static boolean bearsFruit(Bed bed, Cell cell) {
        return bed.along(cell) % FRUIT_EVERY == FRUIT_AT && bed.across(cell) == bed.width() - 1 && !cell.equals(bed.sprinkler());
    }

    private void spot(Spot spot, RandomSource random) {
        int x = spot.at().x();
        int y = floor() + 1;
        int z = spot.at().z();
        Direction facing = FACINGS[spot.facing()];
        switch (spot.thing()) {
            case VALVE -> put(x, y, z, SkylinersRegistry.IRRIGATION_VALVE.get().defaultBlockState().setValue(IrrigationValveBlock.FACING, facing));
            case CHERRY_TREE -> tree(x, y, z, true);
            case AZALEA_TREE -> tree(x, y, z, false);
            case COMPOSTER -> put(x, y, z, Blocks.COMPOSTER.defaultBlockState()
                .setValue(ComposterBlock.LEVEL, COMPOST_FROM + random.nextInt(COMPOST_TO - COMPOST_FROM + 1)));
            case WATER_BUTT -> put(x, y, z, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
            case BARREL -> standing(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), random);
            case BENCH -> standing(x, y, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), random);
            case SOIL_HEAP -> put(x, y, z, (random.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState());
            case BEAN_BAG -> put(x, y, z, SkylinersRegistry.BEAN_BAG.get().defaultBlockState().setValue(BeanBagBlock.FACING, facing)
                .setValue(BeanBagBlock.COLOR, DyeColor.GREEN));
            case HERB_POT -> put(x, y, z, potted(random));
        }
    }

    private void standing(int x, int y, int z, BlockState under, RandomSource random) {
        if (put(x, y, z, under)) {
            put(x, y + 1, z, potted(random));
        }
    }

    private static BlockState potted(RandomSource random) {
        return POTTED[random.nextInt(POTTED.length)].defaultBlockState();
    }

    private void tree(int x, int y, int z, boolean cherry) {
        if (!free(x, y, z)) {
            return;
        }
        BlockState log = (cherry ? Blocks.CHERRY_LOG : Blocks.OAK_LOG).defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        for (int up = 0; up < TRUNK && free(x, y + up, z); up++) {
            layout.set(x, y + up, z, log);
        }
        BlockState leaves = (cherry ? Blocks.CHERRY_LEAVES : Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState flowering = cherry ? leaves : Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int crownFrom = y + TRUNK - 2;
        for (BlockPos at : BlockPos.betweenClosed(x - CROWN, crownFrom, z - CROWN, x + CROWN, crownFrom + CROWN_ROWS, z + CROWN)) {
            if (inCrown(at, x, crownFrom, z) && free(at.getX(), at.getY(), at.getZ())) {
                layout.set(at.getX(), at.getY(), at.getZ(), Math.floorMod(at.getX() + at.getY() + at.getZ(), FLOWERING_EVERY) == 0 ? flowering : leaves);
            }
        }
    }

    private static boolean inCrown(BlockPos at, int x, int crownFrom, int z) {
        int across = Math.abs(at.getX() - x);
        int along = Math.abs(at.getZ() - z);
        int spread = at.getY() == crownFrom + CROWN_ROWS ? CROWN - 1 : CROWN;
        return across + along <= spread + 1 && across <= spread && along <= spread;
    }

    private void vine(int x, int z, RandomSource random) {
        if (random.nextInt(VINE_ONE_IN) != 0 || !free(x, top(), z)) {
            return;
        }
        int lowest = top() - random.nextInt(VINE_LONGEST);
        int tip = top();
        while (tip > lowest && free(x, tip - 1, z)) {
            tip--;
        }
        for (int y = top(); y > tip; y--) {
            layout.set(x, y, z, Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVinesBlock.BERRIES, random.nextBoolean()));
        }
        layout.set(x, tip, z, Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVinesBlock.BERRIES, true).setValue(CaveVinesBlock.AGE, CaveVinesBlock.MAX_AGE));
    }
}
