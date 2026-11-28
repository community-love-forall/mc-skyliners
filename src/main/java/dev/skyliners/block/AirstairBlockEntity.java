package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AirstairBlockEntity extends AirstairControllerBlockEntity implements Airstairs {
    private static final int CLEAR_CHECK_TICKS = 10;
    private static final int WATCH_TICKS = 10;
    private static final double MOVING = 1.0;
    private static final float OLD_HATCH_INSET = 0.5F;
    private static final int OLD_MOUTH_SEARCH = 4;
    private static final float MOTOR_VOLUME = 0.9F;
    private static final float LATCH_VOLUME = 1.0F;
    private static final float UNLATCH_PITCH = 1.25F;
    private static final float UNMEASURED = -1;

    private int rise;
    private int sections = AirstairFlight.FEWEST_SECTIONS;
    private float hatchInset = OLD_HATCH_INSET;
    private List<Step> hatch = List.of();
    private boolean deploying;
    private int ticks;
    private int lastTicks;
    private int length;
    private float legs = UNMEASURED;
    private boolean held;
    private int cooldown;
    private boolean laid;
    private boolean foot;
    private boolean hatchOpen;
    private boolean doorToShut;
    private boolean linksChecked;

    public AirstairBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.AIRSTAIR_CONTROLLER_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos door, int rise, int length, int sections, float hatchInset, List<Step> hatch) {
        super.configure(List.of(), door);
        this.rise = rise;
        this.sections = sections;
        this.hatchInset = hatchInset;
        this.hatch = List.copyOf(hatch);
        this.length = length;
        legs = UNMEASURED;
        deploying = length > 0;
        ticks = deploying ? AirstairFlight.OUT : 0;
        lastTicks = ticks;
        laid = deploying;
        hatchOpen = deploying;
        doorToShut = false;
        linksChecked = true;
        setChanged();
    }

    private boolean integral() {
        return !standing() && served() != null;
    }

    @Override
    protected boolean unfolding() {
        return integral() ? deploying : super.unfolding();
    }

    @Override
    protected boolean folded() {
        return integral() ? !deploying && ticks == 0 && !hatchOpen : super.folded();
    }

    @Nullable
    @Override
    public Frame frame() {
        BlockPos door = served();
        if (door == null || level == null) {
            return null;
        }
        BlockState part = level.getBlockState(door);
        return new Frame(door, part.getValue(PlugDoorBlock.FACING), PlugDoorBlock.right(part));
    }

    @Nullable
    public BlockPos served() {
        mendLinks();
        BlockPos door = door();
        if (level == null || door == null) {
            return null;
        }
        BlockPos at = worldPosition.offset(door);
        return PlugDoorBlock.isController(level.getBlockState(at)) ? at : null;
    }

    private void mendLinks() {
        BlockPos door = door();
        if (!linksChecked && level != null && door != null) {
            linksChecked = true;
            Turning.mend(level, worldPosition, List.of(door), PlugDoorBlock::isController, this::turnLinks);
        }
    }

    @Override
    protected void turnLinks(Rotation turn) {
        super.turnLinks(turn);
        hatch = hatch.stream().map(part -> part.turned(turn)).toList();
        sync();
    }

    @Override
    public void toggle() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (standing()) {
            if (unfolding() || served() == null) {
                super.toggle();
            }
            return;
        }
        if (served() == null) {
            super.toggle();
            return;
        }
        if (deploying) {
            fold(server);
        } else {
            deploy(server);
        }
    }

    private void deploy(ServerLevel level) {
        if (moving(level)) {
            refuse(level);
            return;
        }
        if (ticks == 0) {
            int reach = reach(level);
            if (rise <= 0 || reach < AirstairFlight.shortest(rise, sections)) {
                refuse(level);
                return;
            }
            length = reach;
            legs = AirstairSteps.legs(level, this::step, AirstairFlight.WIDTH, length);
            openHatch(level);
            sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, UNLATCH_PITCH);
        }
        deploying = true;
        held = false;
        doorToShut = false;
        door(level, true);
        if (ticks < AirstairFlight.OUT) {
            sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
        }
        sync();
    }

    private void fold(ServerLevel level) {
        deploying = false;
        doorToShut = true;
        if (laid) {
            if (anyoneOn(level)) {
                held = true;
                cooldown = CLEAR_CHECK_TICKS;
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 0.7F);
            } else {
                takeUp(level);
            }
        }
        if (!held) {
            sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
        }
        sync();
    }

    private void refuse(ServerLevel level) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    @Override
    protected void tick(ServerLevel level) {
        if (!integral()) {
            if (standing() && unfolding() && served() != null && level.getGameTime() % WATCH_TICKS == 0 && moving(level)) {
                super.toggle();
            }
            super.tick(level);
            return;
        }
        lastTicks = ticks;
        if (deploying && legs < 0) {
            standOnGround(level);
        }
        if (deploying && level.getGameTime() % WATCH_TICKS == 0 && moving(level)) {
            fold(level);
        }
        if (held) {
            if (--cooldown <= 0) {
                cooldown = CLEAR_CHECK_TICKS;
                if (!anyoneOn(level)) {
                    held = false;
                    takeUp(level);
                    sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
                    sync();
                }
            }
            return;
        }
        if (deploying && ticks < AirstairFlight.OUT) {
            ticks++;
            if (ticks == AirstairFlight.HATCH || ticks == AirstairFlight.SLIDE || ticks == AirstairFlight.SWING || ticks == AirstairFlight.EXTEND) {
                sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
            }
            layTreads(level);
            if (ticks == AirstairFlight.OUT) {
                lay(level);
                sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, 1.0F);
                sync();
            }
            setChanged();
        } else if (!deploying && (ticks > 0 || hatchOpen)) {
            ticks = Math.max(0, ticks - 1);
            if (doorToShut && ticks <= AirstairFlight.SLIDE) {
                door(level, false);
                doorToShut = false;
            }
            if (ticks == AirstairFlight.EXTEND || ticks == AirstairFlight.SWING || ticks == AirstairFlight.SLIDE || ticks == AirstairFlight.HATCH) {
                sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
            }
            if (ticks == 0) {
                closeHatch(level);
                sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, 1.0F);
                sync();
            }
            setChanged();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AirstairBlockEntity airstairs) {
        airstairs.lastTicks = airstairs.ticks;
        if (!airstairs.held && airstairs.rise > 0) {
            airstairs.ticks = Math.clamp(airstairs.ticks + (airstairs.deploying ? 1 : -1), 0, AirstairFlight.OUT);
        }
    }

    @Nullable
    @Override
    public AirstairFlight.Motion motion(float partialTick) {
        if (rise <= 0 || standing() || ticks == 0 && lastTicks == 0 && !hatchOpen) {
            return null;
        }
        return new AirstairFlight.Motion(Mth.lerp(partialTick, lastTicks, ticks), length, rise, sections, AirstairFlight.WIDTH, hatchInset, mouth(),
            hatchOpen, false, Math.max(0, legs));
    }

    private void standOnGround(ServerLevel level) {
        int reach = reach(level);
        if (laid && ticks == AirstairFlight.OUT && reach > length) {
            length = reach;
            lay(level);
        }
        legs = AirstairSteps.legs(level, this::step, AirstairFlight.WIDTH, length);
        setChanged();
        sync();
    }

    private int reach(ServerLevel level) {
        return AirstairSteps.reach(level, this::step, AirstairFlight.WIDTH, rise, cell -> false);
    }

    @Nullable
    private BlockPos step(int down, int column) {
        BlockPos door = served();
        if (door == null || level == null) {
            return null;
        }
        BlockState part = level.getBlockState(door);
        Direction out = part.getValue(PlugDoorBlock.FACING);
        return door.relative(PlugDoorBlock.right(part), column).relative(out, down).below(down);
    }

    @Override
    public boolean holds(Level level, BlockPos pos) {
        return laid && level == this.level && AirstairSteps.holds(this::step, AirstairFlight.WIDTH, laidDown(), pos);
    }

    private void lay(ServerLevel level) {
        BlockPos door = served();
        if (door == null) {
            return;
        }
        Direction up = level.getBlockState(door).getValue(PlugDoorBlock.FACING).getOpposite();
        foot = AirstairSteps.lay(level, this::step, AirstairFlight.WIDTH, length, up);
        laid = true;
    }

    private void layTreads(ServerLevel level) {
        BlockPos door = served();
        int rows = AirstairFlight.rowsOut(ticks, length, rise, sections);
        if (door == null || rows == 0) {
            return;
        }
        Direction up = level.getBlockState(door).getValue(PlugDoorBlock.FACING).getOpposite();
        AirstairSteps.layTreads(level, this::step, AirstairFlight.WIDTH, rows, up);
        laid = true;
    }

    private int laidDown() {
        return length + (foot ? 1 : 0);
    }

    private void takeUp(ServerLevel level) {
        AirstairSteps.takeUp(level, this::step, AirstairFlight.WIDTH, laidDown());
        AirstairSteps.takeUpLeftBehind(level, this::step, AirstairFlight.WIDTH, laidDown());
        laid = false;
        foot = false;
    }

    private boolean anyoneOn(ServerLevel level) {
        return anyoneIn(level, AirstairSteps.spots(this::step, AirstairFlight.WIDTH, length));
    }

    private void openHatch(ServerLevel level) {
        if (hatch.isEmpty()) {
            hatch = oldHatch(level);
        }
        for (Step part : hatch) {
            BlockPos at = worldPosition.offset(part.offset());
            if (level.getBlockState(at).is(part.state().getBlock())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        hatchOpen = true;
    }

    private void closeHatch(ServerLevel level) {
        for (Step part : hatch) {
            BlockPos at = worldPosition.offset(part.offset());
            BlockState there = level.getBlockState(at);
            if (there.isAir() || there.canBeReplaced()) {
                level.setBlock(at, part.state(), Block.UPDATE_ALL);
            }
        }
        hatchOpen = false;
    }

    private List<Step> oldHatch(ServerLevel level) {
        BlockPos door = served();
        if (door == null) {
            return List.of();
        }
        Direction out = level.getBlockState(door).getValue(PlugDoorBlock.FACING);
        List<Step> found = new ArrayList<>();
        for (int column = 0; column < AirstairFlight.WIDTH; column++) {
            BlockPos row = door.relative(PlugDoorBlock.right(level.getBlockState(door)), column).below(2);
            boolean open = false;
            for (int in = -1; in < OLD_MOUTH_SEARCH && !open; in++) {
                BlockPos at = row.relative(out, -in);
                BlockState state = level.getBlockState(at);
                if (state.isAir()) {
                    open = in >= 0;
                } else if (state.is(Aboard.AIRFRAME) && !state.hasBlockEntity()) {
                    found.add(new Step(at.subtract(worldPosition), state));
                } else {
                    return List.of();
                }
            }
            if (!open) {
                return List.of();
            }
        }
        return List.copyOf(found);
    }

    private int mouth() {
        BlockPos door = door();
        if (door == null || level == null || hatch.isEmpty()) {
            return 1;
        }
        BlockState part = level.getBlockState(worldPosition.offset(door));
        if (!PlugDoorBlock.isDoor(part)) {
            return 1;
        }
        Direction out = part.getValue(PlugDoorBlock.FACING);
        int deepest = 0;
        for (Step skin : hatch) {
            BlockPos from = skin.offset().subtract(door);
            deepest = Math.max(deepest, -(from.getX() * out.getStepX() + from.getZ() * out.getStepZ()));
        }
        return deepest + 1;
    }

    private void door(ServerLevel level, boolean open) {
        BlockPos at = served();
        PlugDoorBlockEntity door = at == null ? null : PlugDoorBlockEntity.of(level, at);
        if (door != null) {
            door.set(open);
        }
    }

    private boolean moving(ServerLevel level) {
        return SableFlight.velocity(level, Vec3.atCenterOf(worldPosition)).length() > MOVING;
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        BlockPos door = served();
        BlockPos at = door == null ? worldPosition : door.below(2);
        level.playSound(null, at, sound, SoundSource.BLOCKS, volume, pitch);
    }

    public void stowAway() {
        if (!(level instanceof ServerLevel server) || !integral()) {
            foldAway();
            return;
        }
        if (laid) {
            takeUp(server);
        }
        if (hatchOpen) {
            closeHatch(server);
        }
        deploying = false;
        ticks = 0;
        setChanged();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Rise", rise);
        tag.putInt("Sections", sections);
        tag.putFloat("HatchInset", hatchInset);
        ListTag skin = new ListTag();
        for (Step part : hatch) {
            CompoundTag entry = new CompoundTag();
            entry.put("Offset", NbtUtils.writeBlockPos(part.offset()));
            entry.put("State", NbtUtils.writeBlockState(part.state()));
            skin.add(entry);
        }
        tag.put("Hatch", skin);
        tag.putBoolean("Deploying", deploying);
        tag.putInt("Ticks", ticks);
        tag.putInt("Length", length);
        tag.putFloat("Legs", legs);
        tag.putBoolean("Held", held);
        tag.putBoolean("Laid", laid);
        tag.putBoolean("Foot", foot);
        tag.putBoolean("HatchOpen", hatchOpen);
        tag.putBoolean("DoorToShut", doorToShut);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("Rise")) {
            rise = Math.max(0, stageCount() - 1);
            return;
        }
        rise = tag.getInt("Rise");
        sections = Math.clamp(tag.getInt("Sections"), 1, AirstairFlight.MOST_SECTIONS);
        hatchInset = tag.getFloat("HatchInset");
        Rotation turn = Turning.since(tag, getBlockState());
        List<Step> skin = new ArrayList<>();
        for (Tag entry : tag.getList("Hatch", Tag.TAG_COMPOUND)) {
            CompoundTag part = (CompoundTag) entry;
            skin.add(new Step(NbtUtils.readBlockPos(part, "Offset").orElse(BlockPos.ZERO),
                NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), part.getCompound("State"))).turned(turn));
        }
        hatch = List.copyOf(skin);
        deploying = tag.getBoolean("Deploying");
        int count = ToldTicks.count(level, ticks, Math.clamp(tag.getInt("Ticks"), 0, AirstairFlight.OUT), deploying);
        lastTicks = count == ticks ? lastTicks : count;
        ticks = count;
        length = Math.clamp(tag.getInt("Length"), 0, rise);
        legs = tag.contains("Legs") ? Math.min(tag.getFloat("Legs"), AirstairSteps.LEGS_LONGEST) : UNMEASURED;
        held = tag.getBoolean("Held");
        laid = tag.getBoolean("Laid");
        foot = tag.getBoolean("Foot");
        hatchOpen = tag.getBoolean("HatchOpen");
        doorToShut = tag.getBoolean("DoorToShut");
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
