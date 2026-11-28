package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class RubberDuckBlockEntity extends BlockEntity {
    public static Consumer<RubberDuckBlockEntity> clientTicker = duck -> { };
    static final int WIGGLE = 1;
    private static final long NEVER = -1_000_000;
    private static final int COUNT_DELAY = 12;
    private static final int COUNT_GAP = 7;
    private static final float COUNT_VOLUME = 0.8F;
    private static final float COUNT_PITCH = 0.9F;
    private static final float COUNT_RISE = 0.12F;
    private static final double COUNT_HEART_HEIGHT = 0.9;
    private static final String DOT = Character.toString(0x25CF);

    public record GiantSpot(int right, int up, int ahead, int turns) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Right", right);
            tag.putInt("Up", up);
            tag.putInt("Ahead", ahead);
            tag.putInt("Turns", turns);
            return tag;
        }

        static GiantSpot load(CompoundTag tag) {
            return new GiantSpot(tag.getInt("Right"), tag.getInt("Up"), tag.getInt("Ahead"), tag.getInt("Turns"));
        }
    }

    private long wiggled = NEVER;
    @Nullable
    private GiantSpot giant;
    @Nullable
    private UUID hunt;
    private int ducks;
    private Set<UUID> foundBy = Set.of();
    private int toCount;
    private int counted;
    private long nextCount;

    public RubberDuckBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.RUBBER_DUCK_ENTITY.get(), pos, state);
    }

    public static String criterion(int duck) {
        return "duck_" + duck;
    }

    public int duck() {
        return getBlockState().getValue(RubberDuckBlock.DUCK);
    }

    public long wiggled() {
        return wiggled;
    }

    public void wiggle() {
        if (level != null && level.isClientSide) {
            wiggled = level.getGameTime();
        }
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != WIGGLE) {
            return super.triggerEvent(id, param);
        }
        wiggle();
        return true;
    }

    public void hide(UUID hunt, int ducks, @Nullable GiantSpot giant) {
        this.hunt = hunt;
        this.ducks = ducks;
        this.giant = giant;
        setChanged();
    }

    @Nullable
    public UUID hunt() {
        return hunt;
    }

    public boolean foundBy(UUID player) {
        return foundBy.contains(player);
    }

    void found(ServerPlayer player) {
        if (duck() <= 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        boolean firstEver = FirstFlight.DUCK_HUNT.award(player, criterion(duck()));
        int found = countFind(server, player, firstEver);
        if (found == 0) {
            return;
        }
        int of = hunt != null ? ducks : RubberDuckBlock.HIDDEN_DUCKS;
        player.displayClientMessage(Component.translatable("message.skyliners.rubber_duck.found", dots(found, of)), true);
        toCount = found;
        counted = 0;
        nextCount = server.getGameTime() + COUNT_DELAY;
        if (found >= of) {
            raiseGiant(server, player);
        }
    }

    private int countFind(ServerLevel level, ServerPlayer player, boolean firstEver) {
        if (hunt == null) {
            return firstEver ? FirstFlight.DUCK_HUNT.progress(player) : 0;
        }
        DuckHunts hunts = DuckHunts.of(level);
        if (!hunts.find(hunt, player.getUUID(), duck())) {
            return 0;
        }
        level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return hunts.found(hunt, player.getUUID());
    }

    private void raiseGiant(ServerLevel level, ServerPlayer finder) {
        if (giant == null) {
            GiantRubberDuckBlockEntity.celebrate(level, Vec3.atBottomCenterOf(getBlockPos()), finder);
            finder.displayClientMessage(Component.translatable("message.skyliners.rubber_duck.all_found"), false);
            return;
        }
        Direction facing = getBlockState().getValue(RubberDuckBlock.FACING);
        BlockPos origin = getBlockPos().relative(facing.getClockWise(), giant.right()).above(giant.up()).relative(facing, giant.ahead());
        Direction giantFacing = facing;
        for (int turn = 0; turn < giant.turns(); turn++) {
            giantFacing = giantFacing.getClockWise();
        }
        GiantRubberDuckBlock.raise(level, origin, giantFacing, finder);
        finder.displayClientMessage(Component.translatable("message.skyliners.rubber_duck.giant"), false);
    }

    private static MutableComponent dots(int found, int of) {
        MutableComponent row = Component.empty();
        for (int duck = 0; duck < of; duck++) {
            row.append(Component.literal(duck == 0 ? DOT : " " + DOT).withStyle(duck < found ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
        }
        return row;
    }

    void serverTick() {
        if (toCount <= 0 || !(level instanceof ServerLevel server) || server.getGameTime() < nextCount) {
            return;
        }
        BlockPos pos = getBlockPos();
        server.playSound(null, pos, SkylinersRegistry.RUBBER_DUCK_SQUEAK.get(), SoundSource.BLOCKS, COUNT_VOLUME, COUNT_PITCH + COUNT_RISE * counted);
        server.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + COUNT_HEART_HEIGHT + RubberDuckBlock.lift(getBlockState()),
            pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        server.blockEvent(pos, getBlockState().getBlock(), WIGGLE, 0);
        counted++;
        toCount--;
        nextCount = server.getGameTime() + COUNT_GAP;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (giant != null) {
            tag.put("Giant", giant.save());
        }
        if (hunt != null) {
            tag.putUUID("Hunt", hunt);
            tag.putInt("Ducks", ducks);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        giant = tag.contains("Giant", Tag.TAG_COMPOUND) ? GiantSpot.load(tag.getCompound("Giant")) : null;
        hunt = tag.hasUUID("Hunt") ? tag.getUUID("Hunt") : null;
        ducks = tag.getInt("Ducks");
        foundBy = tag.getList("FoundBy", Tag.TAG_INT_ARRAY).stream().map(NbtUtils::loadUUID).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (hunt == null || !(level instanceof ServerLevel server)) {
            return tag;
        }
        tag.putUUID("Hunt", hunt);
        ListTag finders = new ListTag();
        DuckHunts.of(server).finders(hunt, duck()).forEach(finder -> finders.add(NbtUtils.createUUID(finder)));
        tag.put("FoundBy", finders);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
