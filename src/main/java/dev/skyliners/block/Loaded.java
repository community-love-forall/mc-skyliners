package dev.skyliners.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class Loaded<T extends BlockEntity> {
    private final Class<T> type;
    private final boolean onClients;
    private final Map<Level, Set<BlockPos>> positions = new WeakHashMap<>();

    public Loaded(Class<T> type) {
        this(type, false);
    }

    public Loaded(Class<T> type, boolean onClients) {
        this.type = type;
        this.onClients = onClients;
    }

    public void add(T blockEntity) {
        Level level = blockEntity.getLevel();
        if (level instanceof ServerLevel || level != null && onClients) {
            positions.computeIfAbsent(level, ignored -> new HashSet<>()).add(blockEntity.getBlockPos().immutable());
        }
    }

    public void remove(T blockEntity) {
        Set<BlockPos> loaded = blockEntity.getLevel() == null ? null : positions.get(blockEntity.getLevel());
        if (loaded != null) {
            loaded.remove(blockEntity.getBlockPos());
        }
    }

    public boolean anyNear(Level level, BlockPos low, BlockPos high, int reach) {
        Set<BlockPos> loaded = positions.get(level);
        if (loaded == null) {
            return false;
        }
        for (BlockPos at : loaded) {
            boolean near = at.getX() >= low.getX() - reach && at.getX() <= high.getX() + reach
                && at.getY() >= low.getY() - reach && at.getY() <= high.getY() + reach
                && at.getZ() >= low.getZ() - reach && at.getZ() <= high.getZ() + reach;
            if (near) {
                return true;
            }
        }
        return false;
    }

    public boolean any(Level level, Predicate<T> test) {
        Set<BlockPos> loaded = positions.get(level);
        if (loaded == null) {
            return false;
        }
        for (BlockPos pos : loaded) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (type.isInstance(blockEntity) && !blockEntity.isRemoved() && test.test(type.cast(blockEntity))) {
                return true;
            }
        }
        return false;
    }

    public List<T> in(Level level) {
        Set<BlockPos> loaded = positions.get(level);
        if (loaded == null) {
            return List.of();
        }
        List<T> found = new ArrayList<>();
        for (BlockPos pos : loaded) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (type.isInstance(blockEntity) && !blockEntity.isRemoved()) {
                found.add(type.cast(blockEntity));
            }
        }
        return found;
    }
}
