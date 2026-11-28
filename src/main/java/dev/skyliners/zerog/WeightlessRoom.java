package dev.skyliners.zerog;

import dev.skyliners.block.LedPanelBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record WeightlessRoom(BoundingBox box, @Nullable LedPanelBlockEntity.Wedge wedge, double inner) {
    public boolean contains(BlockPos pos) {
        if (!box.isInside(pos)) {
            return false;
        }
        if (wedge == null) {
            return true;
        }
        double out = Math.hypot(pos.getX() - wedge.axis().getX(), pos.getZ() - wedge.axis().getZ());
        return out >= inner && wedge.contains(pos);
    }

    public boolean contains(Vec3 point) {
        return contains(BlockPos.containing(point));
    }

    public AABB bounds() {
        return AABB.of(box);
    }

    public Vec3 middle() {
        return bounds().getCenter();
    }
}
