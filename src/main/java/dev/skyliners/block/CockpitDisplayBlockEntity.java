package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.OutsideCamera;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.CockpitKeys.Function;
import dev.skyliners.block.CockpitKeys.Key;
import dev.skyliners.block.CockpitKeys.Keys;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class CockpitDisplayBlockEntity extends BlockEntity implements CameraScreen {
    private static final int TRACK_EVERY = 10;
    private static final int TRACK_POINTS = 480;
    private static final int DEFAULT_RANGE = 1;

    @Nullable
    private Panel panel;
    private Desk desk = Desk.NONE;
    private final Map<Link, BlockPos> links = new EnumMap<>(Link.class);
    private OutsideCamera camera = OutsideCamera.TAIL;
    private int range = DEFAULT_RANGE;
    private final Deque<double[]> track = new ArrayDeque<>();
    private long lastTracked = Long.MIN_VALUE;

    public record Panel(float leftX, float leftZ, float rightX, float rightZ, float bottom, float top, float desk, float leftCut, float rightCut,
                        float leftEnd, float rightEnd) {
        public float width() {
            return (float) Math.hypot(rightX - leftX, rightZ - leftZ);
        }

        public float height() {
            return top - bottom;
        }

        public float slope() {
            return (float) (desk * Math.sqrt(2));
        }

        public boolean onSlope(double across, double up) {
            double cutShare = 1 - up / slope();
            return up >= 0 && up <= slope() && across >= leftCut * cutShare && across <= width() - rightCut * cutShare;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("LeftX", leftX);
            tag.putFloat("LeftZ", leftZ);
            tag.putFloat("RightX", rightX);
            tag.putFloat("RightZ", rightZ);
            tag.putFloat("Bottom", bottom);
            tag.putFloat("Top", top);
            tag.putFloat("Desk", desk);
            tag.putFloat("LeftCut", leftCut);
            tag.putFloat("RightCut", rightCut);
            tag.putFloat("LeftEnd", leftEnd);
            tag.putFloat("RightEnd", rightEnd);
            return tag;
        }

        static Panel load(CompoundTag tag) {
            return new Panel(tag.getFloat("LeftX"), tag.getFloat("LeftZ"), tag.getFloat("RightX"), tag.getFloat("RightZ"), tag.getFloat("Bottom"),
                tag.getFloat("Top"), tag.getFloat("Desk"), tag.getFloat("LeftCut"), tag.getFloat("RightCut"), tag.getFloat("LeftEnd"),
                tag.getFloat("RightEnd"));
        }
    }

    public enum Desk {
        NONE,
        TILLER,
        GROUND,
        AUTOPILOT,
        CAMERA
    }

    public enum Link {
        AUTOPILOT, TILLER, BRAKE, GEAR, CABIN_LIGHTS, SEATBELTS, JUMP_LIGHTS, SHADES, LASER, DROP
    }

    private record Touch(boolean onSlope, double across, double up, double along) {
    }

    public CockpitDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.COCKPIT_DISPLAY_ENTITY.get(), pos, state);
    }

    public void configure(Panel panel, Desk desk, Map<Link, BlockPos> links) {
        this.panel = panel;
        this.desk = desk;
        this.links.clear();
        this.links.putAll(links);
        setChanged();
    }

    @Nullable
    public Panel panel() {
        return panel;
    }

    public Desk desk() {
        return desk;
    }

    public CockpitDisplayBlock.Shows shows() {
        return getBlockState().getValue(CockpitDisplayBlock.SHOWS);
    }

    public Direction facing() {
        return getBlockState().getValue(CockpitDisplayBlock.FACING);
    }

    @Nullable
    public BlockPos linked(Link link) {
        BlockPos offset = links.get(link);
        return offset == null ? null : worldPosition.offset(offset);
    }

    @Nullable
    public AutopilotBlockEntity autopilot() {
        BlockPos at = linked(Link.AUTOPILOT);
        return level != null && at != null && level.getBlockEntity(at) instanceof AutopilotBlockEntity found ? found : null;
    }

    public Keys screenKeys() {
        boolean systems = panel != null && shows() == CockpitDisplayBlock.Shows.SYSTEMS;
        return systems ? CockpitKeys.systems(panel.width(), panel.height(), links.keySet()) : Keys.NONE;
    }

    public boolean cameraKeysOnSlope() {
        return desk == Desk.CAMERA;
    }

    public Keys slopeKeys() {
        return panel == null ? Keys.NONE : CockpitKeys.desk(desk, panel.leftCut(), panel.width() - panel.rightCut(), panel.slope());
    }

    @Override
    public OutsideCamera camera() {
        return camera;
    }

    public int range() {
        return AutopilotScreenBlockEntity.RANGES[range];
    }

    public void record(Vec3 position, long gameTime) {
        if (gameTime - lastTracked < TRACK_EVERY) {
            return;
        }
        lastTracked = gameTime;
        track.addLast(new double[]{position.x, position.z});
        if (track.size() > TRACK_POINTS) {
            track.removeFirst();
        }
    }

    public Iterable<double[]> track() {
        return track;
    }

    public Vec3 point(double x, double y, double z) {
        return Vec3.atBottomCenterOf(worldPosition).add(direction(x, y, z));
    }

    private Vec3 direction(double x, double y, double z) {
        Direction right = facing().getCounterClockWise();
        Direction toward = facing();
        return new Vec3(right.getStepX() * x + toward.getStepX() * z, y, right.getStepZ() * x + toward.getStepZ() * z);
    }

    @Override
    public Vec3 faceMiddle() {
        if (panel == null) {
            return Vec3.atCenterOf(worldPosition);
        }
        return point((panel.leftX + panel.rightX) / 2, (panel.bottom + panel.top) / 2, (panel.leftZ + panel.rightZ) / 2);
    }

    @Override
    public Vec3 faceOut() {
        if (panel == null) {
            return Vec3.atLowerCornerOf(facing().getNormal());
        }
        float width = panel.width();
        return direction(-(panel.rightZ - panel.leftZ) / width, 0, (panel.rightX - panel.leftX) / width);
    }

    private Vec3 faceAcross() {
        float width = panel.width();
        return direction((panel.rightX - panel.leftX) / width, 0, (panel.rightZ - panel.leftZ) / width);
    }

    @Override
    public double faceReach() {
        return panel == null ? 1 : Math.hypot(panel.width(), panel.height()) / 2;
    }

    @Nullable
    private Touch touchAt(Vec3 eye, Vec3 through) {
        if (panel == null) {
            return null;
        }
        Vec3 look = through.subtract(eye);
        Vec3 out = faceOut();
        Vec3 corner = point(panel.leftX, panel.bottom, panel.leftZ);
        Touch screen = onPlane(eye, look, corner, new Vec3(0, 1, 0), out, false);
        if (screen != null && (screen.across() < 0 || screen.across() > panel.width() || screen.up() < 0 || screen.up() > panel.height())) {
            screen = null;
        }
        if (panel.desk <= 0) {
            return screen;
        }
        Vec3 front = corner.add(out.scale(panel.desk)).add(0, -panel.desk, 0);
        Vec3 up = out.scale(-1).add(0, 1, 0).normalize();
        Touch slope = onPlane(eye, look, front, up, out.add(0, 1, 0).normalize(), true);
        if (slope != null && !panel.onSlope(slope.across(), slope.up())) {
            slope = null;
        }
        return screen == null || slope != null && slope.along() < screen.along() ? slope : screen;
    }

    @Nullable
    private Touch onPlane(Vec3 eye, Vec3 look, Vec3 corner, Vec3 up, Vec3 out, boolean onSlope) {
        double facing = look.dot(out);
        if (facing >= 0) {
            return null;
        }
        double along = corner.subtract(eye).dot(out) / facing;
        Vec3 at = eye.add(look.scale(along)).subtract(corner);
        return new Touch(onSlope, at.dot(faceAcross()), at.dot(up), along);
    }

    @Nullable
    static CockpitDisplayBlockEntity touched(Level level, BlockPos part, Vec3 eye, Vec3 through) {
        CockpitDisplayBlockEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos at : round(part)) {
            Touch touch = level.getBlockEntity(at) instanceof CockpitDisplayBlockEntity panel ? panel.touchAt(eye, through) : null;
            if (touch != null && touch.along() < best) {
                best = touch.along();
                nearest = (CockpitDisplayBlockEntity) level.getBlockEntity(at);
            }
        }
        return nearest;
    }

    @Nullable
    static CockpitDisplayBlockEntity holding(Level level, BlockPos part) {
        for (BlockPos at : round(part)) {
            if (level.getBlockEntity(at) instanceof CockpitDisplayBlockEntity panel && panel.standsIn(part)) {
                return panel;
            }
        }
        return null;
    }

    private static Iterable<BlockPos> round(BlockPos part) {
        int reach = CockpitDisplayBlock.HOLDER_REACH;
        return BlockPos.betweenClosed(part.offset(-reach, -CockpitDisplayBlock.ROWS, -reach), part.offset(reach, CockpitDisplayBlock.ROWS, reach));
    }

    boolean standsIn(BlockPos block) {
        if (panel == null) {
            return false;
        }
        int row = block.getY() - worldPosition.getY();
        Vec3 left = point(panel.leftX, 0, panel.leftZ);
        Vec3 right = point(panel.rightX, 0, panel.rightZ);
        if (row < panel.top && row + 1 > panel.bottom) {
            return CockpitDisplayBlock.crossesSquare(left.x, left.z, right.x, right.z, block.getX(), block.getZ());
        }
        if (row >= panel.bottom || row < 0 || panel.desk <= 0) {
            return false;
        }
        Vec3 back = faceOut().scale(-CockpitDisplayBlock.DEPTH);
        Vec3 out = faceOut().scale(panel.desk + CockpitDisplayBlock.DEPTH);
        return CockpitDisplayBlock.crossesBand(left.x + back.x, left.z + back.z, right.x + back.x, right.z + back.z, out.x, out.z, block.getX(),
            block.getZ());
    }

    void dismantle(BlockPos broken) {
        if (level == null) {
            return;
        }
        for (BlockPos at : round(worldPosition)) {
            if (!at.equals(broken) && level.getBlockState(at).getBlock() instanceof CockpitDisplayBlock && standsIn(at)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    boolean touch(ServerLevel level, Vec3 eye, Vec3 through, ServerPlayer player) {
        Touch touch = touchAt(eye, through);
        if (touch == null) {
            return false;
        }
        if (touch.onSlope()) {
            return work(level, slopeKeys().at(touch.across(), touch.up()), touch, player);
        }
        return switch (shows()) {
            case CAMERA -> !cameraKeysOnSlope() && look(CameraButtons.at(List.of(OutsideCamera.values()), touch.across(), touch.up()));
            case MAP -> zoom();
            case SYSTEMS -> work(level, screenKeys().at(touch.across(), touch.up()), touch, player);
            case FLIGHT -> false;
        };
    }

    private boolean work(ServerLevel level, @Nullable Key key, Touch touch, ServerPlayer player) {
        Function function = key == null ? null : key.function();
        if (function != null && function.camera != null) {
            return look(function.camera);
        }
        BlockPos at = function == null ? null : linked(function.link);
        if (at == null) {
            return false;
        }
        if (function.button != null) {
            if (level.getBlockEntity(at) instanceof AutopilotBlockEntity found) {
                found.press(function.button, CockpitKeys.along(key, touch.across(), touch.up()), player);
            }
            return false;
        }
        if (function == Function.TILLER) {
            TillerBlock.steerTo(level, at, player, (int) CockpitKeys.along(key, touch.across(), touch.up()));
            return false;
        }
        level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        return true;
    }

    private boolean look(@Nullable OutsideCamera picked) {
        if (picked == null || picked == camera) {
            return picked != null;
        }
        camera = picked;
        changed();
        return true;
    }

    private boolean zoom() {
        range = (range + 1) % AutopilotScreenBlockEntity.RANGES.length;
        changed();
        return true;
    }

    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (panel != null) {
            tag.put("Panel", panel.save());
        }
        tag.putString("Desk", desk.name());
        CompoundTag linkTag = new CompoundTag();
        links.forEach((link, offset) -> linkTag.putLong(link.name(), offset.asLong()));
        tag.put("Links", linkTag);
        Turning.save(tag, getBlockState());
        tag.putString("Camera", camera.name());
        tag.putInt("Range", range);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        panel = tag.contains("Panel", Tag.TAG_COMPOUND) ? Panel.load(tag.getCompound("Panel")) : null;
        desk = named(Desk.class, tag.getString("Desk"), Desk.NONE);
        links.clear();
        CompoundTag linkTag = tag.getCompound("Links");
        for (Link link : Link.values()) {
            if (linkTag.contains(link.name(), Tag.TAG_LONG)) {
                links.put(link, Turning.turn(BlockPos.of(linkTag.getLong(link.name())), Turning.since(tag, getBlockState())));
            }
        }
        camera = OutsideCamera.named(tag.getString("Camera"), OutsideCamera.TAIL);
        range = Math.floorMod(tag.contains("Range") ? tag.getInt("Range") : DEFAULT_RANGE, AutopilotScreenBlockEntity.RANGES.length);
    }

    private static <E extends Enum<E>> E named(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return fallback;
        }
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
