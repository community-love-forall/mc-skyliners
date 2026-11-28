package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class EngineRepeaterBlockEntity extends BlockEntity {
    private static final Loaded<EngineRepeaterBlockEntity> LOADED = new Loaded<>(EngineRepeaterBlockEntity.class);
    private static final int CREW_ANSWERS_BY_HAND = 60;
    private static final int CREW_ANSWERS_AUTOPILOT = 8;
    private static final int RING_EVERY = 20;
    private static final double RING_MARGIN = 0.05;
    private static final float BELL_VOLUME = 3;

    private int engine = -1;
    private long ordered;
    private int crewAnswers = CREW_ANSWERS_BY_HAND;

    public EngineRepeaterBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ENGINE_REPEATER_ENTITY.get(), pos, state);
    }

    public void standBy(int engine) {
        this.engine = engine;
        setChanged();
    }

    @Nullable
    public static EngineRepeaterBlockEntity standingBy(Level level, BoundingBox frame, int engine) {
        for (EngineRepeaterBlockEntity repeater : LOADED.in(level)) {
            if (repeater.engine == engine && frame.isInside(repeater.getBlockPos())) {
                return repeater;
            }
        }
        return null;
    }

    public boolean ask(double thrust, boolean byHand) {
        BlockState state = getBlockState();
        TelegraphBlock.Order now = state.getValue(EngineRepeaterBlock.ORDER);
        TelegraphBlock.Order nearest = TelegraphBlock.Order.nearest(thrust);
        if (level != null && Math.abs(thrust - nearest.thrust) + RING_MARGIN < Math.abs(thrust - now.thrust)) {
            level.setBlock(worldPosition, state.setValue(EngineRepeaterBlock.ORDER, nearest).setValue(EngineRepeaterBlock.ANSWERED, false), Block.UPDATE_ALL);
            ordered = level.getGameTime();
            crewAnswers = byHand ? CREW_ANSWERS_BY_HAND : CREW_ANSWERS_AUTOPILOT;
            ring(level, worldPosition, nearest);
            setChanged();
            return false;
        }
        return state.getValue(EngineRepeaterBlock.ANSWERED);
    }

    void serverTick(ServerLevel level) {
        BlockState state = getBlockState();
        if (state.getValue(EngineRepeaterBlock.ANSWERED)) {
            return;
        }
        long waited = level.getGameTime() - ordered;
        if (waited >= crewAnswers || waited < 0) {
            EngineRepeaterBlock.answer(level, worldPosition, state);
        } else if (waited > 0 && waited % RING_EVERY == 0) {
            ring(level, worldPosition, state.getValue(EngineRepeaterBlock.ORDER));
        }
    }

    static void ring(Level level, BlockPos pos, TelegraphBlock.Order order) {
        level.playSound(null, pos, SkylinersRegistry.TELEGRAPH_RING.get(), SoundSource.BLOCKS, BELL_VOLUME, 0.9F + 0.04F * order.ordinal());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Engine", engine);
        tag.putLong("Ordered", ordered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        engine = tag.contains("Engine") ? tag.getInt("Engine") : -1;
        ordered = tag.getLong("Ordered");
    }
}
