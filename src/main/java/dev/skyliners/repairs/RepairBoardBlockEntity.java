package dev.skyliners.repairs;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.VoiceLength;
import dev.skyliners.block.Loaded;
import dev.skyliners.compat.SableFlight;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class RepairBoardBlockEntity extends BlockEntity {
    private static final Loaded<RepairBoardBlockEntity> LOADED = new Loaded<>(RepairBoardBlockEntity.class);
    public static final double REACH = 48;
    public static final int STARS = 10;
    public static final int ROW = 5;
    public static final long NEVER = Long.MIN_VALUE;
    private static final int LOOK_EVERY = 20;
    private static final int FAULT_EVERY_LEAST = 2 * 60 * 20;
    private static final int FAULT_EVERY_MOST = 5 * 60 * 20;
    private static final int MOST_OPEN = 2;
    private static final Set<AutopilotBlockEntity.Phase> FLYING = EnumSet.of(AutopilotBlockEntity.Phase.CLIMB,
        AutopilotBlockEntity.Phase.CRUISE, AutopilotBlockEntity.Phase.DESCENT);
    private static final int GRUMBLE_AFTER = 4 * 60 * 20;
    private static final int GRUMBLE_EVERY = 8 * 60 * 20;
    private static final int VOICE_AFTER = 25;
    private static final int VOICE_WAIT_MOST = 10 * 20;
    private static final int VOICE_LONGEST = 5 * 20;
    private static final float VOICE_VOLUME = 1.0F;
    private static final float CHIME_VOLUME = 1.5F;
    private static final float FANFARE_VOLUME = 2.0F;
    private static final float CHIME_PITCH = 0.7F;
    private static final float CHIME_STEP = 0.12F;
    private static final float CLINK_VOLUME = 0.8F;
    private static final float REFUSED_VOLUME = 0.6F;
    public static int testEvery;

    private int repairs;
    private long litAt = NEVER;
    private int waiting;
    private int flown;
    private int nextAfter = -1;
    private long waitingSince = NEVER;
    private long grumbledAt = NEVER;
    @Nullable
    private Holder<SoundEvent> line;
    private BlockPos lineAt = BlockPos.ZERO;
    private long lineFrom;
    @Nullable
    private AutopilotBlockEntity lineShip;

    public RepairBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.REPAIR_BOARD_ENTITY.get(), pos, state);
    }

    public int repairs() {
        return repairs;
    }

    public long litAt() {
        return litAt;
    }

    public int waiting() {
        return waiting;
    }

    public record Report(int waiting, int repairs, int flown, int nextAfter, boolean flying, int spots, List<BlockPos> faulty) {
    }

    public Report report(ServerLevel level) {
        List<FaultPanelBlockEntity> spots = spots(level);
        List<BlockPos> faulty = spots.stream().filter(FaultPanelBlockEntity::faulty).map(BlockEntity::getBlockPos).toList();
        return new Report(waiting, repairs, flown, nextAfter, flying(level), spots.size(), faulty);
    }

    public static List<RepairBoardBlockEntity> loaded(ServerLevel level) {
        return LOADED.in(level);
    }

    static void repaired(ServerLevel level, BlockPos spot) {
        if (!SkylinersConfig.FREIGHTER_REPAIRS.get() || !(level.getBlockEntity(spot) instanceof FaultPanelBlockEntity panel)) {
            return;
        }
        RepairBoardBlockEntity best = null;
        for (RepairBoardBlockEntity board : LOADED.in(level)) {
            boolean closer = best == null || board.getBlockPos().distSqr(spot) < best.getBlockPos().distSqr(spot);
            if (closer && board.looksAfter(panel)) {
                best = board;
            }
        }
        if (best != null) {
            best.lightStar(level, spot);
        }
    }

    private boolean looksAfter(FaultPanelBlockEntity panel) {
        if (!panel.getBlockPos().closerThan(worldPosition, REACH) || level == null) {
            return false;
        }
        boolean aboard = SableFlight.aboard(level, Vec3.atCenterOf(worldPosition));
        boolean panelAboard = SableFlight.aboard(level, Vec3.atCenterOf(panel.getBlockPos()));
        return aboard ? panelAboard && SableFlight.sameAirliner(this, panel) : !panelAboard;
    }

    private List<FaultPanelBlockEntity> spots(ServerLevel level) {
        return FaultPanelBlockEntity.near(level, worldPosition, REACH).stream().filter(this::looksAfter).toList();
    }

    private boolean flying(ServerLevel level) {
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.shipOf(this);
        return autopilot != null && FLYING.contains(autopilot.phase()) && SableFlight.aboard(level, Vec3.atCenterOf(worldPosition));
    }

    private void lightStar(ServerLevel level, BlockPos spot) {
        repairs++;
        long now = level.getGameTime();
        litAt = now;
        waiting = Math.max(0, waiting - 1);
        int star = (repairs - 1) % STARS;
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, CHIME_VOLUME, CHIME_PITCH + CHIME_STEP * star);
        if (repairs % ROW == 0) {
            Holder<SoundEvent> fanfare = repairs % STARS == 0 ? SkylinersRegistry.STICKER_MAP_FULL : SkylinersRegistry.STICKER_MAP_ROW;
            level.playSound(null, worldPosition, fanfare.value(), SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        }
        AutopilotBlockEntity ship = AutopilotBlockEntity.shipOf(this);
        if (ship != null && ship.craft() == Craft.FREIGHTER) {
            sayLater(repairs % ROW == 0 ? SkylinersRegistry.FREIGHTER_COMPUTER_REPAIR_FIVE : fixedLine(level), spot, now + VOICE_AFTER, ship);
        }
        changed();
    }

    private static Holder<SoundEvent> fixedLine(ServerLevel level) {
        List<Holder<SoundEvent>> lines = List.of(SkylinersRegistry.FREIGHTER_COMPUTER_REPAIR_FIXED, SkylinersRegistry.FREIGHTER_COMPUTER_REPAIR_HOLDS,
            SkylinersRegistry.FREIGHTER_COMPUTER_REPAIR_PATCHED);
        return lines.get(level.getRandom().nextInt(lines.size()));
    }

    private void sayLater(Holder<SoundEvent> said, BlockPos at, long from, AutopilotBlockEntity ship) {
        line = said;
        lineAt = at;
        lineFrom = from;
        lineShip = ship;
    }

    void used(ServerLevel level, ServerPlayer player) {
        if (!SkylinersConfig.FREIGHTER_REPAIRS.get()) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, REFUSED_VOLUME, 0.6F);
            player.displayClientMessage(Component.translatable("message.skyliners.repairs.off"), true);
            return;
        }
        if (!hasSpanner(player)) {
            ItemStack spanner = new ItemStack(SkylinersRegistry.SPANNER.get());
            if (!player.getInventory().add(spanner)) {
                player.drop(spanner, false);
            }
            level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, CLINK_VOLUME, 1.2F);
            return;
        }
        int star = Math.max(0, (repairs - 1) % STARS);
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, CLINK_VOLUME, CHIME_PITCH + CHIME_STEP * star);
    }

    private static boolean hasSpanner(Player player) {
        return player.getInventory().hasAnyMatching(stack -> stack.is(SkylinersRegistry.SPANNER.get()));
    }

    void tick(ServerLevel level) {
        if (line != null) {
            sayWaiting(level);
        }
        if ((level.getGameTime() + worldPosition.asLong()) % LOOK_EVERY == 0 && SkylinersConfig.FREIGHTER_REPAIRS.get()) {
            look(level);
        }
    }

    private void look(ServerLevel level) {
        List<FaultPanelBlockEntity> spots = spots(level);
        int open = (int) spots.stream().filter(FaultPanelBlockEntity::faulty).count();
        if (open != waiting) {
            waiting = open;
            changed();
        }
        grumble(level, open > 0);
        if (open >= MOST_OPEN || !flying(level)) {
            return;
        }
        if (nextAfter < 0) {
            nextAfter = interval(level);
        }
        flown += LOOK_EVERY;
        List<FaultPanelBlockEntity> sound = spots.stream().filter(spot -> !spot.faulty()).toList();
        if (flown < nextAfter || sound.isEmpty()) {
            return;
        }
        sound.get(level.getRandom().nextInt(sound.size())).breakDown(level);
        waiting = open + 1;
        changed();
        flown = 0;
        nextAfter = interval(level);
    }

    private static int interval(ServerLevel level) {
        return testEvery > 0 ? testEvery : FAULT_EVERY_LEAST + level.getRandom().nextInt(FAULT_EVERY_MOST - FAULT_EVERY_LEAST + 1);
    }

    private void grumble(ServerLevel level, boolean anyWaiting) {
        long now = level.getGameTime();
        if (!anyWaiting) {
            waitingSince = NEVER;
            return;
        }
        if (waitingSince == NEVER) {
            waitingSince = now;
        }
        boolean due = now - waitingSince > GRUMBLE_AFTER && (grumbledAt == NEVER || now - grumbledAt > GRUMBLE_EVERY);
        AutopilotBlockEntity ship = due && line == null ? AutopilotBlockEntity.shipOf(this) : null;
        if (ship != null && ship.craft() == Craft.FREIGHTER) {
            grumbledAt = now;
            sayLater(SkylinersRegistry.FREIGHTER_COMPUTER_REPAIR_GRUMBLE, worldPosition, now, ship);
        }
    }

    private void sayWaiting(ServerLevel level) {
        long now = level.getGameTime();
        if (now < lineFrom) {
            return;
        }
        if (lineShip == null || lineShip.isRemoved() || now - lineFrom > VOICE_WAIT_MOST) {
            line = null;
            return;
        }
        if (!lineShip.quiet()) {
            return;
        }
        lineShip.holdFloor(VoiceLength.ticks(line, VOICE_LONGEST));
        level.playSound(null, lineAt, line.value(), SoundSource.VOICE, VOICE_VOLUME, 1.0F);
        line = null;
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
        tag.putInt("Repairs", repairs);
        if (litAt != NEVER) {
            tag.putLong("LitAt", litAt);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        repairs = Math.max(0, tag.getInt("Repairs"));
        litAt = tag.contains("LitAt") ? tag.getLong("LitAt") : NEVER;
        waiting = tag.getInt("Waiting");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putInt("Waiting", waiting);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
