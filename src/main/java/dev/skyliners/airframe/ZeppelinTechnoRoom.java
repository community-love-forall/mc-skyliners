package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ClimbingRopeBlock;
import dev.skyliners.block.SpeakerBlock;
import dev.skyliners.block.TechnoDeckBlock;
import dev.skyliners.block.TechnoDeckBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinTechnoRoom implements ZeppelinPiece {
    private static final int HALF_WIDTH = 5;
    private static final int DEPTH = 7;
    private static final double MIDDLE = 169;
    private static final int LONGEST = 15;
    private static final int HATCH_FORWARD = 2;
    private static final int SPEAKER_SPACING = 3;

    private final ZeppelinLayout layout;

    ZeppelinTechnoRoom(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.TECHNO_ROOM.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        Span span = span();
        int ceiling = layout.gangwayRow() - 1;
        int floor = ceiling - DEPTH;
        if (span.back() < span.front() || !clear(span, floor, ceiling)) {
            return;
        }
        shell(span, floor, ceiling);
        BlockState black = SkylinersRegistry.DANCE_FLOOR.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-HALF_WIDTH, floor, span.front(), HALF_WIDTH, floor, span.back())) {
            layout.set(at.getX(), at.getY(), at.getZ(), black);
        }
        speakers(span, floor);
        layout.set(0, ceiling - 1, (span.front() + span.back()) / 2, SkylinersRegistry.DISCO_BALL.get().defaultBlockState());
        BlockPos deck = new BlockPos(0, floor + 1, span.front() + 1);
        layout.set(deck.getX(), deck.getY(), deck.getZ(), SkylinersRegistry.TECHNO_DECK.get().defaultBlockState().setValue(TechnoDeckBlock.FACING, Direction.SOUTH));
        BlockPos from = new BlockPos(-HALF_WIDTH, floor + 1, span.front()).subtract(deck);
        BlockPos to = new BlockPos(HALF_WIDTH, ceiling - 1, span.back()).subtract(deck);
        layout.fit(deck, (blockEntity, rotation) -> {
            if (blockEntity instanceof TechnoDeckBlockEntity techno) {
                techno.room(from.rotate(rotation), to.rotate(rotation));
            }
        });
        hatch(span, floor, ceiling);
    }

    private record Span(int front, int back) {
    }

    private Span span() {
        int middle = (int) Math.round(MIDDLE * layout.scale());
        int fore = Integer.MIN_VALUE;
        int aft = Integer.MAX_VALUE;
        for (int ring = 0; ring < ZeppelinSize.rings(); ring++) {
            int post = (int) Math.floor(layout.hullSize().ringAt(ring));
            fore = post <= middle ? Math.max(fore, post) : fore;
            aft = post > middle ? Math.min(aft, post) : aft;
        }
        int length = Math.min(LONGEST, aft - fore - 3);
        int front = Mth.clamp(middle - (length - 1) / 2, fore + 2, aft - 2 - (length - 1));
        return new Span(front, front + length - 1);
    }

    private boolean clear(Span span, int floor, int ceiling) {
        for (BlockPos at : BlockPos.betweenClosed(-HALF_WIDTH - 1, floor, span.front() - 1, HALF_WIDTH + 1, ceiling, span.back() + 1)) {
            if (!layout.isOpen(at.getX(), at.getY(), at.getZ()) || !layout.inHull(at.getX(), at.getY(), at.getZ())) {
                return false;
            }
        }
        return true;
    }

    private void shell(Span span, int floor, int ceiling) {
        BlockState wall = SkylinersRegistry.CLUB_WALL.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(-HALF_WIDTH - 1, floor, span.front() - 1, HALF_WIDTH + 1, ceiling, span.back() + 1)) {
            boolean edge = Math.abs(at.getX()) == HALF_WIDTH + 1 || at.getZ() == span.front() - 1 || at.getZ() == span.back() + 1 || at.getY() == ceiling;
            layout.set(at.getX(), at.getY(), at.getZ(), edge ? wall : Blocks.AIR.defaultBlockState());
        }
    }

    private void speakers(Span span, int floor) {
        BlockState speaker = SkylinersRegistry.SPEAKER.get().defaultBlockState();
        for (int z = span.front() + 2; z <= span.back() - 1; z += SPEAKER_SPACING) {
            for (int y = floor + 1; y <= floor + 2; y++) {
                layout.set(-HALF_WIDTH, y, z, speaker.setValue(SpeakerBlock.FACING, Direction.EAST));
                layout.set(HALF_WIDTH, y, z, speaker.setValue(SpeakerBlock.FACING, Direction.WEST));
            }
        }
    }

    private void hatch(Span span, int floor, int ceiling) {
        int z = span.back() - HATCH_FORWARD;
        layout.set(0, layout.gangwayRow(), z, SkylinersRegistry.SECRET_HATCH.get().defaultBlockState());
        for (int y = floor + 1; y <= ceiling; y++) {
            layout.set(0, y, z, SkylinersRegistry.CLIMBING_ROPE.get().defaultBlockState().setValue(ClimbingRopeBlock.UP, y < ceiling)
                .setValue(ClimbingRopeBlock.DOWN, y > floor + 1));
        }
    }
}
