package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.block.DimmingGlassBlock;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

public final class ShipWeather {
    private static final int REACH = 10;
    private static final int ROOF_REACH = 48;
    private static final int SPLASH_DEPTH = 2;
    private static final double FAIR_OVER = 8;
    private static final float BOLTS_SEEN = 0.5F;

    private static List<SableClient.Shelter> shelters = List.of();
    private static int cameraY;

    private ShipWeather() {
    }

    public static void look(Level level, Vec3 camera, float partialTick) {
        cameraY = Mth.floor(camera.y);
        boolean falling = level.getRainLevel(partialTick) > 0;
        shelters = falling ? SableClient.shelters(level, new AABB(camera, camera).inflate(REACH + 1).expandTowards(0, ROOF_REACH, 0), partialTick)
            : List.of();
    }

    public static int fallsTo(Level level, int x, int z, int height) {
        int falls = height;
        for (SableClient.Shelter ship : shelters) {
            falls = Math.max(falls, roof(level, ship, x, z, Math.max(height, cameraY - REACH)));
        }
        return falls;
    }

    private static int roof(Level level, SableClient.Shelter ship, int x, int z, int lowest) {
        AABB bounds = ship.bounds();
        double middleX = x + 0.5;
        double middleZ = z + 0.5;
        if (middleX < bounds.minX || middleX > bounds.maxX || middleZ < bounds.minZ || middleZ > bounds.maxZ) {
            return Integer.MIN_VALUE;
        }
        int top = Math.min(cameraY + ROOF_REACH, Mth.floor(bounds.maxY));
        int bottom = Math.max(lowest, Mth.floor(bounds.minY));
        Vec3 start = ship.among(middleX, top + 0.5, middleZ);
        Vec3 up = ship.up();
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int y = top; y >= bottom; y--) {
            double down = top - y;
            if (keepsOff(level.getBlockState(cell.set(start.x - up.x * down, start.y - up.y * down, start.z - up.z * down)))) {
                return y + 1;
            }
        }
        return Integer.MIN_VALUE;
    }

    public static boolean splashes(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos(x, y, z);
        if (DimmingGlassBlock.lined(level.getBlockState(cell)) || DimmingGlassBlock.lined(level.getBlockState(cell.move(Direction.DOWN)))) {
            return false;
        }
        for (SableClient.Shelter ship : shelters) {
            if (onCanopy(level, ship, x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static boolean onCanopy(Level level, SableClient.Shelter ship, double x, double y, double z) {
        if (!ship.bounds().inflate(SPLASH_DEPTH).contains(x, y, z)) {
            return false;
        }
        Vec3 at = ship.among(x, y, z);
        Vec3 up = ship.up();
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int down = 0; down <= SPLASH_DEPTH; down++) {
            if (DimmingGlassBlock.lined(level.getBlockState(cell.set(at.x - up.x * down, at.y - up.y * down, at.z - up.z * down)))) {
                return true;
            }
        }
        return false;
    }

    private static boolean keepsOff(BlockState state) {
        return state.blocksMotion() || !state.getFluidState().isEmpty();
    }

    public static void strikeBelow(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ClientLevel level && event.getEntity() instanceof LightningBolt && seen(level) < BOLTS_SEEN) {
            event.setCanceled(true);
        }
    }

    public static float seen(ClientLevel level) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        float clouds = level.effects().getCloudHeight();
        if (!camera.isInitialized() || Float.isNaN(clouds) || !SkylinersClientConfig.FAIR_OVER_CLOUDS.get()) {
            return 1;
        }
        double over = (camera.getPosition().y - clouds - CloudlessCabin.CLOUD_DEPTH) / FAIR_OVER;
        double cleared = Mth.clamp(over, 0, 1);
        return (float) (1 - cleared * cleared * (3 - 2 * cleared));
    }
}
