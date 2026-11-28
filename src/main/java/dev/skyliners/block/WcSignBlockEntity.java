package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class WcSignBlockEntity extends BlockEntity {
    private static final int LOOK_TICKS = 10;
    private static final int ROOM_DEPTH = 3;
    private static final int ROOM_SIDE = 1;
    private static final int DOOR_ROWS = 2;

    @Nullable
    private BlockPos from;
    @Nullable
    private BlockPos to;

    public WcSignBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.WC_SIGN_ENTITY.get(), pos, state);
    }

    public void watch(BlockPos from, BlockPos to) {
        this.from = from;
        this.to = to;
        setChanged();
    }

    void tick() {
        if (!(level instanceof ServerLevel server) || Math.floorMod(server.getGameTime() + worldPosition.hashCode(), LOOK_TICKS) != 0) {
            return;
        }
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof WcSignBlock)) {
            return;
        }
        boolean occupied = anyoneIn(server, room(state.getValue(WcSignBlock.FACING)));
        if (occupied != state.getValue(WcSignBlock.OCCUPIED)) {
            server.setBlock(worldPosition, state.setValue(WcSignBlock.OCCUPIED, occupied), Block.UPDATE_CLIENTS);
        }
    }

    private AABB room(Direction facing) {
        if (from != null && to != null) {
            return AABB.encapsulatingFullBlocks(worldPosition.offset(from), worldPosition.offset(to));
        }
        Direction back = facing.getOpposite();
        Direction side = back.getClockWise();
        return AABB.encapsulatingFullBlocks(
            worldPosition.relative(back).relative(side, -ROOM_SIDE).below(DOOR_ROWS),
            worldPosition.relative(back, ROOM_DEPTH).relative(side, ROOM_SIDE));
    }

    private boolean anyoneIn(ServerLevel level, AABB room) {
        Vec3 middle = SableFlight.toWorld(level, room.getCenter());
        double reach = Math.sqrt(room.getXsize() * room.getXsize() + room.getYsize() * room.getYsize() + room.getZsize() * room.getZsize()) / 2;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(reach), WcSignBlockEntity::someone)) {
            if (room.contains(SableFlight.toPlot(level, worldPosition, entity.getBoundingBox().getCenter(), false))) {
                return true;
            }
        }
        return false;
    }

    private static boolean someone(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && !(entity instanceof ArmorStand);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (from != null && to != null) {
            tag.put("RoomFrom", NbtUtils.writeBlockPos(from));
            tag.put("RoomTo", NbtUtils.writeBlockPos(to));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        from = NbtUtils.readBlockPos(tag, "RoomFrom").orElse(null);
        to = NbtUtils.readBlockPos(tag, "RoomTo").orElse(null);
    }
}
