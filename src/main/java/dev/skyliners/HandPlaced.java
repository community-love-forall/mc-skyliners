package dev.skyliners;

import dev.skyliners.compat.SableFlight;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HandPlaced extends SavedData {
    private static final String NAME = Skyliners.MOD_ID + "_hand_placed";
    private static final int LOOK_EVERY = 20;
    private static final long FORGET_AFTER = 100;

    private static Map<BlockPos, Block> told = Map.of();
    private static WeakReference<Level> toldIn = new WeakReference<>(null);

    private final Map<BlockPos, Block> placed = new HashMap<>();
    private final Map<BlockPos, Long> goneSince = new HashMap<>();

    private static HandPlaced of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HandPlaced::new, HandPlaced::load, null), NAME);
    }

    public static boolean at(Level level, BlockPos pos, BlockState state) {
        Block block = known(level).get(pos);
        return block != null && state.is(block);
    }

    private static Map<BlockPos, Block> known(Level level) {
        if (level instanceof ServerLevel server) {
            return of(server).placed;
        }
        return toldIn.get() == level ? told : Map.of();
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BlockSnapshot> snapshots = event instanceof BlockEvent.EntityMultiPlaceEvent multi
            ? multi.getReplacedBlockSnapshots() : List.of(event.getBlockSnapshot());
        Map<BlockPos, Block> marked = new HashMap<>();
        for (BlockSnapshot snapshot : snapshots) {
            BlockState state = level.getBlockState(snapshot.getPos());
            if (FrameProtection.held(state) && holds(player, state.getBlock())) {
                marked.put(snapshot.getPos().immutable(), state.getBlock());
            }
        }
        of(level).change(level, marked, List.of());
    }

    private static boolean holds(Player player, Block block) {
        return places(player.getMainHandItem(), block) || places(player.getOffhandItem(), block);
    }

    private static boolean places(ItemStack stack, Block block) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() == block;
    }

    public static void onArrive(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new HandPlacedBlocks(true, Map.copyOf(of(player.serverLevel()).placed), List.of()));
        }
    }

    public static void told(Level level, HandPlacedBlocks payload) {
        if (payload.all() || toldIn.get() != level) {
            told = new HashMap<>();
            toldIn = new WeakReference<>(level);
        }
        payload.gone().forEach(told::remove);
        told.putAll(payload.placed());
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % LOOK_EVERY == 0) {
            of(level).lookOver(level);
        }
    }

    public static void assembled(ServerLevel level) {
        of(level).lookOver(level);
    }

    public static void gone(ServerLevel level, Predicate<BlockPos> inPlot) {
        HandPlaced hand = of(level);
        hand.change(level, Map.of(), hand.placed.keySet().stream().filter(inPlot).toList());
    }

    private void lookOver(ServerLevel level) {
        long now = level.getGameTime();
        Map<BlockPos, Block> moved = new HashMap<>();
        List<BlockPos> gone = new ArrayList<>();
        for (Map.Entry<BlockPos, Block> mark : placed.entrySet()) {
            BlockPos pos = mark.getKey();
            Block block = mark.getValue();
            if (stands(level, pos, block)) {
                goneSince.remove(pos);
                continue;
            }
            BlockPos aboard = SableFlight.movedAboard(level, pos, state -> state.is(block));
            if (aboard != null) {
                moved.put(aboard, block);
                gone.add(pos);
            } else if (now - goneSince.computeIfAbsent(pos, ignored -> now) >= FORGET_AFTER) {
                gone.add(pos);
            }
        }
        change(level, moved, gone);
    }

    private static boolean stands(ServerLevel level, BlockPos pos, Block block) {
        LevelChunk chunk = level.getChunkSource().getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), false);
        return chunk == null || chunk.getBlockState(pos).is(block);
    }

    private void change(ServerLevel level, Map<BlockPos, Block> marked, List<BlockPos> gone) {
        if (marked.isEmpty() && gone.isEmpty()) {
            return;
        }
        gone.forEach(this::unmark);
        placed.putAll(marked);
        marked.keySet().forEach(goneSince::remove);
        setDirty();
        PacketDistributor.sendToPlayersInDimension(level, new HandPlacedBlocks(false, Map.copyOf(marked), List.copyOf(gone)));
    }

    private void unmark(BlockPos pos) {
        placed.remove(pos);
        goneSince.remove(pos);
    }

    private static HandPlaced load(CompoundTag tag, HolderLookup.Provider registries) {
        HandPlaced hand = new HandPlaced();
        for (Tag each : tag.getList("Placed", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            ResourceLocation id = ResourceLocation.tryParse(entry.getString("Block"));
            Optional<Block> block = id == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(id);
            block.ifPresent(found -> hand.placed.put(BlockPos.of(entry.getLong("Pos")), found));
        }
        return hand;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        placed.forEach((pos, block) -> list.add(savedMark(pos, block)));
        tag.put("Placed", list);
        return tag;
    }

    private static CompoundTag savedMark(BlockPos pos, Block block) {
        CompoundTag entry = new CompoundTag();
        entry.putLong("Pos", pos.asLong());
        entry.putString("Block", BuiltInRegistries.BLOCK.getKey(block).toString());
        return entry;
    }
}
