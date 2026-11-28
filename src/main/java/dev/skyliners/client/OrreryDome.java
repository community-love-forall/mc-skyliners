package dev.skyliners.client;

import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.OrreryBlock;
import dev.skyliners.block.OrreryBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

final class OrreryDome {
    private static final int RESCAN_TICKS = 100;
    private static final int WAYS = 32;
    private static final float[] WAY_COS = new float[WAYS];
    private static final float[] WAY_SIN = new float[WAYS];
    static final float AXIS = 0.5F;
    private static final float TIP_LOOK = 4;
    private static final float SKIN_GROWTH = 2;
    private static final int FLOOR_UNDER_SUN = 8;
    private static final float FLOOR_STEP = 0.75F;
    private static final int COCKPIT_ROWS = 8;
    private static final float COCKPIT_WIDER = 2;
    private static final float SHELL_INSET = 0.1F;
    private static final float NARROWEST = 0.05F;
    private static final Map<OrreryBlockEntity, OrreryDome> DOMES = new WeakHashMap<>();

    static {
        for (int way = 0; way < WAYS; way++) {
            double angle = Mth.TWO_PI * (way + 0.5) / WAYS;
            WAY_COS[way] = (float) Math.cos(angle);
            WAY_SIN[way] = (float) Math.sin(angle);
        }
    }

    record Ring(float y, float radius, float v) {
    }

    private final long found;
    private final double drop;
    private final boolean shaped;
    private final int floor;
    private final float oculus;
    private final float outer;
    private final float[] open;
    private final List<Ring> shell;
    @Nullable
    private final BlockPos autopilot;

    private OrreryDome(long found, double drop, int floor, float oculus, float outer, float[] open, @Nullable BlockPos autopilot) {
        this.found = found;
        this.drop = drop;
        this.shaped = open.length > 0;
        this.floor = floor;
        this.oculus = oculus;
        this.outer = outer;
        this.open = open;
        this.shell = shaped ? shell(floor, open) : List.of();
        this.autopilot = autopilot;
    }

    static OrreryDome of(OrreryBlockEntity orrery, Level level) {
        OrreryDome dome = DOMES.get(orrery);
        long now = level.getGameTime();
        if (dome == null || dome.drop != orrery.drop() || now - dome.found >= RESCAN_TICKS || now < dome.found) {
            dome = find(orrery, level, now);
            DOMES.put(orrery, dome);
        }
        return dome;
    }

    @Nullable
    static Boolean skyNearest() {
        Player player = Minecraft.getInstance().player;
        OrreryBlockEntity nearest = null;
        double least = Double.MAX_VALUE;
        for (OrreryBlockEntity orrery : DOMES.keySet()) {
            double distance = player == null ? 0 : orrery.getBlockPos().distToCenterSqr(player.position());
            if (distance < least && (player == null || orrery.getLevel() == player.level())) {
                least = distance;
                nearest = orrery;
            }
        }
        return nearest == null ? null : DOMES.get(nearest).shaped();
    }

    static OrreryDome known(OrreryBlockEntity orrery) {
        return DOMES.get(orrery);
    }

    boolean shaped() {
        return shaped;
    }

    int floor() {
        return floor;
    }

    float oculus() {
        return oculus;
    }

    float outer() {
        return outer;
    }

    @Nullable
    AutopilotBlockEntity autopilot(Level level) {
        return autopilot != null && level.getBlockEntity(autopilot) instanceof AutopilotBlockEntity found ? found : null;
    }

    List<Ring> shell() {
        return shell;
    }

    float openAt(int row) {
        int index = row - floor - 1;
        return index >= 0 && index < open.length ? open[index] : 0;
    }

    float heightWithin(float radius) {
        Ring below = shell.getFirst();
        for (Ring ring : shell) {
            if (ring.radius() <= radius) {
                float share = below.radius() == ring.radius() ? 0 : (below.radius() - radius) / (below.radius() - ring.radius());
                return Mth.lerp(Mth.clamp(share, 0, 1), below.y(), ring.y());
            }
            below = ring;
        }
        return shell.getLast().y();
    }

    boolean holds(Vector3f eye) {
        if (!shaped) {
            return true;
        }
        double out = Math.hypot(eye.x - AXIS, eye.z - AXIS);
        return out <= outer + COCKPIT_WIDER && eye.y >= floor - COCKPIT_ROWS && eye.y <= 1;
    }

    AABB box(BlockPos mount) {
        double out = outer + COCKPIT_WIDER;
        return new AABB(mount).inflate(out, 0, out).expandTowards(0, floor - COCKPIT_ROWS, 0);
    }

    private static OrreryDome find(OrreryBlockEntity orrery, Level level, long now) {
        BlockPos mount = orrery.getBlockPos();
        int sun = -Mth.floor(orrery.drop());
        float[] skin = new float[WAYS];
        Arrays.fill(skin, TIP_LOOK - SKIN_GROWTH);
        List<Float> rows = new ArrayList<>();
        float above = Float.MAX_VALUE;
        float outer = 0;
        for (int row = 0; row >= sun - FLOOR_UNDER_SUN; row--) {
            float open = row(level, mount, row, skin);
            if (open == Float.MAX_VALUE) {
                break;
            }
            outer = Math.max(outer, widest(skin));
            open = Math.min(open, outer);
            if (row < sun && open < above - FLOOR_STEP) {
                return new OrreryDome(now, orrery.drop(), row, open, outer, bottomUp(rows), controlHead(orrery, level));
            }
            rows.add(open);
            above = open;
        }
        return new OrreryDome(now, orrery.drop(), 0, 0, 0, new float[0], null);
    }

