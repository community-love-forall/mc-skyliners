package dev.skyliners.block;

import dev.skyliners.Aboard;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class VillageSpotter {
    private static final int LOOK_TICKS = 100;
    private static final int REACH = 12;

    private VillageSpotter() {
    }

    public static void tick(ServerLevel level, BlockEntity autopilot, Vec3 position) {
        if (Math.floorMod(level.getGameTime() + autopilot.getBlockPos().asLong(), LOOK_TICKS) != 0) {
            return;
        }
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        if (aboard.isEmpty()) {
            return;
        }
        List<BlockPos> villages = villages(level, SectionPos.blockToSectionCoord(position.x), SectionPos.blockToSectionCoord(position.z));
        if (!villages.isEmpty()) {
            VillagesBelow below = new VillagesBelow(villages);
            for (ServerPlayer player : aboard) {
                PacketDistributor.sendToPlayer(player, below);
            }
        }
    }

    private static List<BlockPos> villages(ServerLevel level, int chunkX, int chunkZ) {
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<BlockPos> villages = new ArrayList<>();
        for (int x = chunkX - REACH; x <= chunkX + REACH; x++) {
            for (int z = chunkZ - REACH; z <= chunkZ + REACH; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    startedIn(chunk, structures, villages);
                }
            }
        }
        return villages;
    }

    private static void startedIn(LevelChunk chunk, Registry<Structure> structures, List<BlockPos> villages) {
        for (Map.Entry<Structure, StructureStart> start : chunk.getAllStarts().entrySet()) {
            if (!start.getValue().isValid() || !structures.wrapAsHolder(start.getKey()).is(StructureTags.VILLAGE)) {
                continue;
            }
            BoundingBox box = start.getValue().getBoundingBox();
            villages.add(new BlockPos(box.getCenter().getX(), 0, box.getCenter().getZ()));
        }
    }
}
