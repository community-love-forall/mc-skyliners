package dev.skyliners.stickers;

import dev.skyliners.Aboard;
import dev.skyliners.FirstFlight;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.EdgeOfSpace;
import dev.skyliners.autopilot.VoiceLength;
import dev.skyliners.block.Loaded;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class StickerMapBlockEntity extends BlockEntity {
    private static final Loaded<StickerMapBlockEntity> LOADED = new Loaded<>(StickerMapBlockEntity.class);
    private static final ResourceLocation ADVENTURING_TIME = ResourceLocation.withDefaultNamespace("adventure/adventuring_time");
    public static final long NOT_UP = Long.MAX_VALUE;
    public static final int POP_APART = 8;
    private static final float FANFARE_VOLUME = 2;
    private static final int SPACE_LOOK = 20;
    private static final int VOICE_WAIT_MOST = 60 * 20;
    private static final int VOICE_LONGEST = 5 * 20;
    private static final float REFUSED_PITCH = 0.6F;
    private static final float REFUSED_VOLUME = 0.6F;

    public enum Celebration {
        STICKER(SkylinersRegistry.STICKER_MAP_NEW),
        ROW(SkylinersRegistry.STICKER_MAP_ROW),
        BOARD(SkylinersRegistry.STICKER_MAP_FULL);

        final Holder<SoundEvent> fanfare;

        Celebration(Holder<SoundEvent> fanfare) {
            this.fanfare = fanfare;
        }
    }

    private static final Map<Craft, Map<Celebration, Holder<SoundEvent>>> SAID = Map.of(Craft.FREIGHTER, Map.of(
        Celebration.STICKER, SkylinersRegistry.FREIGHTER_COMPUTER_STICKER,
        Celebration.ROW, SkylinersRegistry.FREIGHTER_COMPUTER_STICKER_ROW,
        Celebration.BOARD, SkylinersRegistry.FREIGHTER_COMPUTER_STICKER_BOARD));

    private final EnumMap<Sticker, Long> up = new EnumMap<>(Sticker.class);
    @Nullable
    private Holder<SoundEvent> waitingLine;
    @Nullable
    private BlockPos waitingOn;
    private long waitingSince;

    public StickerMapBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.STICKER_MAP_ENTITY.get(), pos, state);
    }

    public long upSince(Sticker sticker) {
        return up.getOrDefault(sticker, NOT_UP);
    }

    public static void shipLanded(ServerLevel level, AutopilotBlockEntity autopilot) {
        if (!SkylinersConfig.FREIGHTER_STICKER_MAP.get()) {
            return;
        }
        SableFlight.Body body = SableFlight.body(autopilot);
        Vec3 middle = body != null ? body.centre() : SableFlight.toWorld(level, Vec3.atCenterOf(autopilot.getBlockPos()));
        Sticker sticker = Sticker.of(level.getBiome(BlockPos.containing(middle)));
        if (sticker == null) {
            return;
        }
        AutopilotBlockEntity voice = autopilot;
        for (StickerMapBlockEntity board : LOADED.in(level)) {
            if (SableFlight.sameAirliner(board, autopilot) && board.putUp(level, List.of(sticker), voice)) {
                voice = null;
            }
        }
    }

    void used(ServerLevel level, ServerPlayer player) {
        if (!SkylinersConfig.FREIGHTER_STICKER_MAP.get()) {
            refuse(level, player, "message.skyliners.sticker_map.off");
            return;
        }
        if (AutopilotBlockEntity.shipOf(this) != null) {
            level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("message.skyliners.sticker_map.aboard"), true);
            return;
        }
        List<Sticker> earned = travels(player);
        if (!putUp(level, earned, null)) {
            refuse(level, player, "message.skyliners.sticker_map.nothing_new");
        }
    }

    private void refuse(ServerLevel level, ServerPlayer player, String key) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, REFUSED_VOLUME, REFUSED_PITCH);
        player.displayClientMessage(Component.translatable(key), true);
    }

    private static List<Sticker> travels(ServerPlayer player) {
        List<Sticker> earned = new ArrayList<>();
        AdvancementHolder adventuring = player.server.getAdvancements().get(ADVENTURING_TIME);
        Registry<Biome> biomes = player.server.registryAccess().registryOrThrow(Registries.BIOME);
        if (adventuring != null) {
            for (String criterion : player.getAdvancements().getOrStartProgress(adventuring).getCompletedCriteria()) {
                Sticker sticker = stickerOf(biomes, criterion);
                if (sticker != null && !earned.contains(sticker)) {
                    earned.add(sticker);
                }
            }
        }
        if (FirstFlight.EDGE_OF_SPACE.progress(player) > 0) {
            earned.add(Sticker.SPACE);
        }
        return earned;
    }

    @Nullable
    private static Sticker stickerOf(Registry<Biome> biomes, String id) {
        ResourceLocation name = ResourceLocation.tryParse(id);
        Optional<Holder.Reference<Biome>> biome = name == null ? Optional.empty() : biomes.getHolder(ResourceKey.create(Registries.BIOME, name));
        return biome.map(Sticker::of).orElse(null);
    }

    boolean putUp(ServerLevel level, List<Sticker> stickers, @Nullable AutopilotBlockEntity ship) {
        List<Sticker> fresh = stickers.stream().filter(sticker -> !up.containsKey(sticker)).toList();
        if (fresh.isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        for (int k = 0; k < fresh.size(); k++) {
            up.put(fresh.get(k), now + (long) k * POP_APART);
        }
        Celebration celebration = celebration(fresh);
        level.playSound(null, worldPosition, celebration.fanfare.value(), SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        Map<Celebration, Holder<SoundEvent>> voice = ship == null ? null : SAID.get(ship.craft());
        if (voice != null) {
            waitingLine = voice.get(celebration);
            waitingOn = ship.getBlockPos();
            waitingSince = now;
        }
        changed();
        return true;
    }

    private Celebration celebration(List<Sticker> fresh) {
        if (up.size() == Sticker.values().length) {
            return Celebration.BOARD;
        }
        for (Sticker sticker : fresh) {
            if (rowFull(sticker.row())) {
                return Celebration.ROW;
            }
        }
        return Celebration.STICKER;
    }

    private boolean rowFull(int row) {
        for (Sticker sticker : Sticker.values()) {
            if (sticker.row() == row && !up.containsKey(sticker)) {
                return false;
            }
        }
        return true;
    }

    void tick(ServerLevel level) {
        if (waitingLine != null) {
            sayWaiting(level);
        }
        if ((level.getGameTime() + worldPosition.asLong()) % SPACE_LOOK != 0 || up.containsKey(Sticker.SPACE)
            || !SkylinersConfig.FREIGHTER_STICKER_MAP.get()) {
            return;
        }
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        if (SableFlight.aboard(level, middle) && EdgeOfSpace.reached(SableFlight.toWorld(level, middle).y)) {
            putUp(level, List.of(Sticker.SPACE), AutopilotBlockEntity.shipOf(this));
        }
    }

    private void sayWaiting(ServerLevel level) {
        AutopilotBlockEntity ship = waitingOn != null && level.getBlockEntity(waitingOn) instanceof AutopilotBlockEntity autopilot ? autopilot : null;
        if (ship == null || level.getGameTime() - waitingSince > VOICE_WAIT_MOST) {
            waitingLine = null;
            return;
        }
        if (!ship.quiet()) {
            return;
        }
        Holder<SoundEvent> line = waitingLine;
        waitingLine = null;
        ship.holdFloor(VoiceLength.ticks(line, VOICE_LONGEST));
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(ship)) {
            player.connection.send(new ClientboundSoundEntityPacket(line, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
        }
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
        CompoundTag stickers = new CompoundTag();
        up.forEach((sticker, since) -> stickers.putLong(sticker.key(), since));
        tag.put("Stickers", stickers);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        up.clear();
        CompoundTag stickers = tag.getCompound("Stickers");
        for (String key : stickers.getAllKeys()) {
            Sticker sticker = Sticker.byKey(key);
            if (sticker != null) {
                up.put(sticker, stickers.getLong(key));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
