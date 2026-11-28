package dev.skyliners.repairs;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.Loaded;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FaultPanelBlockEntity extends BlockEntity {
    private static final Loaded<FaultPanelBlockEntity> LOADED = new Loaded<>(FaultPanelBlockEntity.class, true);
    private static final int NOISE_EVERY = 300;
    private static final int NOISE_SPREAD = 100;
    private static final float NOISE_VOLUME = 2.5F;
    private static final float BREAK_VOLUME = 3.0F;

    private long nextNoise;

    public FaultPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FAULT_PANEL_ENTITY.get(), pos, state);
    }

    public static List<FaultPanelBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public static List<FaultPanelBlockEntity> near(Level level, BlockPos pos, double reach) {
        List<FaultPanelBlockEntity> found = new ArrayList<>();
        for (FaultPanelBlockEntity panel : LOADED.in(level)) {
            if (panel.getBlockPos().closerThan(pos, reach)) {
                found.add(panel);
            }
        }
        return found;
    }

    public boolean faulty() {
        return getBlockState().getValue(FaultPanelBlock.FAULTY);
    }

    void breakDown(ServerLevel level) {
        BlockState state = getBlockState();
        if (!state.getValue(FaultPanelBlock.FAULTY) && state.getBlock() instanceof FaultPanelBlock block) {
            level.setBlock(worldPosition, state.setValue(FaultPanelBlock.FAULTY, true), Block.UPDATE_ALL);
            brokeDown(level, worldPosition, block.kind());
        }
    }

    static void brokeDown(ServerLevel level, BlockPos pos, FaultPanelBlock.Kind kind) {
        level.playSound(null, pos, noise(kind), SoundSource.BLOCKS, BREAK_VOLUME, kind == FaultPanelBlock.Kind.PANEL ? 0.8F : 0.9F);
    }

    void tick(ServerLevel level, FaultPanelBlock.Kind kind) {
        long now = level.getGameTime();
        if (now < nextNoise) {
            return;
        }
        nextNoise = now + NOISE_EVERY + level.getRandom().nextInt(NOISE_SPREAD);
        if (parked(level)) {
            return;
        }
        float pitch = 0.8F + level.getRandom().nextFloat() * 0.4F;
        level.playSound(null, worldPosition, noise(kind), SoundSource.BLOCKS, NOISE_VOLUME, pitch);
    }

    private boolean parked(Level level) {
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.FREIGHTER);
        return freighter != null && freighter.phase() == AutopilotBlockEntity.Phase.OFF;
    }

    private static SoundEvent noise(FaultPanelBlock.Kind kind) {
        return kind == FaultPanelBlock.Kind.PANEL ? SkylinersRegistry.FAULT_CRACKLE.get() : SkylinersRegistry.FAULT_HISS.get();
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
}
