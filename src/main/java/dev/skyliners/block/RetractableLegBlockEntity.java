package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public abstract class RetractableLegBlockEntity extends BlockEntity {
    public enum Motion {
        DOWN, RAISING, UP, LOWERING;

        public boolean moving() {
            return this == RAISING || this == LOWERING;
        }
    }

    public record Part(BlockPos offset, BlockState state, @Nullable CompoundTag data) {
    }

    private static final double ROOM_BELOW = 0.25;
    private static final double ON_GROUND = 1.5;
    private static final int DRAWN_AFTER_LOCK = 3;
    private static final int REACH_EVERY = 4;
    private static final float REACH_VOLUME = 0.5F;
    private static final Loaded<RetractableLegBlockEntity> LOADED = new Loaded<>(RetractableLegBlockEntity.class);

    private List<BlockPos> leg = List.of();
    private List<Part> stowed = List.of();
    private Motion motion = Motion.DOWN;
    private int ticks;
    private int reach;
    private int reachWanted;
    private List<Part> lastDrawn = List.of();
    private int drawnFor;

    protected RetractableLegBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract int raiseTicks();

    protected abstract int lowerTicks();

    protected abstract SoundEvent sound(boolean raising);

    protected abstract float volume();

    protected abstract int reachBelow();

    protected int mostReach() {
        return 0;
    }

    protected BlockState extension() {
        return Blocks.AIR.defaultBlockState();
    }

    protected float pitch() {
        return 1.0F;
    }

    public void configure(List<BlockPos> leg) {
        this.leg = List.copyOf(leg);
        setChanged();
    }

    public Motion motion() {
        return motion;
    }

    public List<Part> stowed() {
        return stowed;
    }

    public List<Part> drawn() {
        if (motion != Motion.DOWN) {
            return stowed;
        }
        return drawnFor > 0 ? lastDrawn : List.of();
    }

    public boolean justLocked() {
        return motion == Motion.DOWN && drawnFor > 0;
    }

    public float raised(float partialTick) {
        return switch (motion) {
            case DOWN -> 0;
            case UP -> 1;
            case RAISING -> Math.min(1, (ticks + partialTick) / raiseTicks());
            case LOWERING -> 1 - Math.min(1, (ticks + partialTick) / lowerTicks());
        };
    }

    public boolean raise(ServerLevel level) {
        if (motion == Motion.UP || motion == Motion.RAISING) {
            return false;
        }
        if (motion == Motion.LOWERING) {
            start(level, Motion.RAISING, Math.round(raiseTicks() * (1 - ticks / (float) lowerTicks())));
            return true;
        }
        if (aboveGround(level) < ON_GROUND) {
            return false;
        }
        stow(level);
        start(level, Motion.RAISING, 0);
        return true;
    }

    public boolean lower(ServerLevel level) {
        if (motion == Motion.DOWN || motion == Motion.LOWERING) {
            return false;
        }
        int from = motion == Motion.RAISING ? Math.round(lowerTicks() * (1 - ticks / (float) raiseTicks())) : 0;
        start(level, Motion.LOWERING, from);
        return true;
    }

    public boolean roomToLower(Level level) {
        return motion == Motion.DOWN || motion == Motion.LOWERING || aboveGround(level) >= ROOM_BELOW;
    }

    public boolean bearsWeight(Level level) {
        return motion == Motion.DOWN && aboveGround(level) < ON_GROUND;
    }

    private void start(ServerLevel level, Motion next, int from) {
        motion = next;
        ticks = from;
        level.playSound(null, worldPosition, sound(next == Motion.RAISING), SoundSource.BLOCKS, volume(), pitch());
        changed();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RetractableLegBlockEntity leg) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        leg.stepReach(serverLevel);
        if (!leg.motion.moving()) {
            return;
        }
        leg.ticks++;
        if (leg.motion == Motion.RAISING && leg.ticks >= leg.raiseTicks()) {
            leg.motion = Motion.UP;
            leg.ticks = 0;
            leg.changed();
        } else if (leg.motion == Motion.LOWERING && leg.ticks >= leg.lowerTicks()) {
            leg.ticks = leg.lowerTicks();
            leg.lockDown(serverLevel);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RetractableLegBlockEntity leg) {
        int last = leg.motion == Motion.RAISING ? leg.raiseTicks() : leg.lowerTicks();
        if (leg.motion.moving() && leg.ticks < last) {
            leg.ticks++;
        }
        leg.drawnFor = Math.max(0, leg.drawnFor - 1);
    }

    public int groundUnder(Level level) {
        int footRow = footRow();
        return leg.stream().filter(offset -> offset.getY() == footRow)
            .mapToInt(offset -> groundAt(level, offset)).max().orElse(0);
    }

    private int groundAt(Level level, BlockPos offset) {
        Vec3 at = SableFlight.toWorld(level, Vec3.atBottomCenterOf(worldPosition.offset(offset)));
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
    }

    private int footRow() {
        return leg.stream().mapToInt(BlockPos::getY).min().orElse(0);
    }

    public int reach() {
        return reach;
    }

    public void reachTo(int blocks) {
        reachWanted = Mth.clamp(blocks, 0, mostReach());
    }

    private void stepReach(ServerLevel level) {
        if (motion != Motion.DOWN || reach == reachWanted || level.getGameTime() % REACH_EVERY != 0) {
            return;
        }
        boolean longer = reachWanted > reach;
        moveFoot(level, reach, reach + (longer ? 1 : -1));
        SoundEvent sound = longer ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT;
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, REACH_VOLUME, pitch());
    }

    private void moveFoot(ServerLevel level, int from, int to) {
        int footRow = footRow();
        List<BlockPos> plate = leg.stream().filter(offset -> offset.getY() == footRow).toList();
        Map<BlockPos, BlockState> foot = new HashMap<>();
        for (BlockPos cell : plate) {
            BlockPos at = worldPosition.offset(cell).below(from);
            foot.put(cell, level.getBlockState(at));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        for (int row = Math.min(from, to); row < Math.max(from, to); row++) {
            BlockPos column = worldPosition.above(footRow - row);
            BlockState state = to > from ? extension() : Blocks.AIR.defaultBlockState();
            level.setBlock(column, state, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        foot.forEach((cell, state) -> level.setBlock(worldPosition.offset(cell).below(to), state, Block.UPDATE_ALL));
        reach = to;
        setChanged();
    }

    private void lockDown(ServerLevel level) {
        if (aboveGround(level) < ROOM_BELOW) {
            return;
        }
        for (int i = stowed.size() - 1; i >= 0; i--) {
            put(level, stowed.get(i));
        }
        stowed = List.of();
        motion = Motion.DOWN;
        ticks = 0;
        changed();
    }

    private void stow(ServerLevel level) {
        reachWanted = 0;
        if (reach > 0) {
            moveFoot(level, reach, 0);
        }
        List<Part> parts = new ArrayList<>();
        for (BlockPos offset : leg) {
            BlockPos at = worldPosition.offset(offset);
            BlockState there = level.getBlockState(at);
            if (!there.isAir()) {
                BlockEntity blockEntity = level.getBlockEntity(at);
                parts.add(new Part(offset, there, blockEntity == null ? null : blockEntity.saveWithoutMetadata(level.registryAccess())));
            }
        }
        parts.sort(Comparator.comparingInt(RetractableLegBlockEntity::hangsOn).reversed());
        for (Part part : parts) {
            BlockPos at = worldPosition.offset(part.offset());
            Clearable.tryClear(level.getBlockEntity(at));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        stowed = List.copyOf(parts);
    }

    private static int hangsOn(Part part) {
        if (part.state().getBlock() instanceof FaceAttachedHorizontalDirectionalBlock) {
            return 2;
        }
        return part.state().is(SkylinersRegistry.LANDING_GEAR.get()) ? 0 : 1;
    }

    private void put(ServerLevel level, Part part) {
        BlockPos at = worldPosition.offset(part.offset());
        BlockState there = level.getBlockState(at);
        if (!there.isAir() && !there.canBeReplaced()) {
            return;
        }
        level.setBlock(at, part.state(), Block.UPDATE_ALL);
        BlockEntity blockEntity = level.getBlockEntity(at);
        if (blockEntity != null && part.data() != null) {
            blockEntity.loadWithComponents(part.data(), level.registryAccess());
            blockEntity.setChanged();
            level.sendBlockUpdated(at, part.state(), part.state(), Block.UPDATE_CLIENTS);
        }
    }

    public double aboveGround(Level level) {
        int lowest = leg.stream().mapToInt(BlockPos::getY).min().orElse(0);
        BlockPos bottom = worldPosition.above(lowest - reachBelow() - reach);
        Vec3 foot = SableFlight.toWorld(level, Vec3.atBottomCenterOf(bottom));
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(foot.x), Mth.floor(foot.z));
        return foot.y - ground;
    }

    public static boolean stows(Level level, BlockPos pos) {
        for (RetractableLegBlockEntity leg : LOADED.in(level)) {
            if (leg.holds(pos)) {
                return true;
            }
        }
        return false;
    }

    public static List<BlockPos> stowedWithin(Level level, BoundingBox box) {
        List<BlockPos> found = new ArrayList<>();
        for (RetractableLegBlockEntity leg : LOADED.in(level)) {
            if (box.isInside(leg.worldPosition)) {
                leg.stowed.forEach(part -> found.add(leg.worldPosition.offset(part.offset())));
            }
        }
        return found;
    }

    private boolean holds(BlockPos pos) {
        return stowed.stream().anyMatch(part -> worldPosition.offset(part.offset()).equals(pos));
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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
        tag.put("Leg", Relays.write(leg));
        tag.putString("Motion", motion.name());
        tag.putInt("Ticks", ticks);
        tag.putInt("Reach", reach);
        tag.putInt("ReachWanted", reachWanted);
        ListTag parts = new ListTag();
        for (Part part : stowed) {
            CompoundTag saved = new CompoundTag();
            saved.put("Offset", NbtUtils.writeBlockPos(part.offset()));
            saved.put("State", NbtUtils.writeBlockState(part.state()));
            if (part.data() != null) {
                saved.put("Data", part.data());
            }
            parts.add(saved);
        }
        tag.put("Stowed", parts);
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        leg = Turning.turn(Relays.read(tag.getList("Leg", Tag.TAG_INT_ARRAY)), turn);
        Motion was = motion;
        List<Part> drew = stowed;
        motion = parse(tag.getString("Motion"));
        if (level != null && level.isClientSide && was == Motion.LOWERING && motion == Motion.DOWN) {
            lastDrawn = drew;
            drawnFor = DRAWN_AFTER_LOCK;
        }
        ticks = tag.getInt("Ticks");
        reach = tag.getInt("Reach");
        reachWanted = tag.getInt("ReachWanted");
        List<Part> parts = new ArrayList<>();
        for (Tag entry : tag.getList("Stowed", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            BlockPos offset = NbtUtils.readBlockPos(saved, "Offset").orElse(BlockPos.ZERO).rotate(turn);
            BlockState state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), saved.getCompound("State")).rotate(turn);
            parts.add(new Part(offset, state, saved.contains("Data") ? saved.getCompound("Data") : null));
        }
        stowed = List.copyOf(parts);
    }

    private static Motion parse(String name) {
        try {
            return Motion.valueOf(name);
        } catch (IllegalArgumentException e) {
            return Motion.DOWN;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
