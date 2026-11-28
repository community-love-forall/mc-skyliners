package dev.skyliners.block;

import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public abstract class AirstairControllerBlockEntity extends BlockEntity {
    private static final int STAGE_TICKS = 3;
    private static final int CLEAR_CHECK_TICKS = 10;

    public record Step(BlockPos offset, BlockState state) {
        @SuppressWarnings("deprecation")
        Step turned(Rotation turn) {
            return turn == Rotation.NONE ? this : new Step(offset.rotate(turn), state.rotate(turn));
        }
    }

    private List<List<Step>> stages = List.of();
    private int out;
    private boolean extending;
    private boolean grounded;
    private boolean waiting;
    private int cooldown;
    @Nullable
    private BlockPos door;

    protected AirstairControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected void configure(List<List<Step>> stages, BlockPos door) {
        this.stages = stages;
        this.out = stages.size();
        this.extending = true;
        this.door = door;
        setChanged();
    }

    protected void turnLinks(Rotation turn) {
        stages = stages.stream().map(stage -> stage.stream().map(step -> step.turned(turn)).toList()).toList();
        door = Turning.turn(door, turn);
    }

    protected void replan(List<List<Step>> stages) {
        this.stages = stages;
        setChanged();
    }

    protected boolean unfolding() {
        return extending;
    }

    protected boolean extended() {
        return extending && (grounded || out == stages.size());
    }

    protected boolean folded() {
        return !extending && out == 0;
    }

    protected boolean standing() {
        return out > 0;
    }

    protected int stageCount() {
        return stages.size();
    }

    @Nullable
    protected BlockPos door() {
        return door;
    }

    protected void foldAway() {
        if (level != null) {
            while (out > 0) {
                takeAway(level, stages.get(--out));
            }
        }
        extending = false;
        setChanged();
    }

    public void toggle() {
        extending = !extending;
        grounded = false;
        waiting = false;
        cooldown = 0;
        setChanged();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, extending ? 0.8F : 1.1F);
            PlugDoorBlockEntity served = door == null ? null : PlugDoorBlockEntity.of(level, worldPosition.offset(door));
            if (served != null) {
                served.set(extending);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirstairControllerBlockEntity controller) {
        if (level instanceof ServerLevel serverLevel) {
            controller.tick(serverLevel);
        }
    }

    protected void tick(ServerLevel level) {
        boolean moving = extending ? !grounded && out < stages.size() : out > 0;
        if (!moving || --cooldown > 0) {
            return;
        }
        cooldown = STAGE_TICKS;
        if (extending) {
            List<Step> stage = stages.get(out);
            for (Step step : stage) {
                BlockState there = level.getBlockState(worldPosition.offset(step.offset()));
                if (!there.isAir() && !there.canBeReplaced()) {
                    grounded = true;
                    setChanged();
                    return;
                }
            }
            for (Step step : stage) {
                level.setBlock(worldPosition.offset(step.offset()), step.state(), Block.UPDATE_ALL);
            }
            out++;
            effects(level, stage, true);
        } else {
            if (occupied(level)) {
                if (!waiting) {
                    waiting = true;
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 0.7F);
                }
                cooldown = CLEAR_CHECK_TICKS;
                return;
            }
            waiting = false;
            out--;
            List<Step> stage = stages.get(out);
            takeAway(level, stage);
            effects(level, stage, false);
        }
        setChanged();
    }

    private void takeAway(Level level, List<Step> stage) {
        for (Step step : stage) {
            BlockPos at = worldPosition.offset(step.offset());
            if (level.getBlockState(at).is(step.state().getBlock())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private boolean occupied(ServerLevel level) {
        List<AABB> spots = new ArrayList<>();
        for (int i = 0; i < out; i++) {
            for (Step step : stages.get(i)) {
                spots.add(new AABB(worldPosition.offset(step.offset())).expandTowards(0, 2, 0));
            }
        }
        return anyoneIn(level, spots);
    }

    protected boolean anyoneIn(ServerLevel level, List<AABB> spots) {
        return anyoneIn(level, worldPosition, spots, AirstairControllerBlockEntity::holds);
    }

    static boolean holds(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof Enemy);
    }

    static boolean anyoneIn(ServerLevel level, BlockPos holder, List<AABB> spots) {
        return anyoneIn(level, holder, spots, LivingEntity::isAlive);
    }

    static boolean anyoneIn(ServerLevel level, BlockPos holder, List<AABB> spots, Predicate<LivingEntity> counts) {
        if (spots.isEmpty()) {
            return false;
        }
        AABB all = spots.getFirst();
        for (AABB spot : spots) {
            all = all.minmax(spot);
        }
        Vec3 middle = SableFlight.toWorld(level, all.getCenter());
        double reach = Math.sqrt(all.getXsize() * all.getXsize() + all.getYsize() * all.getYsize() + all.getZsize() * all.getZsize()) / 2 + 2;
        AABB near = new AABB(middle, middle).inflate(reach);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, near, counts)) {
            Vec3 centre = SableFlight.toPlot(level, holder, entity.getBoundingBox().getCenter(), false);
            AABB box = AABB.ofSize(centre, entity.getBbWidth(), entity.getBbHeight(), entity.getBbWidth());
            for (AABB spot : spots) {
                if (spot.intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void effects(ServerLevel level, List<Step> stage, boolean unfolding) {
        BlockPos at = worldPosition.offset(stage.getFirst().offset());
        level.playSound(null, at, unfolding ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.5F, 1.2F + level.random.nextFloat() * 0.2F);
        for (Step step : stage) {
            BlockPos cell = worldPosition.offset(step.offset());
            level.sendParticles(ParticleTypes.SMOKE, cell.getX() + 0.5, cell.getY() + 0.6, cell.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0.01);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag stageList = new ListTag();
        for (List<Step> stage : stages) {
            ListTag steps = new ListTag();
            for (Step step : stage) {
                CompoundTag entry = new CompoundTag();
                entry.put("Offset", NbtUtils.writeBlockPos(step.offset()));
                entry.put("State", NbtUtils.writeBlockState(step.state()));
                steps.add(entry);
            }
            stageList.add(steps);
        }
        tag.put("Stages", stageList);
        tag.putInt("Out", out);
        tag.putBoolean("Extending", extending);
        tag.putBoolean("Grounded", grounded);
        if (door != null) {
            tag.put("Door", NbtUtils.writeBlockPos(door));
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        List<List<Step>> loaded = new ArrayList<>();
        for (Tag stageTag : tag.getList("Stages", Tag.TAG_LIST)) {
            List<Step> stage = new ArrayList<>();
            for (Tag stepTag : (ListTag) stageTag) {
                CompoundTag entry = (CompoundTag) stepTag;
                BlockPos offset = NbtUtils.readBlockPos(entry, "Offset").orElse(BlockPos.ZERO);
                BlockState state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), entry.getCompound("State"));
                stage.add(new Step(offset, state).turned(turn));
            }
            loaded.add(List.copyOf(stage));
        }
        stages = List.copyOf(loaded);
        out = Math.min(tag.getInt("Out"), stages.size());
        extending = tag.getBoolean("Extending");
        grounded = tag.getBoolean("Grounded");
        door = Turning.turn(NbtUtils.readBlockPos(tag, "Door").orElse(null), turn);
    }
}
