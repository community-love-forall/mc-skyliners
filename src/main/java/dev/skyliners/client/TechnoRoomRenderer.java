package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CockpitGlassBlock;
import dev.skyliners.block.TechnoDeckBlockEntity;
import it.unimi.dsi.fastutil.HashCommon;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

public class TechnoRoomRenderer implements BlockEntityRenderer<TechnoDeckBlockEntity> {
    private static final int SQUARE = 2;
    private static final float LIFT = 0.02F;
    private static final float INSET = 0.1F;
    private static final int FULL = (1 << SQUARE * SQUARE) - 1;
    private static final int LOOK_EVERY = 40;
    private static final int BUILD_TICK = 300;
    private static final float FLASH_TICKS = 2;
    private static final int FLASH_BEATS = 16;
    private static final float SCRATCH_FLASH_TICKS = 17;
    private static final float SCRATCH_FLICKER = 3;
    private static final int BEAMS = 3;
    private static final float BEAM_HEIGHT = 1.2F;
    private static final float BEAM_THICK = 0.05F;
    private static final float SWEEP = 0.07F;
    private static final int[] PALETTE = {0xFFFF2BD6, 0xFF2BE6FF, 0xFFFFE82B, 0xFF5BFF2B, 0xFFFF6A2B, 0xFF8A2BFF};
    private static final int DARK = 0xFF100818;
    private static final int FLASH = 0xFFF8F8FF;

    private final Map<TechnoDeckBlockEntity, Floor> floors = new WeakHashMap<>();

    private record Floor(long seen, int[] tiles) {
    }

