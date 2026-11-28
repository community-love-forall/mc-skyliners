package dev.skyliners.item;

import dev.skyliners.airport.RunwayBuild;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

public class RunwayBlueprintItem extends Item {
    private static final int AHEAD = 2;

    public RunwayBlueprintItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }
        if (RunwayBuild.isRunning(level)) {
            player.displayClientMessage(Component.translatable("message.skyliners.runway.busy"), true);
            return InteractionResult.FAIL;
        }
        Direction along = player.getDirection();
        BlockPos start = context.getClickedPos().relative(along, AHEAD);
        RunwayBuild.start(level, start, along, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.skyliners.runway_blueprint.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.skyliners.runway_blueprint.usage").withStyle(ChatFormatting.DARK_GRAY));
    }
}
