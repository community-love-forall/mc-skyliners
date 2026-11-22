package dev.skyliners.compat.blockpilot;

import dev.skyliners.airframe.FlankScreen;
import dev.skyliners.airframe.Layout;
import dev.skyliners.airframe.ZeppelinSize;
import dev.skyliners.block.FlankScreenBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * How a zeppelin's flank screens sit on her, looked for in her layout before she is built, as the
 * {@code skyliners:flankscreens} query asks (see {@link FlankScreen}): what of her stands out through a screen, drawn
 * half in front of its picture and half behind it, and where a screen is not solid, so a player pressing against it
 * would pass into its picture. The screens are a cylinder round the hull's axis, which runs through the middles of the
 * blocks across it and along the top of the row under it, so a block spans half a block either side of its place
 * across and its whole row up.
 */
final class ScreenContact {
    /**
     * How near a screen a block's outline may come before it stands through it, and how far behind the picture a
     * screen has to be solid, in blocks: a player pressed against it is held within that of the picture.
     */
    private static final double TOUCHING = 0.05;
    private static final double BEHIND = 0.2;
    /** How far apart the places looked at for solid behind a screen are, along it and round it, in blocks. */
    private static final double STEP = 0.25;
    /** How far in from a screen's edges the places looked at stay, in blocks: its blocks are laid by their middles. */
    private static final double EDGE = 0.5;

    /** A block standing through a screen, where it stands in the layout and what it is. */
    record Through(BlockPos at, BlockState state) {
    }

    /** What stands through the screens, the blocks where they are open, and how many places behind them were tried. */
    record Findings(List<Through> through, List<BlockPos> open, int tried) {
    }

    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final Map<BlockState, VoxelShape> collisions = new HashMap<>();
    private final FlankScreen place;
    private final int axis;

    private ScreenContact(Layout layout, ZeppelinSize size) {
        layout.inOrder(this::take);
        place = FlankScreen.of(size);
        axis = size.axis();
    }

    /** How the screens sit on a zeppelin laid out at a size. */
    static Findings of(Layout layout, ZeppelinSize size) {
        ScreenContact contact = new ScreenContact(layout, size);
        List<BlockPos> open = new ArrayList<>();
        int tried = contact.openPlaces(open);
        return new Findings(contact.through(), open, tried);
    }

    private void take(BlockPos at, BlockState state) {
        if (!state.isAir()) {
            blocks.put(at.immutable(), state);
        }
    }

    /** The blocks but the screens' own whose outlines reach out to a screen where it is drawn. */
    private List<Through> through() {
        List<Through> found = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> block : blocks.entrySet()) {
            if (!(block.getValue().getBlock() instanceof FlankScreenBlock) && reaches(block.getKey(), outline(block.getValue()))) {
                found.add(new Through(block.getKey(), block.getValue()));
            }
        }
        return found;
    }

    /** Whether a corner of a block's outline lies under a screen and out as far as it. */
    private boolean reaches(BlockPos at, VoxelShape outline) {
        for (AABB box : outline.toAabbs()) {
            for (int corner = 0; corner < 8; corner++) {
                if (cornerReaches(at, box, corner)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether a corner of a box of a block's outline ({@code x + 2y + 4z}) lies under a screen and out to it. */
    private boolean cornerReaches(BlockPos at, AABB box, int corner) {
        double x = at.getX() - 0.5 + ((corner & 1) == 0 ? box.minX : box.maxX);
        double up = at.getY() - axis + ((corner & 2) == 0 ? box.minY : box.maxY);
        double along = at.getZ() + ((corner & 4) == 0 ? box.minZ : box.maxZ);
        return place.covers(along, x, up) && Math.hypot(x, up) > place.radius() - TOUCHING;
    }

    /**
     * The places just behind the screens, on both flanks, that nothing is solid at, each the block it lies in, into a
     * list; how many places were looked at.
     */
    private int openPlaces(List<BlockPos> open) {
        int tried = 0;
        double radius = place.radius() - BEHIND;
        for (double along = place.front() + 0.5 + EDGE; along <= place.front() + 0.5 + place.length() - EDGE; along += STEP) {
            for (double round = place.top() + EDGE; round <= place.bottom() - EDGE; round += STEP) {
                double angle = round / place.radius();
                tried += 2;
                lookAt(-radius * Math.cos(angle), -radius * Math.sin(angle), along, open);
                lookAt(radius * Math.cos(angle), -radius * Math.sin(angle), along, open);
            }
        }
        return tried;
    }

    /** Puts the block a place lies in into the list where nothing is solid at it there or beside it. */
    private void lookAt(double x, double up, double along, List<BlockPos> open) {
        BlockPos at = new BlockPos((int) Math.floor(x + 0.5), (int) Math.floor(axis + up), (int) Math.floor(along));
        double inX = x + 0.5 - at.getX();
        double inY = axis + up - at.getY();
        double inZ = along - at.getZ();
        if (!solid(at, inX, inY, inZ)) {
            open.add(at);
        }
    }

    /**
     * Whether a place in a block, in its own frame, is within the collision shape of that block or of one beside it,
     * which may reach into it, as the screens' own do.
     */
    private boolean solid(BlockPos at, double x, double y, double z) {
        if (within(blocks.get(at), x, y, z)) {
            return true;
        }
        for (Direction side : Direction.values()) {
            BlockPos beside = at.relative(side);
            if (within(blocks.get(beside), x - side.getStepX(), y - side.getStepY(), z - side.getStepZ())) {
                return true;
            }
        }
        return false;
    }

    private boolean within(BlockState state, double x, double y, double z) {
        if (state == null) {
            return false;
        }
        for (AABB box : collisions.computeIfAbsent(state, ScreenContact::collision).toAabbs()) {
            if (box.contains(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** A state's outline, asked for away from any level; none for one that cannot be asked so. */
    private static VoxelShape outline(BlockState state) {
        try {
            return state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } catch (RuntimeException unaskable) {
            return Shapes.empty();
        }
    }

    /** A state's collision shape, asked for away from any level; none for one that cannot be asked so. */
    private static VoxelShape collision(BlockState state) {
        try {
            return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } catch (RuntimeException unaskable) {
            return Shapes.empty();
        }
    }
}
