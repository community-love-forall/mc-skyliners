package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BarCounterBlock;
import dev.skyliners.block.CocktailTableBlock;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.DrinkTapBlock;
import dev.skyliners.block.FogMachineBlock;
import dev.skyliners.block.NeonSignBlock;
import dev.skyliners.block.OvalWindowBlock;
import dev.skyliners.block.RobotBartenderBlock;
import dev.skyliners.block.SpeakerBlock;
import dev.skyliners.block.TechnoDeckBlock;
import dev.skyliners.block.TechnoDeckBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

final class RocketClub extends RocketRoom {
    static final int STORY = 6;
    private static final double SPEAKERS_IN = 2.5;
    private static final double DECK_OUT = 4.5;
    private static final double BALLS_OUT = 5;
    private static final double BAR_IN = 4.4;
    private static final double BAR_MIDDLE = 270;
    private static final double BAR_HALF = 34;
    private static final int BACK_BAR_SHELVES = 2;
    private static final double DANCE_IN = 4;
    private static final double[] SIGN_ROUNDS = {255, 180, 225, 45, 135, 315};
    private static final int[] SIGN_UPS = {4, 5, 4, 4, 4, 4};
    private static final NeonSignBlock.Design[] SIGNS = {
        NeonSignBlock.Design.COCKTAIL, NeonSignBlock.Design.NOTE, NeonSignBlock.Design.BOLT, NeonSignBlock.Design.LIPS,
        NeonSignBlock.Design.PLANET, NeonSignBlock.Design.ROCKET,
    };
    private static final double[] TABLE_ROUNDS = {115, 140};
    private static final double TABLE_IN = 3;
    private static final int TABLE_STOOLS = 2;
    private static final double COATS_FROM = 308;
    private static final double COATS_TO = 340;
    private static final int FOG_ACROSS = 2;
    private static final DyeColor[] BOOTH = {DyeColor.PURPLE, DyeColor.MAGENTA};

    RocketClub(RocketLayout layout) {
        super(layout, STORY);
    }

    @Override
    public void build() {
        int y = floor() + 1;
        RandomSource random = scatter();
        danceFloor();
        double out = wall() - SPEAKERS_IN;
        BlockState speaker = SkylinersRegistry.SPEAKER.get().defaultBlockState();
        for (double round = 45; round < 360; round += 90) {
            put(across(out, round), y, along(out, round), speaker.setValue(SpeakerBlock.FACING, inward(round)));
            put(across(out, round), y + 1, along(out, round), speaker.setValue(SpeakerBlock.FACING, inward(round)));
            put(across(BALLS_OUT, round), top(), along(BALLS_OUT, round), SkylinersRegistry.DISCO_BALL.get().defaultBlockState());
        }
        bar(y);
        highTables(y);
        signs();
        deck(new BlockPos(0, y, (int) Math.round(DECK_OUT)));
        put(FOG_ACROSS, y, (int) Math.round(DECK_OUT),
            SkylinersRegistry.FOG_MACHINE.get().defaultBlockState().setValue(FogMachineBlock.FACING, Direction.EAST));
        booth(RocketQuarter.FRONT_RIGHT, y, random);
        coats(y);
        darken();
    }

    private void darken() {
        int reach = layout.reach();
        for (BlockPos at : BlockPos.betweenClosed(-reach, floor() + 1, -reach, reach, top(), reach)) {
            BlockState state = layout.stateAt(at.getX(), at.getY(), at.getZ());
            if (state.is(SkylinersRegistry.OVAL_WINDOW.get())) {
                layout.set(at.getX(), at.getY(), at.getZ(), state.setValue(OvalWindowBlock.DIM, OvalWindowBlock.DARKEST));
            }
        }
    }

