package dev.skyliners.zerog;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.Loaded;
import dev.skyliners.block.Mount;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class GravitySwitchBlockEntity extends BlockEntity {
    private static final Loaded<GravitySwitchBlockEntity> LOADED = new Loaded<>(GravitySwitchBlockEntity.class, true);
    private static final int REACH_ACROSS = 10;
    private static final int REACH_UP = 8;
    private static final int REACH_DOWN = 4;
    private static final double STILL_ENOUGH = 1;
    private static final double JOLT = 5;
    private static final int SAY_AFTER = 25;
    private static final float SWITCH_VOLUME = 1.0F;
    private static final float VOICE_VOLUME = 1.0F;
    private static final float CLICK_VOLUME = 0.6F;
    private static final float BUZZ_VOLUME = 0.8F;
    private static final float BUZZ_PITCH = 0.5F;
    private static final long NEVER = Long.MAX_VALUE;
    public static Consumer<GravitySwitchBlockEntity> clientTicker = gravitySwitch -> { };

    @Nullable
    private BlockPos from;
    @Nullable
    private BlockPos to;
    @Nullable
    private BlockPos wedgeAxis;
    private float wedgeFrom;
    private float wedgeTo;
    private float inner;
    private boolean fitted;
    private Map<UUID, Vec3> floating = new HashMap<>();
    @Nullable
    private Vec3 lastVelocity;
    private long sayAt = NEVER;

    public GravitySwitchBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.GRAVITY_SWITCH_ENTITY.get(), pos, state);
    }

    public static List<GravitySwitchBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public static boolean weightlessAt(Level level, BlockPos pos) {
        for (GravitySwitchBlockEntity gravitySwitch : loaded(level)) {
            WeightlessRoom room = gravitySwitch.weightless() ? gravitySwitch.room() : null;
            if (room != null && room.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    public boolean weightless() {
        return getBlockState().getValue(GravitySwitchBlock.WEIGHTLESS);
    }

    @Nullable
    public WeightlessRoom room() {
        if (from == null || to == null) {
            return null;
        }
        LedPanelBlockEntity.Wedge wedge = wedgeAxis == null ? null : new LedPanelBlockEntity.Wedge(worldPosition.offset(wedgeAxis), wedgeFrom, wedgeTo);
        return new WeightlessRoom(BoundingBox.fromCorners(worldPosition.offset(from), worldPosition.offset(to)), wedge, inner);
    }

    public void room(BlockPos boxFrom, BlockPos boxTo, BlockPos axis, float bearingFrom, float bearingTo, float out) {
        from = boxFrom;
        to = boxTo;
        wedgeAxis = axis;
        wedgeFrom = bearingFrom;
        wedgeTo = bearingTo;
        inner = out;
        fitted = true;
        setChanged();
    }

    void press(ServerLevel level) {
        level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        switchGravity(level, weightless());
    }

    void switchGravity(ServerLevel level, boolean on) {
        if (on != weightless()) {
            return;
        }
        if (!on && !SkylinersConfig.FREIGHTER_ZERO_GRAVITY.get()) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, BUZZ_VOLUME, BUZZ_PITCH);
            return;
        }
        if (!on && !fitted) {
            measure(level);
        }
        level.setBlock(worldPosition, getBlockState().setValue(GravitySwitchBlock.WEIGHTLESS, !on), Block.UPDATE_ALL);
        SoundEvent sound = on ? SkylinersRegistry.GRAVITY_SWITCH_ON.get() : SkylinersRegistry.GRAVITY_SWITCH_OFF.get();
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, SWITCH_VOLUME, 1.0F);
        lastVelocity = null;
        if (on) {
            letGoOfAll(level);
            sayAt = NEVER;
            say(level, SkylinersRegistry.FREIGHTER_COMPUTER_GRAVITY.get());
        } else {
            sayAt = level.getGameTime() + SAY_AFTER;
        }
    }

    private void say(ServerLevel level, SoundEvent line) {
        WeightlessRoom room = room();
        Vec3 at = room != null ? room.middle() : Vec3.atCenterOf(worldPosition);
        level.playSound(null, at.x, at.y, at.z, line, SoundSource.BLOCKS, VOICE_VOLUME, 1.0F);
    }

    private void measure(Level level) {
        BlockState state = getBlockState();
        boolean onWall = state.getValue(GravitySwitchBlock.MOUNT) == Mount.WALL;
        BlockPos start = onWall ? worldPosition.relative(state.getValue(GravitySwitchBlock.FACING)) : worldPosition;
        int down = run(level, start, Direction.DOWN, REACH_DOWN);
        BlockPos floor = start.below(down);
        int up = run(level, floor, Direction.UP, REACH_UP);
        int[] reach = new int[4];
        for (Direction way : Direction.Plane.HORIZONTAL) {
            int low = run(level, floor, way, REACH_ACROSS);
            int high = up > 0 ? run(level, floor.above(), way, REACH_ACROSS) : 0;
            reach[way.get2DDataValue()] = Math.max(low, high);
        }
        BlockPos low = floor.offset(-reach[Direction.WEST.get2DDataValue()], 0, -reach[Direction.NORTH.get2DDataValue()]);
        BlockPos high = floor.offset(reach[Direction.EAST.get2DDataValue()], up, reach[Direction.SOUTH.get2DDataValue()]);
        from = low.subtract(worldPosition);
        to = high.subtract(worldPosition);
        wedgeAxis = null;
        setChanged();
    }

    private static int run(Level level, BlockPos start, Direction way, int most) {
        BlockPos.MutableBlockPos at = start.mutable();
        for (int open = 0; open < most; open++) {
            at.move(way);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                return open;
            }
        }
        return most;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, GravitySwitchBlockEntity gravitySwitch) {
        if (level instanceof ServerLevel server) {
            gravitySwitch.keepWeightless(server);
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, GravitySwitchBlockEntity gravitySwitch) {
        clientTicker.accept(gravitySwitch);
    }

    private void keepWeightless(ServerLevel level) {
        long now = level.getGameTime();
        Vec3 velocity = SableFlight.velocity(level, Vec3.atCenterOf(worldPosition));
        if (!SkylinersConfig.FREIGHTER_ZERO_GRAVITY.get() || jolted(level, velocity)) {
            switchGravity(level, true);
            return;
        }
        if (now >= sayAt) {
            sayAt = NEVER;
            say(level, SkylinersRegistry.FREIGHTER_COMPUTER_ZERO_GRAVITY.get());
        }
        WeightlessRoom room = room();
        if (room == null) {
            return;
        }
        boolean still = velocity.lengthSqr() < STILL_ENOUGH * STILL_ENOUGH;
        Map<UUID, Vec3> seen = new HashMap<>();
        for (Entity entity : inRoom(level, room)) {
            if (still || entity instanceof Player) {
                seen.put(entity.getUUID(), ZeroGravity.keepFloating(level, entity, floating.get(entity.getUUID()), now));
            }
        }
        floating.keySet().stream().filter(id -> !seen.containsKey(id)).forEach(id -> ZeroGravity.letGo(level.getEntity(id)));
        floating = seen;
    }

    private boolean jolted(ServerLevel level, Vec3 velocity) {
        Vec3 was = lastVelocity;
        lastVelocity = velocity;
        if (was == null) {
            return false;
        }
        double fall = SableFlight.gravity(level, Vec3.atCenterOf(worldPosition)) / level.tickRateManager().tickrate();
        return velocity.subtract(was).add(0, fall, 0).length() > JOLT;
    }

    private List<Entity> inRoom(ServerLevel level, WeightlessRoom room) {
        AABB box = room.bounds();
        Set<Entity> near = new LinkedHashSet<>(level.getEntities((Entity) null, box, ZeroGravity::floats));
        if (SableFlight.aboard(level, box.getCenter())) {
            near.addAll(level.getEntities((Entity) null, inWorld(level, box), ZeroGravity::floats));
        }
        return near.stream()
            .filter(entity -> room.contains(SableFlight.toPlot(level, worldPosition, entity.getBoundingBox().getCenter(), false)))
            .toList();
    }

    private static AABB inWorld(Level level, AABB box) {
        AABB round = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = SableFlight.toWorld(level, new Vec3((corner & 1) == 0 ? box.minX : box.maxX, (corner & 2) == 0 ? box.minY : box.maxY,
                (corner & 4) == 0 ? box.minZ : box.maxZ));
            round = round == null ? new AABB(at, at) : round.minmax(new AABB(at, at));
        }
        return round;
    }

    private void letGoOfAll(ServerLevel level) {
        floating.keySet().forEach(id -> ZeroGravity.letGo(level.getEntity(id)));
        floating = new HashMap<>();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) {
            letGoOfAll(server);
        }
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
        if (from != null && to != null) {
            Turning.save(tag, getBlockState());
            tag.put("From", NbtUtils.writeBlockPos(from));
            tag.put("To", NbtUtils.writeBlockPos(to));
        }
        if (wedgeAxis != null) {
            tag.put("WedgeAxis", NbtUtils.writeBlockPos(wedgeAxis));
            tag.putFloat("WedgeFrom", wedgeFrom);
            tag.putFloat("WedgeTo", wedgeTo);
            tag.putFloat("Inner", inner);
        }
        tag.putBoolean("Fitted", fitted);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        from = Turning.turn(NbtUtils.readBlockPos(tag, "From").orElse(null), turn);
        to = Turning.turn(NbtUtils.readBlockPos(tag, "To").orElse(null), turn);
        wedgeAxis = Turning.turn(NbtUtils.readBlockPos(tag, "WedgeAxis").orElse(null), turn);
        wedgeFrom = wedgeAxis == null ? 0 : LedPanelBlockEntity.Wedge.turned(tag.getFloat("WedgeFrom"), turn);
        wedgeTo = wedgeAxis == null ? 0 : LedPanelBlockEntity.Wedge.turned(tag.getFloat("WedgeTo"), turn);
        inner = wedgeAxis == null ? 0 : tag.getFloat("Inner");
        fitted = tag.getBoolean("Fitted");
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
