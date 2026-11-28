package dev.skyliners.block;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.entity.CraneHook;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CraneWinchBlockEntity extends BlockEntity {
    private static final int RATCHET_TICKS = 5;
    private static final float RATCHET_VOLUME = 0.6F;
    private static final int HOOK_MISSING = 100;

    @Nullable
    private UUID hook;
    @Nullable
    private UUID operator;
    private int missing;

    public CraneWinchBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.CRANE_WINCH_ENTITY.get(), pos, state);
    }

    void workedBy(Player player) {
        operator = player.getUUID();
        setChanged();
    }

    @Nullable
    public ServerPlayer operator(ServerLevel level) {
        return operator == null ? null : level.getServer().getPlayerList().getPlayer(operator);
    }

    void tick(ServerLevel level) {
        if (!SkylinersConfig.SKY_CRANE.get()) {
            return;
        }
        int notch = getBlockState().getValue(CraneWinchBlock.NOTCH);
        CraneHook held = hook(level);
        if (held == null) {
            missing++;
            if (notch == CraneWinchBlock.LOWER && (hook == null || missing > HOOK_MISSING)) {
                hang(level);
            }
            return;
        }
        missing = 0;
        if (held.hold(level, worldPosition, CraneHook.winchOut(level, worldPosition), notch)) {
            level.setBlock(worldPosition, getBlockState().setValue(CraneWinchBlock.NOTCH, CraneWinchBlock.HOLD), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, 1.0F);
        } else if (notch != CraneWinchBlock.HOLD && level.getGameTime() % RATCHET_TICKS == 0) {
            level.playSound(null, worldPosition, SkylinersRegistry.CRANE_RATCHET.get(), SoundSource.BLOCKS, RATCHET_VOLUME, 1.0F);
        }
    }

    @Nullable
    private CraneHook hook(ServerLevel level) {
        Entity found = hook == null ? null : level.getEntity(hook);
        return found instanceof CraneHook crane && !crane.isRemoved() ? crane : null;
    }

    private void hang(ServerLevel level) {
        CraneHook hung = CraneHook.hungOn(level, worldPosition, CraneHook.winchOut(level, worldPosition));
        level.addFreshEntity(hung);
        hook = hung.getUUID();
        missing = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (hook != null) {
            tag.putUUID("Hook", hook);
        }
        if (operator != null) {
            tag.putUUID("Operator", operator);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hook = tag.hasUUID("Hook") ? tag.getUUID("Hook") : null;
        operator = tag.hasUUID("Operator") ? tag.getUUID("Operator") : null;
    }
}