    private void danceFloor() {
        double out = wall() - DANCE_IN;
        int reach = (int) Math.ceil(out);
        BlockState tile = SkylinersRegistry.DANCE_FLOOR.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-reach, floor(), -reach, reach, floor(), reach)) {
            boolean floor = layout.stateAt(at.getX(), at.getY(), at.getZ()).is(SkylinersRegistry.CABIN_FLOOR.get());
            if (floor && Math.hypot(at.getX(), at.getZ()) <= out) {
                layout.set(at.getX(), at.getY(), at.getZ(), tile);
            }
        }
    }

    private void bar(int y) {
        double out = wall() - BAR_IN;
        BlockPos middle = new BlockPos(across(out, BAR_MIDDLE), y, along(out, BAR_MIDDLE));
        int reach = (int) Math.round(out * Math.tan(Math.toRadians(BAR_HALF)));
        Direction facing = inward(BAR_MIDDLE);
        Direction along = facing.getClockWise();
        BlockState counter = SkylinersRegistry.BAR_COUNTER.get().defaultBlockState().setValue(BarCounterBlock.FACING, facing);
        for (int step = -reach; step <= reach; step++) {
            BlockPos at = middle.relative(along, step);
            if (put(at.getX(), y, at.getZ(), counter) && (step + reach) % 2 == 0) {
                put(at.getX() + facing.getStepX(), y, at.getZ() + facing.getStepZ(), SkylinersRegistry.BAR_STOOL.get().defaultBlockState());
            }
        }
        BlockState tap = SkylinersRegistry.DRINK_TAP.get().defaultBlockState().setValue(DrinkTapBlock.FACING, facing);
        for (int side : new int[]{-1, 1}) {
            BlockPos at = middle.relative(along, side * (reach + 1) / 2);
            if (layout.stateAt(at.getX(), y, at.getZ()).is(SkylinersRegistry.BAR_COUNTER.get())) {
                put(at.getX(), y + 1, at.getZ(), tap);
            }
        }
        BlockPos behind = middle.relative(facing.getOpposite());
        if (layout.stateAt(middle.getX(), y, middle.getZ()).is(SkylinersRegistry.BAR_COUNTER.get())) {
            bartender(behind, facing);
        }
        backBar(behind, along, reach + 1, facing);
    }

    private void backBar(BlockPos behind, Direction along, int reach, Direction facing) {
        BlockState shelf = SkylinersRegistry.BACK_BAR.get().defaultBlockState().setValue(DisplayShelfBlock.FACING, facing);
        for (int step = -reach; step <= reach; step++) {
            BlockPos at = behind.relative(along, step);
            if (step != 0 && put(at.getX(), at.getY(), at.getZ(), shelf.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.CABINET))) {
                stack(at.getX(), at.getY() + 1, at.getZ(), shelf.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.SHELVES), BACK_BAR_SHELVES);
            }
        }
    }

    private void highTables(int y) {
        double out = wall() - TABLE_IN;
        for (double round : TABLE_ROUNDS) {
            int x = across(out, round);
            int z = along(out, round);
            if (put(x, y, z, SkylinersRegistry.COCKTAIL_TABLE.get().defaultBlockState())) {
                stools(x, y, z);
            }
        }
    }

    private void stools(int x, int y, int z) {
        int stood = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (stood < TABLE_STOOLS && put(x + side.getStepX(), y, z + side.getStepZ(), SkylinersRegistry.BAR_STOOL.get().defaultBlockState())) {
                stood++;
            }
        }
    }

    private void signs() {
        for (int sign = 0; sign < SIGN_ROUNDS.length; sign++) {
            int y = floor() + SIGN_UPS[sign];
            SkinMount mount = y < top() ? SkinMount.find(layout, SIGN_ROUNDS[sign], y, 1, inward(SIGN_ROUNDS[sign])) : null;
            if (mount != null) {
                layout.set(mount.at().getX(), y, mount.at().getZ(), SkylinersRegistry.NEON_SIGN.get().defaultBlockState()
                    .setValue(NeonSignBlock.FACING, mount.facing()).setValue(NeonSignBlock.DESIGN, SIGNS[sign]));
            }
        }
    }

    private void bartender(BlockPos at, Direction facing) {
        int x = at.getX();
        int y = at.getY();
        int z = at.getZ();
        boolean room = inRoom(x, y, z, 0) && layout.isOpen(x, y, z) && layout.isOpen(x, y + 1, z);
        if (room && offTheWays(x, z, 0)) {
            BlockState lower = RobotBartenderBlock.lower(SkylinersRegistry.ROBOT_BARTENDER.get(), facing);
            layout.set(x, y, z, lower);
            layout.set(x, y + 1, z, RobotBartenderBlock.upper(lower));
        }
    }

    private void booth(RocketQuarter quarter, int y, RandomSource random) {
        int table = RocketQuarter.INNER;
        if (!put(quarter.x(table), y, quarter.z(table), SkylinersRegistry.LOUNGE_TABLE.get().defaultBlockState())) {
            return;
        }
        Direction side = quarter.side();
        Direction end = quarter.end();
        seat(quarter.x(table - 1), y, quarter.z(table), side, BOOTH[random.nextInt(BOOTH.length)]);
        seat(quarter.x(table + 1), y, quarter.z(table), side.getOpposite(), BOOTH[random.nextInt(BOOTH.length)]);
        seat(quarter.x(table), y, quarter.z(table - 1), end, BOOTH[random.nextInt(BOOTH.length)]);
        seat(quarter.x(table), y, quarter.z(table + 1), end.getOpposite(), BOOTH[random.nextInt(BOOTH.length)]);
    }

    private void coats(int y) {
        List<BlockPos> run = run(y, wall() - SPEAKERS_IN, COATS_FROM, COATS_TO);
        for (BlockPos at : run) {
            crewLocker(at.getX(), y, at.getZ(), facingOff(run, at));
        }
    }

    private void deck(BlockPos deck) {
        if (!put(deck.getX(), deck.getY(), deck.getZ(), SkylinersRegistry.TECHNO_DECK.get().defaultBlockState().setValue(TechnoDeckBlock.FACING, Direction.NORTH))) {
            return;
        }
        int reach = (int) Math.ceil(wall());
        BlockPos from = new BlockPos(-reach, floor() + 1, -reach).subtract(deck);
        BlockPos to = new BlockPos(reach, top(), reach).subtract(deck);
        layout.fit(deck, (blockEntity, rotation) -> {
            if (blockEntity instanceof TechnoDeckBlockEntity techno) {
                techno.room(from.rotate(rotation), to.rotate(rotation));
            }
        });
    }
}
