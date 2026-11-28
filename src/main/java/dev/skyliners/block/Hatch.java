package dev.skyliners.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

final class Hatch {
    private final List<AirstairControllerBlockEntity.Step> parts;
    private final BlockState top;

    Hatch(List<AirstairControllerBlockEntity.Step> parts) {
        this.parts = List.copyOf(parts);
        this.top = parts.stream().max(Comparator.comparingInt(part -> part.offset().getY())).map(AirstairControllerBlockEntity.Step::state)
            .orElse(Blocks.AIR.defaultBlockState());
    }

    void open(ServerLevel level, BlockPos keeper) {
        for (AirstairControllerBlockEntity.Step part : parts) {
            BlockPos at = keeper.offset(part.offset());
            if (level.getBlockState(at).is(part.state().getBlock())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    void close(ServerLevel level, BlockPos keeper) {
        for (AirstairControllerBlockEntity.Step part : parts) {
            BlockPos at = keeper.offset(part.offset());
            BlockState there = level.getBlockState(at);
            if (there.isAir() || there.canBeReplaced()) {
                level.setBlock(at, part.state(), Block.UPDATE_ALL);
            }
        }
    }

    BlockState top() {
        return top;
    }

    List<BlockPos> cells(BlockPos keeper) {
        return parts.stream().map(part -> keeper.offset(part.offset())).toList();
    }

    boolean covers(BlockPos keeper, BlockPos cell) {
        BlockPos from = cell.subtract(keeper);
        return parts.stream().anyMatch(part -> part.offset().equals(from));
    }

    void save(CompoundTag tag) {
        ListTag saved = new ListTag();
        for (AirstairControllerBlockEntity.Step part : parts) {
            CompoundTag entry = new CompoundTag();
            entry.put("Offset", NbtUtils.writeBlockPos(part.offset()));
            entry.put("State", NbtUtils.writeBlockState(part.state()));
            saved.add(entry);
        }
        tag.put("Hatch", saved);
    }

    static Hatch load(CompoundTag tag, Rotation turn, HolderLookup.Provider registries) {
        List<AirstairControllerBlockEntity.Step> parts = new ArrayList<>();
        for (Tag entry : tag.getList("Hatch", Tag.TAG_COMPOUND)) {
            CompoundTag part = (CompoundTag) entry;
            parts.add(new AirstairControllerBlockEntity.Step(NbtUtils.readBlockPos(part, "Offset").orElse(BlockPos.ZERO),
                NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), part.getCompound("State"))).turned(turn));
        }
        return new Hatch(parts);
    }
}
