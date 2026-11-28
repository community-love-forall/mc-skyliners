package dev.skyliners.compat;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import dev.skyliners.SkylinersConfig;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class PhysicsAssembler {
    private PhysicsAssembler() {
    }

    public static boolean is(BlockState state) {
        ResourceLocation id = ResourceLocation.tryParse(SkylinersConfig.ASSEMBLER_BLOCK.get());
        return id != null && !state.isAir() && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    @Nullable
    public static Component assemble(ServerLevel level, BlockPos at, ServerPlayer player) {
        DeployerFakePlayer deployer = new DeployerFakePlayer(level, player.getUUID());
        level.getBlockState(at).useWithoutItem(level, deployer, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        if (!is(level.getBlockState(at))) {
            return null;
        }
        AssemblyException reason = level.getBlockEntity(at) instanceof IDisplayAssemblyExceptions shown ? shown.getLastAssemblyException() : null;
        return reason != null ? reason.component : Component.translatable("message.skyliners.autopilot.assembly_unknown");
    }
}