    @Override
    public void render(TechnoDeckBlockEntity deck, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float at = TechnoRoom.playing(deck, partialTick);
        BlockPos from = deck.roomFrom();
        BlockPos to = deck.roomTo();
        if (at < 0 || from == null || to == null) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(FlatQuads.WHITE));
        PoseStack.Pose last = pose.last();
        int beat = (int) (at / TechnoRoom.BEAT_TICKS);
        boolean dropped = at >= TechnoRoom.DROP_TICK;
        floor(consumer, last, from, to, at, beat, dropped, danceFloor(deck, from, to));
        if (dropped) {
            beams(consumer, last, deck, from, to, at);
            flash(consumer, last, from, to, at, beat);
        }
        scratchFlash(consumer, last, from, to, deck, partialTick);
    }

    private static void scratchFlash(VertexConsumer consumer, PoseStack.Pose pose, BlockPos from, BlockPos to, TechnoDeckBlockEntity deck,
                                     float partialTick) {
        float ago = (float) (DrawingClock.gameTime(partialTick) - deck.scratchedAt());
        if (ago < 0 || ago > SCRATCH_FLASH_TICKS || (int) (ago / SCRATCH_FLICKER) % 2 == 1) {
            return;
        }
        int colour = PALETTE[(int) (ago / SCRATCH_FLICKER / 2) % PALETTE.length];
        ceiling(consumer, pose, from, to, colour);
    }

    private int[] danceFloor(TechnoDeckBlockEntity deck, BlockPos from, BlockPos to) {
        Level level = deck.getLevel();
        long now = level == null ? 0 : level.getGameTime();
        Floor floor = floors.get(deck);
        if (floor == null || now - floor.seen() >= LOOK_EVERY || now < floor.seen()) {
            floor = new Floor(now, tilesOn(level, deck.getBlockPos(), from, to));
            floors.put(deck, floor);
        }
        return floor.tiles();
    }

    private static int[] tilesOn(@Nullable Level level, BlockPos deck, BlockPos from, BlockPos to) {
        int along = (to.getZ() + 1 - from.getZ()) / SQUARE;
        int[] tiles = new int[(to.getX() + 1 - from.getX()) / SQUARE * along];
        for (int square = 0; square < tiles.length && level != null; square++) {
            BlockPos corner = deck.offset(from.getX() + square / along * SQUARE, from.getY() - 1, from.getZ() + square % along * SQUARE);
            tiles[square] = tiled(level, corner);
        }
        return tiles;
    }

    private static int tiled(Level level, BlockPos corner) {
        int tiles = 0;
        for (int tile = 0; tile < SQUARE * SQUARE; tile++) {
            if (level.getBlockState(corner.offset(tile % SQUARE, 0, tile / SQUARE)).is(SkylinersRegistry.DANCE_FLOOR.get())) {
                tiles |= 1 << tile;
            }
        }
        return tiles;
    }

    private static void floor(VertexConsumer consumer, PoseStack.Pose pose, BlockPos from, BlockPos to, float at, int beat, boolean dropped, int[] tiled) {
        int step = dropped ? (int) (at / (TechnoRoom.BEAT_TICKS / 2)) : at >= BUILD_TICK ? (int) (at / (TechnoRoom.BEAT_TICKS / 2)) : beat;
        float y = from.getY() + LIFT;
        int square = 0;
        for (int x = from.getX(); x + SQUARE <= to.getX() + 1; x += SQUARE) {
            for (int z = from.getZ(); z + SQUARE <= to.getZ() + 1; z += SQUARE) {
                square(consumer, pose, x, y, z, tiled[square++], colour(x, z, step, dropped));
            }
        }
    }

    private static int colour(int x, int z, int step, boolean dropped) {
        if (dropped) {
            return PALETTE[Math.floorMod(HashCommon.mix(x * 31 + z * 7 + step * 131), PALETTE.length)];
        }
        if ((x / SQUARE + z / SQUARE) % 3 == 0) {
            return DARK;
        }
        return (x / SQUARE + z / SQUARE + step) % 2 == 0 ? PALETTE[0] : PALETTE[1];
    }

    private static void square(VertexConsumer consumer, PoseStack.Pose pose, int x, float y, int z, int tiles, int colour) {
        if (tiles == FULL) {
            patch(consumer, pose, colour, x, y, z, SQUARE);
            return;
        }
        for (int tile = 0; tile < SQUARE * SQUARE; tile++) {
            if ((tiles & 1 << tile) != 0) {
                patch(consumer, pose, colour, x + tile % SQUARE, y, z + tile / SQUARE, 1);
            }
        }
    }

    private static void patch(VertexConsumer consumer, PoseStack.Pose pose, int colour, int x, float y, int z, int size) {
        FlatQuads.quad(consumer, pose, LightTexture.FULL_BRIGHT, colour, 0, 1, 0, x + INSET, y, z + INSET, x + INSET, y, z + size - INSET,
            x + size - INSET, y, z + size - INSET, x + size - INSET, y, z + INSET);
    }

    private static void beams(VertexConsumer consumer, PoseStack.Pose pose, TechnoDeckBlockEntity deck, BlockPos from, BlockPos to, float at) {
        Vector3f start = new Vector3f(0.5F, BEAM_HEIGHT, 0.5F);
        Vector3f middle = new Vector3f((from.getX() + to.getX() + 1) / 2F, (from.getY() + to.getY() + 1) / 2F, (from.getZ() + to.getZ() + 1) / 2F);
        Vector3f toward = new Vector3f(middle.x - start.x, 0, middle.z - start.z);
        Vector3f across = new Vector3f(-toward.z, 0, toward.x).normalize().mul(Math.min(to.getX() - from.getX(), to.getZ() - from.getZ()) / 2F);
        float rise = (to.getY() - from.getY()) / 2F;
        for (int k = 0; k < BEAMS; k++) {
            float sweep = Mth.sin(at * SWEEP + k * 2.1F);
            Vector3f end = new Vector3f(middle).add(toward).add(new Vector3f(across).mul(sweep)).add(0, rise * Mth.cos(at * SWEEP * 0.7F + k), 0);
            beam(consumer, pose, PALETTE[(k * 2 + 1) % PALETTE.length], start, stopped(deck, start, end));
        }
    }

    private record Beam(Level level, Vec3 from, Vec3 to) {
    }

    private static Vector3f stopped(TechnoDeckBlockEntity deck, Vector3f from, Vector3f to) {
        Level level = deck.getLevel();
        if (level == null) {
            return to;
        }
        BlockPos at = deck.getBlockPos();
        Vec3 start = Vec3.atLowerCornerOf(at).add(from.x, from.y, from.z);
        Vec3 end = Vec3.atLowerCornerOf(at).add(to.x, to.y, to.z);
        Vec3 struck = BlockGetter.traverseBlocks(start, end, new Beam(level, start, end), TechnoRoomRenderer::struck, beam -> null);
        return struck == null ? to : new Vector3f((float) (struck.x - at.getX()), (float) (struck.y - at.getY()), (float) (struck.z - at.getZ()));
    }

    @Nullable
    private static Vec3 struck(Beam beam, BlockPos at) {
        BlockState state = beam.level().getBlockState(at);
        if (shinesThrough(state)) {
            return null;
        }
        BlockHitResult hit = state.getShape(beam.level(), at).clip(beam.from(), beam.to(), at);
        return hit == null ? null : hit.getLocation();
    }

    private static boolean shinesThrough(BlockState state) {
        return state.getBlock() instanceof TransparentBlock || state.getBlock() instanceof CockpitGlassBlock || state.is(Tags.Blocks.GLASS_PANES);
    }

    private static void beam(VertexConsumer consumer, PoseStack.Pose pose, int colour, Vector3f from, Vector3f to) {
        Vector3f along = new Vector3f(to).sub(from);
        Vector3f side = new Vector3f(along).cross(0, 1, 0).normalize().mul(BEAM_THICK);
        Vector3f up = new Vector3f(along).cross(side).normalize().mul(BEAM_THICK);
        for (Vector3f width : new Vector3f[]{side, up}) {
            FlatQuads.quad(consumer, pose, LightTexture.FULL_BRIGHT, colour, 0, 1, 0, from.x - width.x, from.y - width.y, from.z - width.z,
                from.x + width.x, from.y + width.y, from.z + width.z, to.x + width.x, to.y + width.y, to.z + width.z, to.x - width.x, to.y - width.y, to.z - width.z);
        }
    }

    private static void flash(VertexConsumer consumer, PoseStack.Pose pose, BlockPos from, BlockPos to, float at, int beat) {
        float into = at - beat * TechnoRoom.BEAT_TICKS;
        if (beat >= TechnoRoom.DROP_TICK / TechnoRoom.BEAT_TICKS + FLASH_BEATS || into > FLASH_TICKS) {
            return;
        }
        ceiling(consumer, pose, from, to, FLASH);
    }

    private static void ceiling(VertexConsumer consumer, PoseStack.Pose pose, BlockPos from, BlockPos to, int colour) {
        float y = to.getY() + 1 - LIFT;
        FlatQuads.quad(consumer, pose, LightTexture.FULL_BRIGHT, colour, 0, 1, 0, from.getX(), y, from.getZ(), to.getX() + 1, y, from.getZ(),
            to.getX() + 1, y, to.getZ() + 1, from.getX(), y, to.getZ() + 1);
    }

    @Override
    public boolean shouldRenderOffScreen(TechnoDeckBlockEntity deck) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TechnoDeckBlockEntity deck) {
        BlockPos from = deck.roomFrom();
        BlockPos to = deck.roomTo();
        return from == null || to == null ? new AABB(deck.getBlockPos())
            : new AABB(Vec3.atLowerCornerOf(deck.getBlockPos().offset(from)), Vec3.atLowerCornerOf(deck.getBlockPos().offset(to).offset(1, 1, 1)));
    }
}
