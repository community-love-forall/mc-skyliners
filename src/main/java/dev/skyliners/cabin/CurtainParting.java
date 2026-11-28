package dev.skyliners.cabin;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.CurtainBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class CurtainParting {
    private static final int REACH = 1;
    private static final int SHUTS_AFTER = 30;
    private static final int SWISH_APART = 10;

    private static final Map<Level, Parted> PARTED = new WeakHashMap<>();

    private static final class Parted {
        final Map<BlockPos, Long> lastInside = new HashMap<>();
        long lastSwish = -SWISH_APART;
    }

    private CurtainParting() {
    }

    public static void walkedInto(ServerLevel level, BlockPos pos, BlockState state) {
        if (!SkylinersConfig.CURTAINS_PART.get()) {
            return;
        }
        Parted parted = PARTED.computeIfAbsent(level, parting -> new Parted());
        if (!state.getValue(CurtainBlock.OPEN) || parted.lastInside.containsKey(pos)) {
            part(level, parted, pos);
        }
    }

    private static void part(ServerLevel level, Parted parted, BlockPos pos) {
        long now = level.getGameTime();
        List<BlockPos> shut = new ArrayList<>();
        for (BlockPos at : CurtainBlock.columnsAround(level, pos, REACH)) {
            if (isOpen(level, at)) {
                parted.lastInside.computeIfPresent(at, (piece, last) -> now);
            } else {
                parted.lastInside.put(at, now);
                shut.add(at);
            }
        }
        draw(level, parted, shut, true);
    }

    public static void forget(ServerLevel level, Iterable<BlockPos> pieces) {
        Parted parted = PARTED.get(level);
        if (parted != null) {
            pieces.forEach(parted.lastInside::remove);
        }
    }

    public static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && PARTED.containsKey(level)) {
            shutWhatIsDue(level, PARTED.get(level));
        }
    }

    private static void shutWhatIsDue(ServerLevel level, Parted parted) {
        long now = level.getGameTime();
        List<BlockPos> due = parted.lastInside.entrySet().stream().filter(held -> now - held.getValue() >= SHUTS_AFTER)
            .map(Map.Entry::getKey).toList();
        due.forEach(parted.lastInside::remove);
        draw(level, parted, due.stream().filter(at -> level.isLoaded(at) && isOpen(level, at)).toList(), false);
    }

    private static boolean isOpen(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return CurtainBlock.isCurtain(state) && state.getValue(CurtainBlock.OPEN);
    }

    private static void draw(ServerLevel level, Parted parted, List<BlockPos> pieces, boolean open) {
        if (pieces.isEmpty()) {
            return;
        }
        CurtainBlock.draw(level, pieces, open);
        long now = level.getGameTime();
        if (now - parted.lastSwish >= SWISH_APART) {
            parted.lastSwish = now;
            CurtainBlock.swish(level, pieces.get(0));
        }
    }
}
