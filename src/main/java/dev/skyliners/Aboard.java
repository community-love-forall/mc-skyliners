package dev.skyliners;

import dev.skyliners.compat.SableFlight;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

public final class Aboard {
    private static final double REACH_PER_SCALE = 80;
    private static final int HULL_UP = 48;
    private static final int HULL_DOWN = 32;
    public static final TagKey<Block> AIRFRAME = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "airframe"));

    private Aboard() {
    }

    public static boolean isAboard(Entity entity, BlockEntity anchor) {
        Level level = anchor.getLevel();
        if (level == null || entity.level() != level) {
            return false;
        }
        Boolean riding = SableFlight.rides(entity, anchor);
        if (riding != null) {
            return riding || !entity.isSpectator() && SableFlight.withinHull(anchor, entity.getEyePosition());
        }
        double reach = REACH_PER_SCALE * SkylinersConfig.SCALE.get();
        return entity.distanceToSqr(Vec3.atCenterOf(anchor.getBlockPos())) < reach * reach
            && insideHull(level, BlockPos.containing(entity.getEyePosition()));
    }

    public static boolean insideHull(BlockGetter level, BlockPos at) {
        return hullWithin(level, at, Direction.DOWN, HULL_DOWN) && hullWithin(level, at, Direction.UP, HULL_UP);
    }

    private static boolean hullWithin(BlockGetter level, BlockPos from, Direction way, int reach) {
        BlockPos.MutableBlockPos at = from.mutable();
        for (int i = 0; i < reach; i++) {
            if (level.getBlockState(at.move(way)).is(AIRFRAME)) {
                return true;
            }
        }
        return false;
    }

    public static List<ServerPlayer> players(BlockEntity anchor) {
        if (!(anchor.getLevel() instanceof ServerLevel level)) {
            return List.of();
        }
        return level.players().stream().filter(player -> isAboard(player, anchor)).toList();
    }
}