    @Nullable
    private static BlockPos controlHead(OrreryBlockEntity orrery, Level level) {
        BlockPos mount = orrery.getBlockPos();
        BlockPos built = orrery.autopilot();
        if (built != null && level.getBlockEntity(mount.offset(built)) instanceof AutopilotBlockEntity) {
            return mount.offset(built);
        }
        AutopilotBlockEntity nearest = AutopilotBlockEntity.nearest(level, mount.below(Mth.floor(orrery.drop())));
        return nearest != null ? nearest.getBlockPos() : null;
    }

    private static float[] bottomUp(List<Float> topDown) {
        float[] rows = new float[topDown.size()];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = topDown.get(topDown.size() - 1 - i);
        }
        return rows;
    }

    private static float widest(float[] skin) {
        float widest = 0;
        for (float out : skin) {
            widest = Math.max(widest, out);
        }
        return widest;
    }

    private static float row(Level level, BlockPos mount, int row, float[] skin) {
        float nearest = Float.MAX_VALUE;
        for (int way = 0; way < WAYS; way++) {
            nearest = Math.min(nearest, new Look(level, mount, row, way, skin[way] + SKIN_GROWTH).look(skin));
        }
        return nearest;
    }

    private static boolean solid(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return state.getRenderShape() != RenderShape.INVISIBLE && !(state.getBlock() instanceof OrreryBlock);
    }

    private static float nearness(int x, int z) {
        return (float) OrreryBlockEntity.nearAxis(x, z);
    }

    private static final class Look {
        private final Level level;
        private final BlockPos mount;
        private final int row;
        private final int way;
        private final float from;
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

        Look(Level level, BlockPos mount, int row, int way, float from) {
            this.level = level;
            this.mount = mount;
            this.row = row;
            this.way = way;
            this.from = from;
        }

        float look(float[] skin) {
            double dx = -WAY_COS[way];
            double dz = -WAY_SIN[way];
            double px = AXIS - dx * from;
            double pz = AXIS - dz * from;
            int x = Mth.floor(px);
            int z = Mth.floor(pz);
            double stepX = Math.abs(1 / dx);
            double stepZ = Math.abs(1 / dz);
            double nextX = (dx > 0 ? x + 1 - px : px - x) * stepX;
            double nextZ = (dz > 0 ? z + 1 - pz : pz - z) * stepZ;
            double gone = 0;
            boolean inSkin = false;
            int lastX = x;
            int lastZ = z;
            while (gone <= from) {
                boolean solid = solidAt(x, z);
                if (!solid && inSkin) {
                    return nearestAround(lastX, lastZ);
                }
                if (solid && !inSkin) {
                    skin[way] = (float) (from - gone);
                }
                inSkin |= solid;
                lastX = x;
                lastZ = z;
                if (nextX < nextZ) {
                    gone = nextX;
                    nextX += stepX;
                    x += dx > 0 ? 1 : -1;
                } else {
                    gone = nextZ;
                    nextZ += stepZ;
                    z += dz > 0 ? 1 : -1;
                }
            }
            if (!inSkin) {
                skin[way] = from;
            }
            return inSkin ? 0 : Float.MAX_VALUE;
        }

        private float nearestAround(int liningX, int liningZ) {
            float nearest = nearness(liningX, liningZ);
            for (int i = 0; i < 9; i++) {
                int x = liningX + i % 3 - 1;
                int z = liningZ + i / 3 - 1;
                float near = nearness(x, z);
                if (near < nearest && solidAt(x, z)) {
                    nearest = near;
                }
            }
            return nearest;
        }

        private boolean solidAt(int x, int z) {
            return solid(level, at.set(mount.getX() + x, mount.getY() + row, mount.getZ() + z));
        }
    }

    private static List<Ring> shell(int floor, float[] open) {
        int rows = open.length;
        float[] y = new float[rows + 1];
        float[] room = new float[rows + 1];
        for (int seam = 0; seam <= rows; seam++) {
            y[seam] = floor + 1 + seam;
            float under = open[Math.max(0, seam - 1)];
            float over = open[Math.min(rows - 1, seam)];
            room[seam] = Math.max(NARROWEST, Math.min(under, over) - SHELL_INSET);
        }
        y[rows] -= SHELL_INSET;
        List<Integer> kept = new ArrayList<>(List.of(0));
        int from = 0;
        for (int to = 2; to <= rows; to++) {
            if (!straight(y, room, from, to)) {
                from = to - 1;
                kept.add(from);
            }
        }
        kept.add(rows);
        float length = room[rows];
        for (int i = 1; i < kept.size(); i++) {
            length += (float) Math.hypot(y[kept.get(i)] - y[kept.get(i - 1)], room[kept.get(i)] - room[kept.get(i - 1)]);
        }
        List<Ring> rings = new ArrayList<>();
        float along = length;
        for (int i = 0; i < kept.size(); i++) {
            int seam = kept.get(i);
            if (i > 0) {
                int below = kept.get(i - 1);
                along -= (float) Math.hypot(y[seam] - y[below], room[seam] - room[below]);
            }
            rings.add(new Ring(y[seam], room[seam], along / length));
        }
        return List.copyOf(rings);
    }

    private static boolean straight(float[] y, float[] room, int from, int to) {
        for (int seam = from + 1; seam < to; seam++) {
            float share = (y[seam] - y[from]) / (y[to] - y[from]);
            if (room[from] + (room[to] - room[from]) * share > room[seam]) {
                return false;
            }
        }
        return true;
    }
}
