package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.LegBayBlockEntity;
import dev.skyliners.block.Relays;
import dev.skyliners.block.RetractableLegBlockEntity;
import dev.skyliners.block.Turning;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

final class FreighterLegs {
    private static final double RAISE_HEIGHT = 16;
    private static final double LOWER_HEIGHT = 12;
    private static final double LOOK_AHEAD = (double) LegBayBlockEntity.LOWER_TICKS / SharedConstants.TICKS_PER_SECOND + 1;
    private static final double REACH_FROM = 4;
    private static final double REACH_UNTIL = 1;

    private List<BlockPos> bays = List.of();

    void configure(List<BlockPos> bays) {
        this.bays = List.copyOf(bays);
    }

    void turn(Rotation turn) {
        bays = Turning.turn(bays, turn);
    }

    void tick(ServerLevel level, BlockPos origin, AutopilotBlockEntity.Phase phase, double feetOverGround, double climb) {
        if (bays.isEmpty()) {
            return;
        }
        double soon = feetOverGround + Math.min(0, climb) * LOOK_AHEAD;
        boolean flying = phase == AutopilotBlockEntity.Phase.CLIMB || phase == AutopilotBlockEntity.Phase.CRUISE;
        boolean low = feetOverGround < LOWER_HEIGHT || feetOverGround < RAISE_HEIGHT && soon < LOWER_HEIGHT;
        if (!flying || low) {
            legs(level, origin).forEach(leg -> leg.lower(level));
        } else if (feetOverGround > RAISE_HEIGHT && soon > LOWER_HEIGHT && SkylinersConfig.FREIGHTER_RETRACTING_LEGS.get()) {
            legs(level, origin).forEach(leg -> leg.raise(level));
        }
        if (feetOverGround > REACH_FROM) {
            legs(level, origin).forEach(leg -> leg.reachTo(0));
        } else if (phase == AutopilotBlockEntity.Phase.LAND && feetOverGround > REACH_UNTIL) {
            reachGround(level, origin);
        }
    }

    private void reachGround(ServerLevel level, BlockPos origin) {
        List<LegBayBlockEntity> legs = legs(level, origin);
        int highest = legs.stream().mapToInt(leg -> leg.groundUnder(level)).max().orElse(0);
        legs.forEach(leg -> leg.reachTo(highest - leg.groundUnder(level)));
    }

    boolean down(Level level, BlockPos origin) {
        return legs(level, origin).stream().allMatch(leg -> leg.motion() == RetractableLegBlockEntity.Motion.DOWN);
    }

    @Nullable
    RetractableLegBlockEntity.Motion motion(Level level, BlockPos origin) {
        List<LegBayBlockEntity> legs = legs(level, origin);
        if (legs.isEmpty()) {
            return null;
        }
        RetractableLegBlockEntity.Motion first = legs.get(0).motion();
        return legs.stream().allMatch(leg -> leg.motion() == first) ? first : null;
    }

    int count() {
        return bays.size();
    }

    private List<LegBayBlockEntity> legs(Level level, BlockPos origin) {
        List<LegBayBlockEntity> legs = new ArrayList<>();
        for (BlockPos bay : bays) {
            if (level.getBlockEntity(origin.offset(bay)) instanceof LegBayBlockEntity leg) {
                legs.add(leg);
            }
        }
        return legs;
    }

    void save(CompoundTag tag) {
        tag.put("LegBays", Relays.write(bays));
    }

    void load(CompoundTag tag, Rotation turn) {
        bays = Turning.turn(Relays.read(tag.getList("LegBays", Tag.TAG_INT_ARRAY)), turn);
    }
}
