package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.VoiceLength;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BoardingRamp {
    public static final int PRESSURE = 10;
    public static final int SWUNG = 80;
    public static final int OUT = 90;
    private static final int CHIME_AGAIN_TICKS = 40;
    public static final float THICKNESS = 0.25F;
    public static final double FOOT_CLEAR = THICKNESS / 2 + 0.01;
    private static final double SOLID_UNDER = RampPlateBlock.HIGHEST / (double) RampDeckBlock.FULL;
    private static final double STANDING_ON = 0.25;
    private static final int FOOT_ROWS = 2;
    private static final int UNREACHABLE = -1;
    private static final double UPPER_TOP_MIDDLE = 0.75;
    private static final double LOWER_TOP_MIDDLE = 0.25;
    private static final double ROOM_MIDDLE = 0.5;
    private static final double UPPER_END = 0.5;
    private static final double LOWER_END = 0;
    private static final double STEP_UP = 0.55;
    private static final double IN_THE_HATCH = 0.05;
    private static final int PLATE_UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final float LATCH_VOLUME = 1.0F;
    private static final float STEAM_VOLUME = 1.0F;
    private static final float SECOND_STEAM_VOLUME = 0.6F;
    private static final float HYDRAULICS_VOLUME = 1.0F;
    private static final float THUD_VOLUME = 1.0F;
    private static final float VOICE_VOLUME = 0.8F;
    private static final int VOICE_LONGEST = 90;
    private static final float UNLATCH_PITCH = 1.25F;
    private static final int STEAM_PUFFS = 2;
    private static final int[] EDGES = {-1, 1};
    private static final double STEAM_SPEED = 0.08;
    private static final Predicate<BlockState> IN_THE_WAY = state -> !state.isAir() && !state.canBeReplaced()
        && !(state.getBlock() instanceof RampDeckBlock) && !(state.getBlock() instanceof RampPlateBlock);

    interface Keeper {
        BlockPos getBlockPos();

        @Nullable
        Level getLevel();

        void sync();

        void setChanged();
    }

    public record Frame(BlockPos head, Direction out, int width, int rise) {
        public int run() {
            return 2 * rise;
        }

        public double length() {
            return Math.hypot(run(), rise);
        }

        public double slope() {
            return Math.toDegrees(Math.atan2(rise - FOOT_CLEAR, run()));
        }

        public Direction right() {
            return out.getCounterClockWise();
        }
    }

    public record Drawn(int frames, double at, double back, double jump) {
    }

    public static Supplier<Drawn> clientDrawn = () -> null;

    private final Keeper panel;
    private final Frame frame;
    private final Hatch hatch;
    private boolean deploying;
    private int ticks;
    private int lastTicks;
    private final StandClear standClear = new StandClear(CHIME_AGAIN_TICKS);
    private int[] rowsOut;
    private List<Cell> cells;
    private boolean laid;
    private boolean hatchOpen;

    BoardingRamp(Keeper panel, Frame frame, Hatch hatch) {
        this.panel = panel;
        this.frame = frame;
        this.hatch = hatch;
        reachTo(wholeRun(frame));
    }

    private static int[] wholeRun(Frame frame) {
        int[] rows = new int[frame.width()];
        Arrays.fill(rows, frame.run());
        return rows;
    }

    public Frame frame() {
        return frame;
    }

    public BlockState floor() {
        return hatch.top();
    }

    public boolean down() {
        return deploying;
    }

    boolean held() {
        return standClear.held();
    }

    boolean landed() {
        return laid;
    }

    boolean stowed() {
        return !deploying && ticks == 0 && !hatchOpen;
    }

    public float ticks(float partialTick) {
        return Mth.lerp(partialTick, lastTicks, ticks);
    }

    public double angle(double at) {
        double share = Math.clamp((at - PRESSURE) / (double) (SWUNG - PRESSURE), 0, 1);
        return frame.slope() * share * share * (3 - 2 * share);
    }

    public double length(int column, double at) {
        double whole = frame.length();
        double share = rowsOut[column] < frame.run() ? Math.clamp(at / PRESSURE, 0, 1) : Math.clamp((at - SWUNG) / (OUT - SWUNG), 0, 1);
        return whole + (whole * rowsOut[column] / frame.run() - whole) * share;
    }

    private double longest(int at) {
        double longest = 0;
        for (int column = 0; column < frame.width(); column++) {
            longest = Math.max(longest, length(column, at));
        }
        return longest;
    }

    public boolean hatchOpen() {
        return hatchOpen;
    }

    private BlockPos deck(int out, int column) {
        return panel.getBlockPos().offset(deckFromPanel(out, column));
    }

    private BlockPos deckFromPanel(int out, int column) {
        return frame.head().relative(frame.out(), out).below(out / 2).relative(frame.right(), column);
    }

    private int firstColumn() {
        return -(frame.width() / 2);
    }

    private record Cell(int out, BlockPos fromPanel) {
    }

    private void reachTo(int[] rows) {
        rowsOut = rows;
        List<Cell> deck = new ArrayList<>();
        for (int column = 0; column < frame.width(); column++) {
            for (int out = 0; out < rows[column]; out++) {
                deck.add(new Cell(out, deckFromPanel(out, firstColumn() + column)));
            }
        }
        cells = List.copyOf(deck);
    }

    private BlockPos at(Cell cell) {
        return panel.getBlockPos().offset(cell.fromPanel());
    }

    private static double topMiddle(int out) {
        return out % 2 == 0 ? UPPER_TOP_MIDDLE : LOWER_TOP_MIDDLE;
    }

    boolean holds(Level level, BlockPos pos) {
        if (level != panel.getLevel()) {
            return false;
        }
        if (!laid) {
            return hatchOpen && plateAt(ticks).containsKey(pos);
        }
        BlockPos fromPanel = pos.subtract(panel.getBlockPos());
        return cells.stream().anyMatch(cell -> cell.fromPanel().equals(fromPanel));
    }

    boolean go(ServerLevel level, boolean toDown) {
        if (toDown && !deploying) {
            return deploy(level);
        }
        if (!toDown && deploying) {
            fold(level);
        }
        return true;
    }

    private boolean deploy(ServerLevel level) {
        boolean shut = ticks == 0 && !hatchOpen;
        if (shut && !meetsTheGround(level)) {
            level.playSound(null, panel.getBlockPos(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, BoardingAirstairs.REFUSED_VOLUME,
                BoardingAirstairs.REFUSED_PITCH);
            return false;
        }
        deploying = true;
        standClear.release();
        if (shut && someoneIn(level, plateSpots())) {
            waitFor(level);
        } else if (shut) {
            unlatch(level);
        } else if (swinging()) {
            sound(level, SkylinersRegistry.RAMP_HYDRAULICS.get(), HYDRAULICS_VOLUME, 1.0F);
        }
        return true;
    }

    private boolean meetsTheGround(ServerLevel level) {
        int[] measured = new int[frame.width()];
        for (int column = 0; column < measured.length; column++) {
            measured[column] = reachIn(level, firstColumn() + column);
            if (Math.abs(measured[column] - frame.run()) > FOOT_ROWS) {
                return false;
            }
        }
        reachTo(measured);
        return clear(level);
    }

    private void unlatch(ServerLevel level) {
        openHatch(level);
        setPlate(level, plateAt(ticks));
        sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, UNLATCH_PITCH);
        sound(level, SkylinersRegistry.RAMP_STEAM.get(), STEAM_VOLUME, 1.0F);
        sayLowering(level);
        panel.sync();
    }

    private void sayLowering(ServerLevel level) {
        level.playSound(null, panel.getBlockPos(), SkylinersRegistry.FREIGHTER_COMPUTER_RAMP_LOWERING.get(), SoundSource.BLOCKS,
            VOICE_VOLUME, 1.0F);
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, panel.getBlockPos(), Craft.FREIGHTER);
        if (freighter != null) {
            freighter.holdFloor(VoiceLength.ticks(SkylinersRegistry.FREIGHTER_COMPUTER_RAMP_LOWERING, VOICE_LONGEST));
        }
    }

    private void fold(ServerLevel level) {
        deploying = false;
        standClear.release();
        if (laid && someoneIn(level, deckSpots())) {
            waitFor(level);
            return;
        }
        takeUp(level);
        if (swinging()) {
            sound(level, SkylinersRegistry.RAMP_HYDRAULICS.get(), HYDRAULICS_VOLUME, 1.0F);
        }
    }

    private boolean swinging() {
        return ticks > PRESSURE && ticks < SWUNG;
    }

    private void waitFor(ServerLevel level) {
        standClear.hold(level, chimeFrom());
    }

    BlockPos chimeFrom() {
        return deck(frame.run() / 2, 0);
    }

    void tick(ServerLevel level) {
        lastTicks = ticks;
        if (standClear.held()) {
            waitForClear(level);
            return;
        }
        if (deploying && ticks < OUT) {
            if (inTheWayComingDown(level)) {
                hold(level);
                return;
            }
            ticks++;
            arrive(level, ticks);
            panel.setChanged();
        } else if (!deploying && (ticks > 0 || hatchOpen)) {
            if (inTheWayGoingUp(level)) {
                hold(level);
                return;
            }
            ticks = Math.max(0, ticks - 1);
            leave(level, ticks);
            panel.setChanged();
        }
    }

    private void hold(ServerLevel level) {
        waitFor(level);
        panel.sync();
    }

    private boolean someoneIn(ServerLevel level, List<AABB> spots) {
        BlockPos at = panel.getBlockPos();
        return AirstairControllerBlockEntity.anyoneIn(level, at, spots, AirstairControllerBlockEntity::holds);
    }

    private boolean inTheWayComingDown(ServerLevel level) {
        return anyoneInTheSwing(level, ticks, ticks + 1)
            || ticks >= SWUNG && someoneIn(level, footRunSpots());
    }

    private boolean inTheWayGoingUp(ServerLevel level) {
        return ticks <= 1 ? someoneIn(level, hatchSpots()) : anyoneInTheSwing(level, ticks, ticks - 1);
    }

    private void arrive(ServerLevel level, int at) {
        setPlate(level, at == OUT ? Map.of() : plateAt(at));
        if (at == PRESSURE) {
            sound(level, SkylinersRegistry.RAMP_HYDRAULICS.get(), HYDRAULICS_VOLUME, 1.0F);
        } else if (at == SWUNG) {
            sound(level, SkylinersRegistry.RAMP_THUD.get(), THUD_VOLUME, 1.0F);
            sound(level, SkylinersRegistry.RAMP_STEAM.get(), SECOND_STEAM_VOLUME, 1.0F);
        } else if (at == OUT) {
            lay(level);
            panel.sync();
        }
    }

    private void leave(ServerLevel level, int at) {
        setPlate(level, at == 0 ? Map.of() : plateAt(at));
        if (at == SWUNG) {
            sound(level, SkylinersRegistry.RAMP_HYDRAULICS.get(), HYDRAULICS_VOLUME, 1.0F);
        } else if (at == PRESSURE) {
            sound(level, SkylinersRegistry.RAMP_STEAM.get(), STEAM_VOLUME, 1.0F);
        } else if (at == 0) {
            closeHatch(level);
            sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME, 1.0F);
            panel.sync();
        }
    }

    private void waitForClear(ServerLevel level) {
        if (!standClear.looksAgain(level, chimeFrom())) {
            return;
        }
        boolean opening = deploying && ticks == 0 && !hatchOpen;
        if (stillInTheWay(level, opening)) {
            return;
        }
        standClear.release();
        if (opening) {
            unlatch(level);
        } else if (!deploying && laid) {
            takeUp(level);
        }
        if (swinging()) {
            sound(level, SkylinersRegistry.RAMP_HYDRAULICS.get(), HYDRAULICS_VOLUME, 1.0F);
        }
        panel.sync();
    }

    private boolean stillInTheWay(ServerLevel level, boolean opening) {
        if (opening) {
            return someoneIn(level, plateSpots());
        }
        if (deploying) {
            return inTheWayComingDown(level);
        }
        return laid ? someoneIn(level, deckSpots()) : inTheWayGoingUp(level);
    }

    void clientTick() {
        lastTicks = ticks;
        if (standClear.held()) {
            return;
        }
        ticks = Math.clamp(ticks + (deploying ? 1 : -1), 0, OUT);
        boolean steaming = hatchOpen && ticks < PRESSURE && ticks != lastTicks;
        if (steaming || deploying && ticks > SWUNG && ticks < OUT) {
            steam();
        }
    }

    private void steam() {
        Level level = panel.getLevel();
        if (level == null) {
            return;
        }
        Direction right = frame.right();
        Vec3 head = Vec3.atCenterOf(panel.getBlockPos().offset(frame.head())).add(0, 0.5, 0);
        double side = frame.width() / 2.0;
        for (int puff = 0; puff < STEAM_PUFFS; puff++) {
            for (int edge : EDGES) {
                double along = level.random.nextDouble() * 2;
                Vec3 at = head.add(right.getStepX() * side * edge + frame.out().getStepX() * along, 0,
                    right.getStepZ() * side * edge + frame.out().getStepZ() * along);
                level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, right.getStepX() * STEAM_SPEED * edge, STEAM_SPEED / 2,
                    right.getStepZ() * STEAM_SPEED * edge);
            }
        }
    }

    private boolean clear(ServerLevel level) {
        for (Cell cell : cells) {
            BlockPos at = at(cell);
            if (inTheWay(level, at, topMiddle(cell.out())) || inTheWay(level, at.above(), ROOM_MIDDLE)) {
                return false;
            }
        }
        return true;
    }

    private static Vec3 spot(BlockPos cell, double height) {
        return Vec3.atBottomCenterOf(cell).add(0, height, 0);
    }

    private boolean inHatch(Vec3 spot) {
        return hatch.covers(panel.getBlockPos(), BlockPos.containing(spot));
    }

    private boolean inTheWay(ServerLevel level, BlockPos cell, double height) {
        Vec3 aboard = spot(cell, height);
        if (inHatch(aboard)) {
            return false;
        }
        Vec3 point = SableFlight.toWorld(level, aboard);
        BlockPos found = SableFlight.find(level, point, IN_THE_WAY);
        if (found == null) {
            return false;
        }
        VoxelShape shape = level.getBlockState(found).getCollisionShape(level, found);
        return shape.isEmpty() || !found.equals(BlockPos.containing(point)) || point.y - found.getY() <= shape.max(Direction.Axis.Y);
    }

    private boolean groundAt(ServerLevel level, BlockPos cell, double height) {
        Vec3 aboard = spot(cell, height);
        if (inHatch(aboard)) {
            return false;
        }
        Vec3 point = SableFlight.toWorld(level, aboard);
        BlockPos at = BlockPos.containing(point);
        BlockState ground = level.getBlockState(at);
        VoxelShape shape = ground.getCollisionShape(level, at);
        return IN_THE_WAY.test(ground) && !shape.isEmpty() && point.y - at.getY() <= shape.max(Direction.Axis.Y);
    }

    private int reachIn(ServerLevel level, int across) {
        int most = frame.run() + FOOT_ROWS;
        for (int out = Math.max(0, frame.run() - FOOT_ROWS - 1); out <= most; out++) {
            if (groundAt(level, deck(out, across), topMiddle(out))) {
                return tooHighToStepOnto(level, across, out) ? UNREACHABLE : out;
            }
        }
        return most + 1;
    }

    private boolean tooHighToStepOnto(ServerLevel level, int across, int out) {
        BlockPos last = deck(out - 1, across);
        BlockPos next = deck(out, across);
        double end = last.getY() + ((out - 1) % 2 == 0 ? UPPER_END : LOWER_END);
        return groundAt(level, next, end + STEP_UP - next.getY());
    }

    private List<AABB> deckSpots() {
        return cells.stream().map(cell -> AABB.encapsulatingFullBlocks(at(cell), at(cell).above(2))).toList();
    }

    private List<AABB> footRunSpots() {
        return cells.stream().filter(cell -> cell.out() >= frame.run()).map(cell -> new AABB(at(cell))).toList();
    }

    private List<AABB> plateSpots() {
        BlockPos left = deck(0, firstColumn()).above();
        BlockPos right = deck(0, firstColumn() + frame.width() - 1).relative(frame.out(), (int) Math.ceil(frame.length()) - 1).above(2);
        return List.of(AABB.encapsulatingFullBlocks(left, right));
    }

    private void lay(ServerLevel level) {
        BlockState block = SkylinersRegistry.RAMP_DECK.get().defaultBlockState();
        Direction up = frame.out().getOpposite();
        for (Cell cell : cells) {
            RampDeckBlock.Half half = cell.out() % 2 == 0 ? RampDeckBlock.Half.UPPER : RampDeckBlock.Half.LOWER;
            if (level.getBlockState(at(cell)).canBeReplaced()) {
                level.setBlock(at(cell), RampDeckBlock.deck(block, up, half), Block.UPDATE_ALL);
            }
        }
        laid = true;
    }

    private void takeUp(ServerLevel level) {
        for (Cell cell : cells) {
            BlockPos at = at(cell);
            takeUpAt(level, at, RampDeckBlock.class);
            BlockPos world = BlockPos.containing(SableFlight.toWorld(level, Vec3.atCenterOf(at)));
            if (!world.equals(at) && level.isLoaded(world)) {
                takeUpAt(level, world, RampDeckBlock.class);
            }
        }
        laid = false;
        if (hatchOpen) {
            setPlate(level, plateAt(ticks));
        }
    }

    void takeAwaySwinging(ServerLevel level) {
        if (hatchOpen && !laid) {
            setPlate(level, Map.of());
        }
    }

    private static void takeUpAt(ServerLevel level, BlockPos at, Class<? extends Block> kind) {
        if (kind.isInstance(level.getBlockState(at).getBlock())) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private Map<BlockPos, BlockState> plateAt(int at) {
        Map<BlockPos, BlockState> plate = new HashMap<>();
        double angle = angle(at);
        for (int column = 0; column < frame.width(); column++) {
            plateColumn(plate, firstColumn() + column, Math.round(length(column, at) * Math.cos(Math.toRadians(angle))), angle);
        }
        return plate;
    }

    private void plateColumn(Map<BlockPos, BlockState> plate, int across, long runs, double angle) {
        double fall = Math.tan(Math.toRadians(angle));
        int drop = (int) Math.round(fall * RampDeckBlock.FULL);
        BlockState base = SkylinersRegistry.RAMP_PLATE.get().defaultBlockState();
        Direction up = frame.out().getOpposite();
        for (int out = 0; out < runs; out++) {
            double near = -out * fall * RampDeckBlock.FULL;
            int row = (int) Math.ceil(near / RampDeckBlock.FULL);
            int top = (int) Math.round(near - RampDeckBlock.FULL * (row - 1));
            if (top <= 0) {
                row--;
                top += RampDeckBlock.FULL;
            }
            plateBlock(plate, across, out, row, RampPlateBlock.plate(base, up, top, drop));
            if (RampDeckBlock.dipsOut(top, drop)) {
                plateBlock(plate, across, out, row - 1, RampPlateBlock.plate(base, up, top + RampDeckBlock.FULL, drop));
            }
        }
    }

    private void plateBlock(Map<BlockPos, BlockState> plate, int across, int out, int row, @Nullable BlockState block) {
        if (block != null) {
            plate.put(panel.getBlockPos().offset(frame.head()).relative(frame.out(), out).above(row).relative(frame.right(), across), block);
        }
    }

    private void setPlate(ServerLevel level, Map<BlockPos, BlockState> plate) {
        BlockPos head = panel.getBlockPos().offset(frame.head());
        int runs = (int) Math.ceil(frame.length()) + FOOT_ROWS;
        for (int out = 0; out <= runs; out++) {
            for (int row = -frame.rise() - 1; row <= 0; row++) {
                setPlateRow(level, plate, head.relative(frame.out(), out).above(row), plate.isEmpty());
            }
        }
    }

    private void setPlateRow(ServerLevel level, Map<BlockPos, BlockState> plate, BlockPos middle, boolean leftovers) {
        for (int column = firstColumn(); column < firstColumn() + frame.width(); column++) {
            BlockPos at = middle.relative(frame.right(), column);
            BlockPos world = leftovers ? BlockPos.containing(SableFlight.toWorld(level, Vec3.atCenterOf(at))) : at;
            if (!world.equals(at) && level.isLoaded(world)) {
                takeUpAt(level, world, RampPlateBlock.class);
            }
            BlockState there = level.getBlockState(at);
            BlockState wanted = plate.get(at);
            boolean ours = there.getBlock() instanceof RampPlateBlock;
            if (wanted != null && there != wanted && (ours || there.canBeReplaced())) {
                level.setBlock(at, wanted, PLATE_UPDATE);
            } else if (wanted == null && ours) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), PLATE_UPDATE);
            }
        }
    }

    private boolean anyoneInTheSwing(ServerLevel level, int from, int to) {
        double before = Math.tan(Math.toRadians(angle(from)));
        double after = Math.tan(Math.toRadians(angle(to)));
        if (before == after) {
            return false;
        }
        double reach = longest(to) * Math.cos(Math.atan(Math.min(before, after)));
        Vec3 out = Vec3.atLowerCornerOf(frame.out().getNormal());
        Vec3 hinge = Vec3.atBottomCenterOf(panel.getBlockPos().offset(frame.head()).above()).subtract(out.scale(0.5));
        Vec3 middle = SableFlight.toWorld(level, hinge.add(out.scale(reach / 2)).add(0, -frame.rise() / 2.0, 0));
        AABB near = new AABB(middle, middle).inflate(reach / 2 + frame.rise() + frame.width());
        List<LivingEntity> standing = level.getEntitiesOfClass(
            LivingEntity.class, near, AirstairControllerBlockEntity::holds);
        for (LivingEntity entity : standing) {
            Vec3 centre = SableFlight.toPlot(level, panel.getBlockPos(), entity.getBoundingBox().getCenter(), false).subtract(hinge);
            if (inTheSwing(entity, centre, reach, before, after)) {
                return true;
            }
        }
        return false;
    }

    private boolean inTheSwing(LivingEntity entity, Vec3 centre, double reach, double before, double after) {
        double along = centre.dot(Vec3.atLowerCornerOf(frame.out().getNormal()));
        double across = centre.dot(Vec3.atLowerCornerOf(frame.right().getNormal()));
        double half = entity.getBbWidth() / 2;
        if (Math.abs(across) >= frame.width() / 2.0 + half || along <= -half || along - half >= reach) {
            return false;
        }
        double feet = centre.y - entity.getBbHeight() / 2;
        double head = feet + entity.getBbHeight();
        double nearSide = Math.max(0, along - half);
        double farSide = Math.min(reach, along + half);
        if (after > before) {
            return feet < -nearSide * before - STANDING_ON && head > -farSide * after - SOLID_UNDER;
        }
        return along > 0 && feet < -STANDING_ON / 2 && feet < -nearSide * after + STANDING_ON && head > -farSide * before - SOLID_UNDER;
    }

    private List<AABB> hatchSpots() {
        return hatch.cells(panel.getBlockPos()).stream().map(cell -> new AABB(cell).deflate(IN_THE_HATCH)).toList();
    }

    private void openHatch(ServerLevel level) {
        hatch.open(level, panel.getBlockPos());
        hatchOpen = true;
    }

    private void closeHatch(ServerLevel level) {
        hatch.close(level, panel.getBlockPos());
        hatchOpen = false;
    }

    boolean groundUnderFoot(ServerLevel level) {
        if (noGroundIn(level, 0)) {
            return false;
        }
        for (int across = firstColumn(); across < firstColumn() + frame.width(); across++) {
            if (across != 0 && noGroundIn(level, across)) {
                return false;
            }
        }
        return true;
    }

    private boolean noGroundIn(ServerLevel level, int across) {
        return reachIn(level, across) > frame.run() + FOOT_ROWS;
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, panel.getBlockPos().offset(frame.head()), sound, SoundSource.BLOCKS, volume, pitch);
    }

    void save(CompoundTag tag) {
        tag.put("Head", NbtUtils.writeBlockPos(frame.head()));
        tag.putString("Out", frame.out().getSerializedName());
        tag.putInt("Width", frame.width());
        tag.putInt("Rise", frame.rise());
        hatch.save(tag);
        tag.putBoolean("Deploying", deploying);
        tag.putInt("Ticks", ticks);
        standClear.save(tag);
        tag.putBoolean("Laid", laid);
        tag.putBoolean("HatchOpen", hatchOpen);
        tag.putIntArray("Reach", rowsOut);
    }

    private static int[] savedReach(CompoundTag tag, Frame frame) {
        int[] saved = tag.getIntArray("Reach");
        if (saved.length != frame.width()) {
            return wholeRun(frame);
        }
        return Arrays.stream(saved).map(rows -> Math.clamp(rows, frame.run() - FOOT_ROWS, frame.run() + FOOT_ROWS)).toArray();
    }

    static BoardingRamp load(Keeper panel, @Nullable BoardingRamp before, CompoundTag tag, Rotation turn, HolderLookup.Provider registries) {
        Direction out = Direction.byName(tag.getString("Out"));
        Direction saved = out == null || out.getAxis().isVertical() ? Direction.EAST : out;
        Frame frame = new Frame(Turning.turn(NbtUtils.readBlockPos(tag, "Head").orElse(BlockPos.ZERO), turn), turn.rotate(saved),
            Math.max(1, tag.getInt("Width")), Math.max(1, tag.getInt("Rise")));
        BoardingRamp ramp = new BoardingRamp(panel, frame, Hatch.load(tag, turn, registries));
        ramp.deploying = tag.getBoolean("Deploying");
        ramp.standClear.load(tag);
        int told = Math.clamp(tag.getInt("Ticks"), 0, OUT);
        ramp.ticks = before == null || ramp.standClear.held() ? told : ToldTicks.count(panel.getLevel(), before.ticks, told, ramp.deploying);
        ramp.lastTicks = before != null && ramp.ticks == before.ticks ? before.lastTicks : ramp.ticks;
        ramp.laid = tag.getBoolean("Laid");
        ramp.hatchOpen = tag.getBoolean("HatchOpen");
        ramp.reachTo(savedReach(tag, frame));
        return ramp;
    }
}
