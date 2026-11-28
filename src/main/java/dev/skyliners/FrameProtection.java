package dev.skyliners;

import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

public final class FrameProtection {
    public static final TagKey<Block> UNBREAKABLE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "unbreakable"));
    public static final TagKey<Block> UNBREAKABLE_IN_FRAME =
        TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "unbreakable_in_frame"));
    private static final TagKey<Item> WRENCHES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    private static final double GLUE_INSET = 0.25;

    private FrameProtection() {
    }

    private static boolean protects(LevelAccessor level, BlockPos pos, BlockState state, Player player) {
        boolean onPurpose = player.isShiftKeyDown() && (player.isCreative() || player.getMainHandItem().is(WRENCHES));
        return !onPurpose && protects(level, pos, state);
    }

    private static boolean protects(LevelAccessor level, BlockPos pos, BlockState state) {
        if (!(level instanceof Level world) || !held(state) || HandPlaced.at(world, pos, state)) {
            return false;
        }
        return state.is(UNBREAKABLE) ? partOfAirliner(world, pos) : AutopilotBlockEntity.framing(world, pos);
    }

    public static boolean held(BlockState state) {
        return state.is(UNBREAKABLE) || state.is(UNBREAKABLE_IN_FRAME);
    }

    private static boolean partOfAirliner(Level level, BlockPos pos) {
        if (AutopilotBlockEntity.framing(level, pos) || SableFlight.aboard(level, Vec3.atCenterOf(pos))) {
            return true;
        }
        return !level.getEntitiesOfClass(SuperGlueEntity.class, new AABB(pos).deflate(GLUE_INSET)).isEmpty();
    }

    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (event.getPosition().isPresent() && protects(player.level(), event.getPosition().get(), event.getState(), player)) {
            event.setCanceled(true);
        }
    }

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (protects(event.getLevel(), event.getPos(), event.getState(), event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("message.skyliners.unbreakable"), true);
        }
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> protects(level, pos, level.getBlockState(pos)));
    }
}
