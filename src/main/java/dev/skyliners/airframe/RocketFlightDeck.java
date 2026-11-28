package dev.skyliners.airframe;

import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.LedConsoleBlock;
import dev.skyliners.block.LiverySelectorBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.TailCameraDisplayBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

record RocketFlightDeck(@Nullable BlockPos head, List<Seat> pilots, List<BlockPos> flightDisplays, @Nullable BlockPos screen,
                        List<BlockPos> casing, @Nullable BlockPos ledConsole, @Nullable BlockPos cameraWing, List<Seat> jumpSeats,
                        List<Seat> launchSeats) {
    private static final int PILOTS_OUT = 2;
    private static final int PANEL_AHEAD = 2;
    private static final int CASING_OUT = PILOTS_OUT + 1;
    private static final int WING_OUT = 4;
    private static final int LEFT_WING_LENGTH = LedConsoleBlock.CONSOLE_COLUMNS;
    private static final int LEFT_WING_ROWS = LedConsoleBlock.CONSOLE_ROWS;
    private static final int RIGHT_WING_LENGTH = Math.max(LiverySelectorBlock.SELECTOR_COLUMNS, TailCameraDisplayBlock.LARGE_COLUMNS);
    private static final int RIGHT_WING_ROWS = 1 + TailCameraDisplayBlock.LARGE_ROWS;
    private static final int JUMP_OUT = 3;
    private static final int JUMP_BEHIND = 2;
    private static final int[][] LAUNCH_ROWS = {{-3, -1, 1, 3}, {-1, 1}};
    private static final int WALKWAY = 2;
    private static final int RING = RocketLayout.SHAFT + 1;
    private static final int LIFT_EXIT_X = 0;
    private static final int CALL_BUTTON_X = 1;
    private static final int LAST_ROW = -RING - 1;

    @FunctionalInterface
    interface Cells {
        boolean at(int x, int y, int z);
    }

    record Seat(BlockPos at, Direction facing, PilotSeatBlock.Stick stick) {
    }

    private enum Kind {
        ROOMY(true, -PANEL_AHEAD, 0),
        COMPACT(true, 1 - PANEL_AHEAD, 0),
        CAPSULE(false, 1, 1),
        HEAD(false, 0, -1);

        final boolean panelled;
        final int wingsBack;
        final int pilotsBack;

        Kind(boolean panelled, int wingsBack, int pilotsBack) {
            this.panelled = panelled;
            this.wingsBack = wingsBack;
            this.pilotsBack = pilotsBack;
        }
    }

    static RocketFlightDeck plan(int floor, int front, Cells open, Cells within, Cells inside) {
        Room room = new Room(floor, front, open, within, inside);
        List<Seat> launch = room.launchSeats();
        for (Kind kind : Kind.values()) {
            RocketFlightDeck deck = room.first(kind, launch);
            if (deck != null) {
                return deck;
            }
        }
        return new RocketFlightDeck(null, List.of(), List.of(), null, List.of(), null, null, List.of(), launch);
    }

    @Nullable
    BlockPos selfDestruct() {
        return ledConsole == null ? null : ledConsole.south(LEFT_WING_LENGTH);
    }

    List<Seat> seats() {
        return Stream.of(pilots, jumpSeats, launchSeats).flatMap(List::stream).toList();
    }

    private record Deck(BlockPos head, List<Seat> pilots, List<BlockPos> left, List<BlockPos> right, List<Seat> jump, List<Seat> launch) {
    }

    private record Room(int floor, int front, Cells open, Cells within, Cells inside) {
        @Nullable
        RocketFlightDeck first(Kind kind, List<Seat> launch) {
            for (int row = front; row <= LAST_ROW; row++) {
                RocketFlightDeck deck = fit(kind, row, launch);
                if (deck != null) {
                    return deck;
                }
            }
            return null;
        }

        @Nullable
        RocketFlightDeck fit(Kind kind, int row, List<Seat> launch) {
            BlockPos head = at(0, row);
            if (!free(head)) {
                return null;
            }
            if (kind.pilotsBack < 0) {
                return new RocketFlightDeck(head, List.of(), List.of(), null, List.of(), null, null, List.of(), launch);
            }
            int pilotsRow = row + kind.pilotsBack;
            List<Seat> pilots = pilots(pilotsRow);
            if (!pilots.stream().allMatch(this::fits)) {
                return null;
            }
            Deck deck = new Deck(head, pilots, wing(-WING_OUT, row + kind.wingsBack, LEFT_WING_LENGTH, LEFT_WING_ROWS),
                wing(WING_OUT, row + kind.wingsBack, RIGHT_WING_LENGTH, RIGHT_WING_ROWS), jumpSeats(pilotsRow), launch);
            return kind.panelled ? panelled(deck) : capsule(deck);
        }

        @Nullable
        private RocketFlightDeck panelled(Deck deck) {
            int panel = deck.head().getZ() - PANEL_AHEAD;
            List<BlockPos> displays = List.of(at(-PILOTS_OUT, panel), at(PILOTS_OUT, panel));
            BlockPos screen = at(-AutopilotScreenBlock.COLUMNS / 2, panel);
            boolean fits = allFree(legroom(deck.head().getZ() - 1)) && allFree(displays) && allFree(screen(screen)) && allFree(deck.left())
                && allFree(deck.right());
            if (!fits) {
                return null;
            }
            return new RocketFlightDeck(deck.head(), deck.pilots(), displays, screen, casing(panel), deck.left().getFirst(), deck.right().getFirst(),
                deck.jump(), deck.launch());
        }

        private RocketFlightDeck capsule(Deck deck) {
            BlockPos head = deck.head();
            List<BlockPos> displays = Stream.of(head.west(PILOTS_OUT), head.east(PILOTS_OUT)).filter(this::free).toList();
            BlockPos left = allFree(deck.left()) ? deck.left().getFirst() : null;
            BlockPos right = allFree(deck.right()) ? deck.right().getFirst() : null;
            return new RocketFlightDeck(head, deck.pilots(), displays, null, List.of(), left, right, deck.jump(), deck.launch());
        }

        private List<Seat> pilots(int row) {
            return List.of(new Seat(at(-PILOTS_OUT, row), Direction.NORTH, PilotSeatBlock.Stick.LEFT),
                new Seat(at(PILOTS_OUT, row), Direction.NORTH, PilotSeatBlock.Stick.RIGHT));
        }

        private List<Seat> jumpSeats(int pilotsRow) {
            int row = pilotsRow + JUMP_BEHIND;
            Stream<Seat> both = Stream.of(-JUMP_OUT, JUMP_OUT).map(x -> new Seat(at(x, row), Direction.NORTH, PilotSeatBlock.Stick.NONE));
            return both.filter(seat -> clearOfRing(seat.at()) && fits(seat) && free(ahead(seat))).toList();
        }

        List<Seat> launchSeats() {
            for (int[] across : LAUNCH_ROWS) {
                List<Seat> seats = launchRow(across);
                if (!seats.isEmpty()) {
                    return seats;
                }
            }
            return List.of();
        }

        private List<Seat> launchRow(int[] across) {
            for (int row = -front; row > RocketLayout.SHAFT + WALKWAY; row--) {
                int z = row;
                List<Seat> seats = Arrays.stream(across).mapToObj(x -> new Seat(at(x, z), Direction.SOUTH, PilotSeatBlock.Stick.NONE)).toList();
                if (seats.stream().allMatch(seat -> fits(seat) && free(ahead(seat)))) {
                    return seats;
                }
            }
            return List.of();
        }

        private List<BlockPos> casing(int panel) {
            List<BlockPos> casing = new ArrayList<>();
            Stream.of(at(-CASING_OUT, panel), at(CASING_OUT, panel)).filter(this::free).forEach(casing::add);
            int across = 1 - 2 * front;
            for (int block = 0; block < across * (panel - front); block++) {
                BlockPos at = at(block % across + front, panel - 1 - block / across);
                if (free(at)) {
                    casing.add(at);
                }
            }
            return casing;
        }

        private List<BlockPos> legroom(int row) {
            List<BlockPos> legroom = new ArrayList<>();
            for (int x = -PILOTS_OUT; x <= PILOTS_OUT; x++) {
                legroom.add(at(x, row));
            }
            return legroom;
        }

        private List<BlockPos> wing(int x, int first, int length, int rows) {
            List<BlockPos> wing = new ArrayList<>();
            for (int block = 0; block < length * rows; block++) {
                wing.add(new BlockPos(x, floor + 1 + block / length, first + block % length));
            }
            return wing;
        }

        private static List<BlockPos> screen(BlockPos first) {
            List<BlockPos> blocks = new ArrayList<>();
            for (int part = 0; part < AutopilotScreenBlock.COLUMNS * AutopilotScreenBlock.ROWS; part++) {
                blocks.add(first.offset(part % AutopilotScreenBlock.COLUMNS, part / AutopilotScreenBlock.COLUMNS, 0));
            }
            return blocks;
        }

        private boolean fits(Seat seat) {
            BlockPos back = seat.at().above();
            return free(seat.at()) && free(back) && inside.at(back.getX(), back.getY(), back.getZ());
        }

        private static BlockPos ahead(Seat seat) {
            return seat.at().relative(seat.facing());
        }

        private boolean allFree(List<BlockPos> blocks) {
            return blocks.stream().allMatch(this::free);
        }

        private boolean free(BlockPos at) {
            return open.at(at.getX(), at.getY(), at.getZ()) && within.at(at.getX(), at.getY(), at.getZ()) && !lift(at.getX(), at.getZ());
        }

        private static boolean lift(int x, int z) {
            boolean booth = Math.abs(x) <= RocketLayout.SHAFT && Math.abs(z) <= RocketLayout.SHAFT;
            return booth || z == -RING && (x == LIFT_EXIT_X || x == CALL_BUTTON_X);
        }

        private static boolean clearOfRing(BlockPos at) {
            return Math.max(Math.abs(at.getX()), Math.abs(at.getZ())) != RING;
        }

        private BlockPos at(int x, int z) {
            return new BlockPos(x, floor + 1, z);
        }
    }
}
