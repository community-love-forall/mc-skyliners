package dev.skyliners.item;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airport.LaunchPad;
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

public class LaunchPadBlueprintItem extends Item {
    private static final int AHEAD = 2;

    public LaunchPadBlueprintItem(Properties properties) {
        super(properties);
    }

    public static BlockPos middle(BlockPos clicked, Direction along) {
        return clicked.relative(along, AHEAD + LaunchPad.halfAt(SkylinersConfig.SCALE.get()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }
        Direction along = player.getDirection();
        BlockPos clicked = context.getClickedPos();
        int roomUnder = clicked.getY() - level.getMinBuildHeight();
        return AirframeBlueprintItem.build(level, player, () -> LaunchPad.create(roomUnder), clicked.relative(along, AHEAD), along);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.skyliners.launch_pad_blueprint.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.skyliners.launch_pad_blueprint.usage").withStyle(ChatFormatting.DARK_GRAY));
    }
}
