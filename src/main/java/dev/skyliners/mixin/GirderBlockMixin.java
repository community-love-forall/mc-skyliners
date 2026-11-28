package dev.skyliners.mixin;

import com.simibubi.create.content.decoration.girder.GirderBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GirderBlock.class)
abstract class GirderBlockMixin {
    @Inject(method = "rotate", at = @At("HEAD"), cancellable = true)
    private void skyliners$turnBeams(BlockState state, Rotation rotation, CallbackInfoReturnable<BlockState> info) {
        Direction.Axis axis = state.getValue(GirderBlock.AXIS);
        BlockState turned = state.setValue(GirderBlock.AXIS, rotation.rotate(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)).getAxis());
        if (rotation.rotate(Direction.EAST).getAxis() == Direction.Axis.X) {
            info.setReturnValue(turned);
            return;
        }
        info.setReturnValue(turned.setValue(GirderBlock.X, state.getValue(GirderBlock.Z)).setValue(GirderBlock.Z, state.getValue(GirderBlock.X)));
    }
}
