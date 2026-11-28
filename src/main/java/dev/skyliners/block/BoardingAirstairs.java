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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BoardingAirstairs {
    private static final float MOTOR_VOLUME = 0.9F;
    private static final float LATCH_VOLUME = 1.0F;
    private static final float UNLATCH_PITCH = 1.25F;
    static final float REFUSED_VOLUME = 1.0F;
    static final float REFUSED_PITCH = 0.6F;
    private static final float UNMEASURED = -1;

    interface Keeper {
        BlockPos getBlockPos();

        @Nullable
        Level getLevel();

        void sync();

        void setChanged();

        default void doorTo(ServerLevel level, boolean open) {
        }
    }

    record Bay(float hatchInset, int mouth) {
    }

    private final Keeper button;
    private final BlockPos head;
    private final Direction out;
    private final Direction right;
    private final int rise;
    private final int sections;
    private final int width;
    private final Hatch hatch;
    @Nullable
    private final Bay bay;
    private boolean deploying;
    private int ticks;
    private int lastTicks;
    private int length;
    private float legs = UNMEASURED;
    private final StandClear standClear = new StandClear(StandClear.CHIME_ONCE);
    private boolean laid;
    private boolean foot;
    private boolean hatchOpen;
    private boolean doorToShut;

    BoardingAirstairs(Keeper button, BlockPos head, Direction out, Direction right, int rise, int sections, int width,
                      Hatch hatch, @Nullable Bay bay) {
        this.button = button;
        this.head = head;
        this.out = out;
        this.right = right;
        this.rise = rise;
        this.sections = sections;
        this.width = width;
        this.hatch = hatch;
        this.bay = bay;
    }

    boolean down() {
        return deploying;
    }

    boolean held() {
        return standClear.held();
    }

    boolean stowed() {
        return !deploying && ticks == 0 && !hatchOpen;
    }

    Airstairs.Frame frame() {
        return new Airstairs.Frame(button.getBlockPos().offset(head), out, right);
    }

    private BlockPos step(int down, int column) {
        return button.getBlockPos().offset(head).relative(right, column).relative(out, down).below(down);
    }

    @Nullable
    AirstairFlight.Motion motion(float partialTick) {
        if (ticks == 0 && lastTicks == 0 && !hatchOpen) {
            return null;
        }
        float lerped = Mth.lerp(partialTick, lastTicks, ticks);
        if (bay == null) {
            return new AirstairFlight.Motion(lerped, length, rise, sections, width, 0, 1, hatchOpen, true, Math.max(0, legs));
        }
        return new AirstairFlight.Motion(lerped, length, rise, sections, width, bay.hatchInset(), bay.mouth(), hatchOpen, false, sillGap(),
            Math.max(0, legs));
    }

    private float sillGap() {
        Level level = button.getLevel();
        if (level == null) {
            return 0;
        }
        BlockPos sill = button.getBlockPos().offset(head).relative(right, width / 2).below();
        VoxelShape shape = level.getBlockState(sill).getShape(level, sill);
        if (shape.isEmpty()) {
            return 0;
        }
        Direction.Axis axis = out.getAxis();
        double reach = out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(axis) : 1 - shape.min(axis);
        return (float) (1 - reach);
    }

    boolean holds(Level level, BlockPos pos) {
        return laid && level == button.getLevel() && AirstairSteps.holds(this::step, width, laidDown(), pos);
    }

    private int laidDown() {
        return length + (foot ? 1 : 0);
    }

    void go(ServerLevel level, boolean toDown) {
        if (toDown && !deploying) {
            deploy(level);
        } else if (!toDown && deploying) {
            fold(level);
        }
    }

    private void deploy(ServerLevel level) {
        if (ticks == 0) {
            int reach = AirstairSteps.reach(level, this::step, width, rise, cell -> hatch.covers(button.getBlockPos(), cell));
            if (reach < AirstairFlight.shortest(rise, sections)) {
                level.playSound(null, button.getBlockPos(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, REFUSED_VOLUME, REFUSED_PITCH);
                return;
            }
            length = reach;
            legs = AirstairSteps.legs(level, this::step, width, length);
            openHatch(level);
            sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, UNLATCH_PITCH);
        }
        deploying = true;
        standClear.release();
        doorToShut = false;
        button.doorTo(level, true);
        if (ticks < AirstairFlight.OUT) {
            sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
        }
    }

    private boolean someoneOn(ServerLevel level) {
        return AirstairControllerBlockEntity.anyoneIn(level, button.getBlockPos(),
            AirstairSteps.spots(this::step, width, length), AirstairControllerBlockEntity::holds);
    }

    private void fold(ServerLevel level) {
        deploying = false;
        doorToShut = true;
        if (laid && someoneOn(level)) {
            standClear.hold(level, button.getBlockPos());
            return;
        }
        takeUp(level);
        sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
    }

    void tick(ServerLevel level) {
        lastTicks = ticks;
        if (deploying && legs < 0) {
            legs = AirstairSteps.legs(level, this::step, width, length);
            button.sync();
        }
        if (standClear.held()) {
            waitForClear(level);
            return;
        }
        if (deploying && ticks < AirstairFlight.OUT) {
            ticks++;
            if (stepEnds(ticks)) {
                sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
            }
            int rows = AirstairFlight.rowsOut(ticks, length, rise, sections);
            if (rows > 0) {
                AirstairSteps.layTreads(level, this::step, width, rows, out.getOpposite());
                laid = true;
            }
            if (ticks == AirstairFlight.OUT) {
                foot = AirstairSteps.lay(level, this::step, width, length, out.getOpposite());
                laid = true;
                sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, 1.0F);
                button.sync();
            }
            button.setChanged();
        } else if (!deploying && (ticks > 0 || hatchOpen)) {
            ticks = Math.max(0, ticks - 1);
            if (doorToShut && ticks <= AirstairFlight.SLIDE) {
                button.doorTo(level, false);
                doorToShut = false;
            }
            if (stepEnds(ticks)) {
                sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
            }
            if (ticks == 0) {
                closeHatch(level);
                sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, 1.0F);
                button.sync();
            }
            button.setChanged();
        }
    }

    private boolean stepEnds(int at) {
        return at == AirstairFlight.HATCH || at == AirstairFlight.SWING || at == AirstairFlight.EXTEND || bay != null && at == AirstairFlight.SLIDE;
    }

    private void waitForClear(ServerLevel level) {
        if (!standClear.looksAgain(level, button.getBlockPos())) {
            return;
        }
        if (!someoneOn(level)) {
            standClear.release();
            takeUp(level);
            sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME, 1.0F);
            button.sync();
        }
    }

    void clientTick() {
        lastTicks = ticks;
        if (!standClear.held()) {
            ticks = Math.clamp(ticks + (deploying ? 1 : -1), 0, AirstairFlight.OUT);
        }
    }

    private void takeUp(ServerLevel level) {
        AirstairSteps.takeUp(level, this::step, width, laidDown());
        AirstairSteps.takeUpLeftBehind(level, this::step, width, laidDown());
        laid = false;
        foot = false;
    }

    private void openHatch(ServerLevel level) {
        hatch.open(level, button.getBlockPos());
        hatchOpen = true;
    }

    private void closeHatch(ServerLevel level) {
        hatch.close(level, button.getBlockPos());
        hatchOpen = false;
    }

    boolean onGround(ServerLevel level) {
        for (int down = 1; down <= rise; down++) {
            if (groundAt(level, down)) {
                return true;
            }
        }
        return false;
    }

    private boolean groundAt(ServerLevel level, int down) {
        for (int column = 0; column < width; column++) {
            BlockPos step = step(down, column);
            if (solidInWorld(level, step) || solidInWorld(level, step.below())) {
                return true;
            }
        }
        return false;
    }

    private static boolean solidInWorld(ServerLevel level, BlockPos pos) {
        Vec3 at = SableFlight.toWorld(level, Vec3.atCenterOf(pos));
        return AirstairSteps.IN_THE_WAY.test(level.getBlockState(BlockPos.containing(at)));
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, step(1, 0), sound, SoundSource.BLOCKS, volume, pitch);
    }

    void save(CompoundTag tag) {
        tag.put("Head", NbtUtils.writeBlockPos(head));
        tag.putString("Out", out.getSerializedName());
        tag.putString("Right", right.getSerializedName());
        tag.putInt("Rise", rise);
        tag.putInt("Sections", sections);
        tag.putInt("Width", width);
        hatch.save(tag);
        if (bay != null) {
            CompoundTag saved = new CompoundTag();
            saved.putFloat("HatchInset", bay.hatchInset());
            saved.putInt("Mouth", bay.mouth());
            tag.put("Bay", saved);
        }
        tag.putBoolean("Deploying", deploying);
        tag.putInt("Ticks", ticks);
        tag.putInt("Length", length);
        tag.putFloat("Legs", legs);
        standClear.save(tag);
        tag.putBoolean("Laid", laid);
        tag.putBoolean("Foot", foot);
        tag.putBoolean("HatchOpen", hatchOpen);
        tag.putBoolean("DoorToShut", doorToShut);
    }

    static BoardingAirstairs load(Keeper button, @Nullable BoardingAirstairs before, CompoundTag tag, Rotation turn, HolderLookup.Provider registries) {
        Direction out = Direction.byName(tag.getString("Out"));
        Direction right = Direction.byName(tag.getString("Right"));
        Hatch parts = Hatch.load(tag, turn, registries);
        int rise = Math.max(0, tag.getInt("Rise"));
        int width = tag.contains("Width") ? Math.max(1, tag.getInt("Width")) : AirstairFlight.WIDTH;
        CompoundTag saved = tag.getCompound("Bay");
        Bay bay = tag.contains("Bay") ? new Bay(saved.getFloat("HatchInset"), Math.max(1, saved.getInt("Mouth"))) : null;
        BoardingAirstairs stairs = new BoardingAirstairs(button, Turning.turn(NbtUtils.readBlockPos(tag, "Head").orElse(BlockPos.ZERO), turn),
            turn.rotate(out == null ? Direction.NORTH : out), turn.rotate(right == null ? Direction.WEST : right), rise,
            Math.clamp(tag.getInt("Sections"), 1, AirstairFlight.MOST_SECTIONS), width, parts, bay);
        stairs.deploying = tag.getBoolean("Deploying");
        int told = Math.clamp(tag.getInt("Ticks"), 0, AirstairFlight.OUT);
        stairs.ticks = before == null ? told : ToldTicks.count(button.getLevel(), before.ticks, told, stairs.deploying);
        stairs.lastTicks = before != null && stairs.ticks == before.ticks ? before.lastTicks : stairs.ticks;
        stairs.length = Math.clamp(tag.getInt("Length"), 0, rise);
        stairs.legs = tag.contains("Legs") ? Math.min(tag.getFloat("Legs"), AirstairSteps.LEGS_LONGEST) : UNMEASURED;
        stairs.standClear.load(tag);
        stairs.laid = tag.getBoolean("Laid");
        stairs.foot = tag.getBoolean("Foot");
        stairs.hatchOpen = tag.getBoolean("HatchOpen");
        stairs.doorToShut = tag.getBoolean("DoorToShut");
        return stairs;
    }
}
