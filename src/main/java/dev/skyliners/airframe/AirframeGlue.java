package dev.skyliners.airframe;

import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.skyliners.Skyliners;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

public final class AirframeGlue {
    private static final String TAG = Skyliners.MOD_ID + "_airframe_glue_";
    private static final int REACH_ACROSS = 200;
    private static final int REACH_UP = 64;

    private AirframeGlue() {
    }

    static SuperGlueEntity hers(SuperGlueEntity glue, @Nullable BlockPos autopilot) {
        if (autopilot != null) {
            glue.addTag(tag(autopilot));
        }
        return glue;
    }

    private static String tag(BlockPos autopilot) {
        return TAG + autopilot.asLong();
    }

    public static void sweep(ServerLevel level, BlockPos assembler, BlockPos autopilot) {
        String tag = tag(autopilot);
        AABB round = new AABB(assembler).inflate(REACH_ACROSS, REACH_UP, REACH_ACROSS);
        level.getEntitiesOfClass(SuperGlueEntity.class, round, glue -> glue.getTags().contains(tag)).forEach(SuperGlueEntity::discard);
    }
}
