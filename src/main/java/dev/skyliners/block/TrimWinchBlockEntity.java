package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.ZeppelinFlight;
import dev.skyliners.autopilot.ZeppelinPilot;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TrimWinchBlockEntity extends BlockEntity {
    private static final int STEP_TICKS = 5;
    private static final double TRIM_LEARN = 0.5;
    private static final double TRIM_DEADBAND = 0.01;
    private static final float AT_WHEEL = 0.4F;

    private Direction aft = Direction.SOUTH;
    private int length;
    private int car;
    @Nullable
    private BlockPos wheel;
    private double wanted;

    public TrimWinchBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.TRIM_WINCH_ENTITY.get(), pos, state);
    }

    public void rig(Direction aft, int length, int car, BlockPos wheel) {
        this.aft = aft;
        this.length = length;
        this.car = car;
        this.wheel = wheel;
        wanted = car;
        setChanged();
    }

    void serverTick(ServerLevel level) {
        if (length <= 0) {
            return;
        }
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, worldPosition);
        boolean flown = autopilot != null && autopilot.phase() != AutopilotBlockEntity.Phase.OFF;
        ZeppelinFlight zeppelin = flown ? autopilot.flight(ZeppelinFlight.class) : null;
        ZeppelinPilot.Report report = zeppelin == null ? null : zeppelin.report();
        double target = report == null ? byHand(level) : byAutopilot(level, report);
        if (level.getGameTime() % STEP_TICKS == 0) {
            roll(level, Long.signum(Math.round(target) - car));
        }
    }

    private double byHand(ServerLevel level) {
        BlockState state = wheel == null ? null : level.getBlockState(worldPosition.offset(wheel));
        if (state == null || !(state.getBlock() instanceof HelmBlock)) {
            return car;
        }
        wanted = 1 + (HelmBlock.turn(state) + 1) / 2 * (length - 1);
        return wanted;
    }

    private double byAutopilot(ServerLevel level, ZeppelinPilot.Report report) {
        double split = report.pitchTrim();
        if (Math.abs(split) > TRIM_DEADBAND) {
            wanted = Mth.clamp(wanted + TRIM_LEARN * split, 1, length);
        }
        BlockState state = wheel == null ? null : level.getBlockState(worldPosition.offset(wheel));
        if (state != null && state.getBlock() instanceof HelmBlock) {
            int notch = HelmBlock.MIDDLE + (int) Math.round(((wanted - 1) / (length - 1) * 2 - 1) * HelmBlock.MOST);
            if (state.getValue(HelmBlock.TURN) != notch) {
                level.setBlock(worldPosition.offset(wheel), state.setValue(HelmBlock.TURN, notch), Block.UPDATE_ALL);
            }
        }
        return wanted;
    }

    private void roll(ServerLevel level, int way) {
        int to = car + way;
        if (way == 0 || to < 1 || to > length) {
            return;
        }
        BlockPos from = worldPosition.relative(aft, car);
        BlockPos at = worldPosition.relative(aft, to);
        if (!level.getBlockState(from).is(SkylinersRegistry.TRIM_CAR.get()) || !level.getBlockState(at).isAir()) {
            return;
        }
        level.setBlock(at, level.getBlockState(from), Block.UPDATE_ALL);
        level.setBlock(from, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        car = to;
        setChanged();
        level.playSound(null, at, SkylinersRegistry.TRIM_CAR_ROLL.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        if (wheel != null) {
            level.playSound(null, worldPosition.offset(wheel), SkylinersRegistry.TRIM_CAR_ROLL.get(), SoundSource.BLOCKS, AT_WHEEL, 1.0F);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Aft", aft.getSerializedName());
        tag.putInt("Length", length);
        tag.putInt("Car", car);
        tag.putDouble("Wanted", wanted);
        if (wheel != null) {
            tag.put("Wheel", NbtUtils.writeBlockPos(wheel));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Direction read = Direction.byName(tag.getString("Aft"));
        aft = read != null && read.getAxis().isHorizontal() ? read : Direction.SOUTH;
        length = tag.getInt("Length");
        car = tag.getInt("Car");
        wanted = tag.contains("Wanted") ? tag.getDouble("Wanted") : car;
        wheel = NbtUtils.readBlockPos(tag, "Wheel").orElse(null);
    }
}
