package dev.skyliners.airframe;

import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.AutopilotBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class AirframeBuild {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<ServerLevel, List<AirframeBuild>> ACTIVE = new IdentityHashMap<>();
    private static final int GLUE_ACROSS = 24;
    private static final int GLUE_UP = 16;

    private final long[] positions;
    private final BlockState[] states;
    private final Map<BlockPos, Fitting> fittings;
    private final Rotation rotation;
    private final boolean glued;
    private final String building;
    private final String built;
    @Nullable
    private final UUID builder;
    private int next;

    private AirframeBuild(Placement placement, @Nullable UUID builder) {
        this.positions = placement.positions();
        this.states = placement.states();
        this.fittings = placement.fittings();
        this.rotation = placement.rotation();
        this.glued = placement.glued();
        this.building = placement.building();
        this.built = placement.built();
        this.builder = builder;
    }

    public record Placement(
        long[] positions, BlockState[] states, Map<BlockPos, Fitting> fittings, Rotation rotation, boolean glued, String building, String built,
        int blocked, BlockPos firstBlocked, int top
    ) {
        public static Placement of(ServerLevel level, Layout layout, BlockPos nose, Direction along) {
            Rotation rotation = switch (along) {
                case WEST -> Rotation.CLOCKWISE_90;
                case NORTH -> Rotation.CLOCKWISE_180;
                case EAST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
            Laying laying = new Laying(level, layout, nose, rotation);
            layout.inOrder(laying::add);
            Map<BlockPos, Fitting> fittings = new HashMap<>();
            layout.fittings().forEach((pos, fitting) -> fittings.put(nose.offset(pos.rotate(rotation)), fitting));
            return new Placement(Arrays.copyOf(laying.positions, laying.count), Arrays.copyOf(laying.states, laying.count), fittings, rotation,
                layout.glued(), layout.message("building"), layout.message("built"), laying.blocked, laying.firstBlocked, laying.top);
        }
    }

    private static final class Laying {
        private final ServerLevel level;
        private final Layout layout;
        private final BlockPos nose;
        private final Rotation rotation;
        private final long[] positions;
        private final BlockState[] states;
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        private int count;
        private int blocked;
        @Nullable
        private BlockPos firstBlocked;
        private int top = Integer.MIN_VALUE;

        Laying(ServerLevel level, Layout layout, BlockPos nose, Rotation rotation) {
            this.level = level;
            this.layout = layout;
            this.nose = nose;
            this.rotation = rotation;
            this.positions = new long[layout.size()];
            this.states = new BlockState[layout.size()];
        }

        void add(BlockPos cell, BlockState state) {
            BlockPos turned = cell.rotate(rotation);
            at.set(nose.getX() + turned.getX(), nose.getY() + turned.getY(), nose.getZ() + turned.getZ());
            positions[count] = at.asLong();
            states[count] = turned(at, state);
            count++;
            top = Math.max(top, at.getY());
            if (!level.isInWorldBounds(at) || layout.intoTheGround(cell)) {
                return;
            }
            BlockState there = level.getBlockState(at);
            if (!there.isAir() && !there.canBeReplaced()) {
                blocked++;
                if (firstBlocked == null) {
                    firstBlocked = at.immutable();
                }
            }
        }

        private BlockState turned(BlockPos pos, BlockState state) {
            BlockState turned = state.rotate(level, pos, rotation);
            if (turned != state || !state.hasProperty(DirectionalBlock.FACING)) {
                return turned;
            }
            return state.setValue(DirectionalBlock.FACING, rotation.rotate(state.getValue(DirectionalBlock.FACING)));
        }
    }

    public static boolean isRunning(ServerLevel level) {
        List<AirframeBuild> builds = ACTIVE.get(level);
        return builds != null && !builds.isEmpty();
    }

    public static void start(ServerLevel level, Placement placement, @Nullable ServerPlayer builder) {
        ACTIVE.computeIfAbsent(level, ignored -> new ArrayList<>())
            .add(new AirframeBuild(placement, builder != null ? builder.getUUID() : null));
    }

    public static void tick(ServerLevel level) {
        List<AirframeBuild> builds = ACTIVE.get(level);
        if (builds != null) {
            builds.removeIf(build -> build.step(level));
        }
    }

    public static void drop(ServerLevel level) {
        ACTIVE.remove(level);
    }

    private void glue(ServerLevel level) {
        BlockPos min = null;
        BlockPos max = null;
        for (int i = 0; i < positions.length; i++) {
            if (!states[i].isAir()) {
                BlockPos pos = BlockPos.of(positions[i]);
                min = min == null ? pos : BlockPos.min(min, pos);
                max = max == null ? pos : BlockPos.max(max, pos);
            }
        }
        if (min == null) {
            return;
        }
        BlockPos autopilot = autopilot();
        Set<BlockPos> stretches = new HashSet<>();
        for (int i = 0; i < positions.length; i++) {
            if (!states[i].isAir()) {
                BlockPos pos = BlockPos.of(positions[i]).subtract(min);
                addStretchesOver(pos, stretches);
            }
        }
        for (BlockPos stretch : stretches) {
            BlockPos from = min.offset(stretch.getX() * (GLUE_ACROSS - 1), stretch.getY() * (GLUE_UP - 1), stretch.getZ() * (GLUE_ACROSS - 1));
            BlockPos to = BlockPos.min(max, from.offset(GLUE_ACROSS - 1, GLUE_UP - 1, GLUE_ACROSS - 1));
            level.addFreshEntity(AirframeGlue.hers(new SuperGlueEntity(level, AABB.encapsulatingFullBlocks(from, to)), autopilot));
        }
    }

    private static void addStretchesOver(BlockPos pos, Set<BlockPos> stretches) {
        for (int x : stretchesOver(pos.getX(), GLUE_ACROSS)) {
            for (int y : stretchesOver(pos.getY(), GLUE_UP)) {
                for (int z : stretchesOver(pos.getZ(), GLUE_ACROSS)) {
                    stretches.add(new BlockPos(x, y, z));
                }
            }
        }
    }

    @Nullable
    private BlockPos autopilot() {
        for (int i = 0; i < positions.length; i++) {
            if (states[i].getBlock() instanceof AutopilotBlock) {
                return BlockPos.of(positions[i]);
            }
        }
        return null;
    }

    private static int[] stretchesOver(int offset, int size) {
        int stretch = offset / (size - 1);
        return stretch > 0 && offset % (size - 1) == 0 ? new int[]{stretch - 1, stretch} : new int[]{stretch};
    }

    private boolean step(ServerLevel level) {
        int end = Math.min(positions.length, next + SkylinersConfig.BLOCKS_PER_TICK.get());
        for (; next < end; next++) {
            BlockPos pos = BlockPos.of(positions[next]);
            if (level.isInWorldBounds(pos)) {
                level.setBlock(pos, states[next], FLAGS);
                Fitting fitting = fittings.get(pos);
                BlockEntity blockEntity = fitting != null ? level.getBlockEntity(pos) : null;
                if (blockEntity != null) {
                    fitting.fit(blockEntity, rotation);
                    blockEntity.setChanged();
                    level.sendBlockUpdated(pos, blockEntity.getBlockState(), blockEntity.getBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        boolean done = next >= positions.length;
        if (done && glued) {
            glue(level);
        }
        if (builder != null && level.getPlayerByUUID(builder) instanceof ServerPlayer player) {
            if (done) {
                player.displayClientMessage(Component.translatable(built), false);
            } else if (level.getGameTime() % 10 == 0) {
                player.displayClientMessage(Component.translatable(building, (int) (100L * next / positions.length)), true);
            }
        }
        return done;
    }
}
