package dev.skyliners.mixin;

import dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelHeatMapManager.class, remap = false)
abstract class SubLevelHeatMapManagerMixin {
    @Shadow
    @Final
    private Long2IntOpenHashMap subLevelSplits;

    @Shadow
    private boolean heatMapContains(BlockPos pos) {
        throw new AssertionError();
    }

    @Shadow
    private boolean isSolidAt(BlockPos pos) {
        throw new AssertionError();
    }

    @Inject(method = "split", at = @At("HEAD"), require = 1)
    private void skyliners$keepWhatIsAttached(CallbackInfo info) {
        subLevelSplits.keySet().removeIf((long packed) -> skyliners$stillAttachedOrGone(BlockPos.of(packed)));
    }

    @Unique
    private boolean skyliners$stillAttachedOrGone(BlockPos pos) {
        return heatMapContains(pos) || !isSolidAt(pos);
    }
}
