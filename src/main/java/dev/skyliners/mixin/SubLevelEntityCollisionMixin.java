package dev.skyliners.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import dev.skyliners.block.PictureBoardBlockEntity;
import dev.skyliners.exterior.SatelliteDishBlockEntity;
import dev.skyliners.turret.LaserCannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
abstract class SubLevelEntityCollisionMixin {
    @WrapOperation(method = "collide", require = 1, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/BlockPos;betweenClosed(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;"))
    private static Iterable<BlockPos> skyliners$reachPastBlocks(BlockPos low, BlockPos high,
        Operation<Iterable<BlockPos>> original, @Local(argsOnly = true) Entity entity) {
        int reach = Math.max(LaserCannonBlockEntity.reaches(entity.level(), low, high) ? LaserCannonBlockEntity.REACH_BLOCKS : 0,
            SatelliteDishBlockEntity.reaches(entity.level(), low, high) ? SatelliteDishBlockEntity.REACH_BLOCKS : 0);
        if (reach < PictureBoardBlockEntity.SCREENS_REACH && PictureBoardBlockEntity.screensNear(entity.level(), low, high)) {
            reach = PictureBoardBlockEntity.SCREENS_REACH;
        }
        return original.call(low.offset(-reach, -reach, -reach), high.offset(reach, reach, reach));
    }
}
